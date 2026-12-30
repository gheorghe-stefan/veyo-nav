package com.veyo.nav.data.update

import com.google.gson.JsonParser
import com.veyo.nav.data.network.NetworkTrafficCategory
import com.veyo.nav.data.network.NetworkTrafficTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val changelogLines: List<String>,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val expectedSha256: String?,
)

sealed class UpdateCheckOutcome {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckOutcome()
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckOutcome()
    data class Error(val message: String) : UpdateCheckOutcome()
}

/**
 * Manual GitHub Releases update checker for Veyo.
 *
 * Queries the public repository releases list and picks the highest valid semver (`X.Y.Z`)
 * release that contains an `.apk` asset — automatically ignoring non-APK releases such as
 * `routing-tiles-v1`.
 */
object GitHubAppUpdateChecker {
    const val RELEASES_API_URL =
        "https://api.github.com/repos/gheorghe-stefan/veyo-nav/releases?per_page=15"

    private val SEMVER_REGEX = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)$")
    private val SHA256_REGEX = Regex("SHA-256:\\s*`?([0-9a-fA-F]{64})`?")

    suspend fun checkForUpdate(
        currentVersion: String,
        endpointUrl: String = RELEASES_API_URL,
    ): UpdateCheckOutcome = withContext(Dispatchers.IO) {
        try {
            val connection = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "VeyoNav/$currentVersion")
            }
            val body = try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    val err = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    NetworkTrafficTracker.recordHttpExchange(
                        category = NetworkTrafficCategory.OTHER,
                        urlString = endpointUrl,
                        requestBodyBytes = 0L,
                        responseBodyBytes = err.toByteArray(Charsets.UTF_8).size.toLong(),
                    )
                    return@withContext UpdateCheckOutcome.Error("GitHub returned HTTP $code")
                }
                val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                NetworkTrafficTracker.recordHttpExchange(
                    category = NetworkTrafficCategory.OTHER,
                    urlString = endpointUrl,
                    requestBodyBytes = 0L,
                    responseBodyBytes = text.toByteArray(Charsets.UTF_8).size.toLong(),
                )
                text
            } finally {
                connection.disconnect()
            }
            evaluateReleasesJson(body, currentVersion)
        } catch (e: Exception) {
            UpdateCheckOutcome.Error(e.message?.take(120) ?: "Could not reach GitHub Releases")
        }
    }

    fun evaluateReleasesJson(rawJson: String, currentVersion: String): UpdateCheckOutcome {
        val currentSemver = parseSemver(currentVersion)
            ?: return UpdateCheckOutcome.Error("Invalid installed version: $currentVersion")

        val releases = runCatching { JsonParser.parseString(rawJson).asJsonArray }.getOrNull()
            ?: return UpdateCheckOutcome.Error("Unexpected response from GitHub")

        var bestRelease: AppReleaseInfo? = null
        var bestSemver: Triple<Int, Int, Int>? = null

        for (elem in releases) {
            if (!elem.isJsonObject) continue
            val obj = elem.asJsonObject
            if (obj.get("draft")?.takeIf { it.isJsonPrimitive }?.asBoolean == true) continue
            if (obj.get("prerelease")?.takeIf { it.isJsonPrimitive }?.asBoolean == true) continue

            val tagName = obj.get("tag_name")?.takeIf { it.isJsonPrimitive }?.asString?.trim() ?: continue
            val semver = parseSemver(tagName) ?: continue

            val assets = obj.get("assets")?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
            val apkObj = assets
                .mapNotNull { it.takeIf { a -> a.isJsonObject }?.asJsonObject }
                .firstOrNull { asset ->
                    val name = asset.get("name")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                    val url = asset.get("browser_download_url")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                    name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")
                } ?: continue

            if (bestSemver == null || compareSemver(semver, bestSemver) > 0) {
                val apkName = apkObj.get("name").asString
                val apkUrl = apkObj.get("browser_download_url").asString
                val apkSize = apkObj.get("size")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L
                val title = obj.get("name")?.takeIf { it.isJsonPrimitive && !it.isJsonNull }?.asString
                    ?.takeIf { it.isNotBlank() } ?: "Veyo Nav ${semverString(semver)}"
                val body = obj.get("body")?.takeIf { it.isJsonPrimitive && !it.isJsonNull }?.asString.orEmpty()

                bestSemver = semver
                bestRelease = AppReleaseInfo(
                    versionName = semverString(semver),
                    tagName = tagName,
                    title = title,
                    changelogLines = extractChangelogLines(body),
                    apkAssetName = apkName,
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    expectedSha256 = SHA256_REGEX.find(body)?.groupValues?.getOrNull(1)?.lowercase(),
                )
            }
        }

        val latest = bestRelease ?: return UpdateCheckOutcome.Error("No published APK releases found")
        val latestSemver = bestSemver!!
        return if (compareSemver(latestSemver, currentSemver) > 0) {
            UpdateCheckOutcome.UpdateAvailable(latest)
        } else {
            UpdateCheckOutcome.UpToDate(
                currentVersion = semverString(currentSemver),
                latestVersion = latest.versionName,
            )
        }
    }

    internal fun parseSemver(raw: String): Triple<Int, Int, Int>? {
        val m = SEMVER_REGEX.matchEntire(raw.trim()) ?: return null
        val major = m.groupValues[1].toIntOrNull() ?: return null
        val minor = m.groupValues[2].toIntOrNull() ?: return null
        val patch = m.groupValues[3].toIntOrNull() ?: return null
        return Triple(major, minor, patch)
    }

    internal fun compareSemver(a: Triple<Int, Int, Int>, b: Triple<Int, Int, Int>): Int {
        if (a.first != b.first) return a.first.compareTo(b.first)
        if (a.second != b.second) return a.second.compareTo(b.second)
        return a.third.compareTo(b.third)
    }

    private fun semverString(v: Triple<Int, Int, Int>): String = "${v.first}.${v.second}.${v.third}"

    private fun extractChangelogLines(body: String): List<String> =
        body.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("- ") || it.startsWith("* ") }
            .map { it.removePrefix("- ").removePrefix("* ").trim() }
            .filter { it.isNotBlank() }
            .take(10)
            .toList()
}
