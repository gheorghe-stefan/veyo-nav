package com.veyo.nav.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.veyo.nav.data.network.NetworkTrafficCategory
import com.veyo.nav.data.network.NetworkTrafficTracker
import com.veyo.nav.data.update.AppReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed class ApkDownloadResult {
    data class Ready(val apkFile: File) : ApkDownloadResult()
    data class Failed(val message: String) : ApkDownloadResult()
}

sealed class ApkInstallLaunchResult {
    data object LaunchedInstaller : ApkInstallLaunchResult()
    data object NeedsUnknownSourcesPermission : ApkInstallLaunchResult()
    data class Failed(val message: String) : ApkInstallLaunchResult()
}

/**
 * Downloads a signed Veyo release APK from GitHub Releases into `cacheDir/updates/`, verifies
 * its SHA-256 checksum against the release notes, and hands it off to Android's package installer
 * via [FileProvider] for seamless in-place upgrades.
 */
object AppUpdateInstaller {

    suspend fun downloadAndVerifyApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean up older cached APKs so cache stays lean
        updatesDir.listFiles()?.forEach { existing ->
            if (existing.name != release.apkAssetName) {
                runCatching { existing.delete() }
            }
        }
        val targetFile = File(updatesDir, release.apkAssetName)
        val partFile = File(updatesDir, "${release.apkAssetName}.part")

        // Reuse already-downloaded APK if SHA-256 already matches
        if (targetFile.exists() && targetFile.length() > 100_000L) {
            val expected = release.expectedSha256
            if (expected == null || sha256Hex(targetFile).equals(expected, ignoreCase = true)) {
                onProgress(targetFile.length(), targetFile.length())
                return@withContext ApkDownloadResult.Ready(targetFile)
            }
            targetFile.delete()
        }

        try {
            val connection = openFollowingRedirects(release.apkDownloadUrl)
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    return@withContext ApkDownloadResult.Failed("Download failed (HTTP $code)")
                }
                val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                val buf = ByteArray(32 * 1024)

                connection.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            digest.update(buf, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                        output.flush()
                    }
                }

                NetworkTrafficTracker.recordHttpExchange(
                    category = NetworkTrafficCategory.OTHER,
                    urlString = release.apkDownloadUrl,
                    requestBodyBytes = 0L,
                    responseBodyBytes = downloaded,
                )

                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                val expectedSha = release.expectedSha256
                if (expectedSha != null && !actualSha.equals(expectedSha, ignoreCase = true)) {
                    partFile.delete()
                    return@withContext ApkDownloadResult.Failed("Checksum mismatch — download corrupted")
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                ApkDownloadResult.Ready(targetFile)
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            ApkDownloadResult.Failed(e.message?.take(120) ?: "APK download interrupted")
        }
    }

    fun launchApkInstall(context: Context, apkFile: File): ApkInstallLaunchResult {
        if (!apkFile.exists()) {
            return ApkInstallLaunchResult.Failed("Downloaded APK file not found")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(permIntent)
                ApkInstallLaunchResult.NeedsUnknownSourcesPermission
            }.getOrElse {
                ApkInstallLaunchResult.Failed("Enable 'Install unknown apps' for Veyo in Android Settings")
            }
        }

        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallLaunchResult.LaunchedInstaller
        }.getOrElse { e ->
            ApkInstallLaunchResult.Failed(e.message?.take(120) ?: "Could not open Android installer")
        }
    }

    private fun openFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "VeyoNav-Updater")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect without Location")
                currentUrl = loc
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading APK")
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(32 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
