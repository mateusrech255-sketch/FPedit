package br.com.fpagency.fpedit.feature.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    private val checker = AppUpdateChecker()

    @Test
    fun isNewerVersion_handlesSemanticComparisons() {
        assertTrue(AppUpdateChecker.isNewerVersion("1.0", "1.1"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.0", "1.0.1"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.2", "1.10"))
        assertTrue(AppUpdateChecker.isNewerVersion("v1.0.0", "v2.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0", "1.0.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2", "1.1.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.0", "1.99"))
    }

    @Test
    fun parseReleaseForUpdate_returnsUpdateWhenVersionedApkIsNewer() {
        val json = """
            {
              "tag_name": "FPedit-APK",
              "html_url": "https://github.com/mateusrech255-sketch/FPedit/releases/tag/FPedit-APK",
              "assets": [
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://example.com/app-release.apk"
                },
                {
                  "name": "fpedit-v1.0.2.apk",
                  "browser_download_url": "https://example.com/fpedit-v1.0.2.apk"
                }
              ]
            }
        """.trimIndent()

        val update = checker.parseReleaseForUpdate(json, currentVersion = "1.0.0")
        assertNotNull(update)
        assertEquals("1.0.2", update?.latestVersion)
        assertEquals("https://example.com/fpedit-v1.0.2.apk", update?.downloadUrl)
    }

    @Test
    fun parseReleaseForUpdate_returnsNullWhenAlreadyUpToDate() {
        val json = """
            {
              "tag_name": "FPedit-APK",
              "html_url": "https://github.com/mateusrech255-sketch/FPedit/releases/tag/FPedit-APK",
              "assets": [
                {
                  "name": "fpedit-v1.0.2.apk",
                  "browser_download_url": "https://example.com/fpedit-v1.0.2.apk"
                }
              ]
            }
        """.trimIndent()

        assertNull(checker.parseReleaseForUpdate(json, currentVersion = "1.0.2"))
    }
}
