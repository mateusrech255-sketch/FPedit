package br.com.fpagency.fpedit.feature.update

import br.com.fpagency.fpedit.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class AppUpdateInfo(
    val latestVersion: String,
    val downloadUrl: String,
    val releasePageUrl: String,
)

@Singleton
class AppUpdateChecker @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonParser = Json { ignoreUnknownKeys = true }

    suspend fun checkForMandatoryUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): AppUpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(GITHUB_RELEASE_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "FPedit-Android/$currentVersion")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body.string()
                if (body.isBlank()) return@withContext null
                parseReleaseForUpdate(
                    json = body,
                    currentVersion = currentVersion,
                )
            }
        }.getOrNull()
    }

    internal fun parseReleaseForUpdate(
        json: String,
        currentVersion: String,
    ): AppUpdateInfo? {
        val root = jsonParser.parseToJsonElement(json).jsonObject
        val releasePageUrl = root["html_url"]?.jsonPrimitive?.content
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_RELEASE_PAGE_URL
        val assets = root["assets"]?.jsonArray

        var detectedVersion: String? = null
        var apkDownloadUrl: String? = null

        if (assets != null) {
            for (element in assets) {
                val asset = element.jsonObject
                val name = asset["name"]?.jsonPrimitive?.content.orEmpty()
                val match = VERSIONED_APK_REGEX.matchEntire(name) ?: continue
                val candidateVersion = match.groupValues[1]
                val candidateUrl = asset["browser_download_url"]?.jsonPrimitive?.content.orEmpty()
                if (detectedVersion == null || isNewerVersion(detectedVersion, candidateVersion)) {
                    detectedVersion = candidateVersion
                    apkDownloadUrl = candidateUrl.ifBlank { null }
                }
            }
        }

        val remoteVersion = detectedVersion
            ?: root["tag_name"]?.jsonPrimitive?.content
                ?.takeIf { SEMVER_REGEX.containsMatchIn(it) }
            ?: return null

        if (!isNewerVersion(currentVersion = currentVersion, remoteVersion = remoteVersion)) {
            return null
        }

        return AppUpdateInfo(
            latestVersion = remoteVersion.removePrefix("v").removePrefix("V"),
            downloadUrl = apkDownloadUrl ?: releasePageUrl,
            releasePageUrl = releasePageUrl,
        )
    }

    companion object {
        const val DEFAULT_RELEASE_PAGE_URL =
            "https://github.com/mateusrech255-sketch/FPedit/releases/tag/FPedit-APK"
        private const val GITHUB_RELEASE_API_URL =
            "https://api.github.com/repos/mateusrech255-sketch/FPedit/releases/tags/FPedit-APK"

        private val VERSIONED_APK_REGEX = Regex(
            pattern = "^fpedit-v([0-9]+(?:\\.[0-9]+)*)(?:[-+][A-Za-z0-9.-]+)?\\.apk$",
            option = RegexOption.IGNORE_CASE,
        )
        private val SEMVER_REGEX = Regex("^[vV]?[0-9]+(?:\\.[0-9]+)*")

        internal fun isNewerVersion(
            currentVersion: String,
            remoteVersion: String,
        ): Boolean {
            val currentParts = parseNumericParts(currentVersion)
            val remoteParts = parseNumericParts(remoteVersion)
            if (currentParts.isEmpty() || remoteParts.isEmpty()) return false

            val maxLen = maxOf(currentParts.size, remoteParts.size)
            for (i in 0 until maxLen) {
                val cur = currentParts.getOrElse(i) { 0 }
                val rem = remoteParts.getOrElse(i) { 0 }
                if (rem > cur) return true
                if (rem < cur) return false
            }
            return false
        }

        private fun parseNumericParts(raw: String): List<Int> {
            val normalized = raw
                .trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            if (normalized.isBlank()) return emptyList()
            return normalized.split('.').mapNotNull { it.toIntOrNull() }
        }
    }
}
