package com.veyo.nav.data

import com.veyo.nav.data.update.GitHubAppUpdateChecker
import com.veyo.nav.data.update.UpdateCheckOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GitHubAppUpdateCheckerTest {

    private val sampleReleasesJson = """
        [
          {
            "tag_name": "routing-tiles-v1",
            "name": "Offline Routing Tiles",
            "draft": false,
            "prerelease": false,
            "body": "Valhalla routing tar packs",
            "assets": [
              { "name": "dach-bundle.tar", "size": 900000000, "browser_download_url": "https://github.com/gheorghe-stefan/veyo-nav/releases/download/routing-tiles-v1/dach-bundle.tar" }
            ]
          },
          {
            "tag_name": "2.1.0",
            "name": "Veyo Nav 2.1.0",
            "draft": false,
            "prerelease": false,
            "body": "Veyo Nav 2.1.0\n\n### Changes since 2.0.1\n- Add Check for Updates button (abc1234)\n- Fix Tromso continental routing (def5678)\n\nAsset: `veyo-nav-2.1.0.apk`\nSHA-256: `0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef`\n",
            "assets": [
              { "name": "veyo-nav-2.1.0.apk", "size": 25165824, "browser_download_url": "https://github.com/gheorghe-stefan/veyo-nav/releases/download/2.1.0/veyo-nav-2.1.0.apk" }
            ]
          },
          {
            "tag_name": "2.0.1",
            "name": "Veyo Nav 2.0.1",
            "draft": false,
            "prerelease": false,
            "body": "- Older release",
            "assets": [
              { "name": "veyo-nav-2.0.1.apk", "size": 24000000, "browser_download_url": "https://github.com/gheorghe-stefan/veyo-nav/releases/download/2.0.1/veyo-nav-2.0.1.apk" }
            ]
          }
        ]
    """.trimIndent()

    @Test
    fun `ignores routing-tiles-v1 and detects newer APK release with changelog and sha256`() {
        val outcome = GitHubAppUpdateChecker.evaluateReleasesJson(sampleReleasesJson, "2.0.1")
        assertTrue(outcome is UpdateCheckOutcome.UpdateAvailable)
        val avail = outcome as UpdateCheckOutcome.UpdateAvailable
        assertEquals("2.1.0", avail.release.versionName)
        assertEquals("veyo-nav-2.1.0.apk", avail.release.apkAssetName)
        assertEquals(2, avail.release.changelogLines.size)
        assertEquals(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            avail.release.expectedSha256,
        )
    }

    @Test
    fun `reports up to date when installed version matches or exceeds latest`() {
        val same = GitHubAppUpdateChecker.evaluateReleasesJson(sampleReleasesJson, "2.1.0")
        assertTrue(same is UpdateCheckOutcome.UpToDate)

        val newer = GitHubAppUpdateChecker.evaluateReleasesJson(sampleReleasesJson, "2.2.0")
        assertTrue(newer is UpdateCheckOutcome.UpToDate)
    }
}
