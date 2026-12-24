package com.example.data

import com.example.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class UpdateInfo(
  val latestVersion: String,
  val currentVersion: String,
  val releaseTitle: String,
  val releaseUrl: String,
)

sealed class UpdateCheckResult {
  data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult()

  data class UpToDate(val currentVersion: String) : UpdateCheckResult()

  data object NoReleasesYet : UpdateCheckResult()

  data object NetworkError : UpdateCheckResult()
}

/**
 * Minimal, zero-dependency GitHub Releases update checker for LuminaFlow.
 * Only checks the public latest release metadata and returns a browser link;
 * never downloads or installs APKs inside the app.
 */
object UpdateChecker {
  private const val REPO_OWNER = "muitenvn"
  private const val REPO_NAME = "LuminaFlow"
  private const val LATEST_RELEASE_API =
    "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
  const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
  private const val ALLOWED_URL_PREFIX = "https://github.com/$REPO_OWNER/$REPO_NAME/"
  private const val TIMEOUT_MS = 6_000

  suspend fun checkLatestRelease(
    currentVersion: String = BuildConfig.VERSION_NAME
  ): UpdateCheckResult =
    withContext(Dispatchers.IO) {
      var connection: HttpURLConnection? = null
      try {
        val url = URL(LATEST_RELEASE_API)
        connection =
          (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "LuminaFlow/$currentVersion")
          }

        val code = connection.responseCode
        if (code == HttpURLConnection.HTTP_NOT_FOUND) {
          return@withContext UpdateCheckResult.NoReleasesYet
        }
        if (code !in 200..299) {
          return@withContext UpdateCheckResult.NetworkError
        }

        val body =
          BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
            reader.readText()
          }

        val json = JSONObject(body)
        val tagName = json.optString("tag_name", "").trim()
        if (tagName.isEmpty()) {
          return@withContext UpdateCheckResult.NoReleasesYet
        }

        val rawHtmlUrl = json.optString("html_url", "").trim()
        val safeUrl =
          if (rawHtmlUrl.startsWith(ALLOWED_URL_PREFIX)) rawHtmlUrl else RELEASES_PAGE_URL
        val releaseName = json.optString("name", "").trim().ifEmpty { tagName }

        if (isRemoteVersionNewer(remoteTag = tagName, localVersion = currentVersion)) {
          UpdateCheckResult.UpdateAvailable(
            UpdateInfo(
              latestVersion = tagName,
              currentVersion = formatVersionTag(currentVersion),
              releaseTitle = releaseName,
              releaseUrl = safeUrl,
            )
          )
        } else {
          UpdateCheckResult.UpToDate(formatVersionTag(currentVersion))
        }
      } catch (_: Exception) {
        UpdateCheckResult.NetworkError
      } finally {
        connection?.disconnect()
      }
    }

  internal fun formatVersionTag(version: String): String {
    val clean = version.trim()
    return if (clean.startsWith("v", ignoreCase = true)) clean else "v$clean"
  }

  internal fun isRemoteVersionNewer(remoteTag: String, localVersion: String): Boolean {
    val remoteParts = parseNumericParts(remoteTag)
    val localParts = parseNumericParts(localVersion)
    if (remoteParts.isEmpty() || localParts.isEmpty()) return false
    val maxLen = maxOf(remoteParts.size, localParts.size)
    for (i in 0 until maxLen) {
      val r = remoteParts.getOrElse(i) { 0 }
      val l = localParts.getOrElse(i) { 0 }
      if (r != l) return r > l
    }
    return false
  }

  private fun parseNumericParts(raw: String): List<Int> {
    val stripped = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')
    return stripped.split('.').mapNotNull { segment ->
      segment.takeWhile { it.isDigit() }.toIntOrNull()
    }
  }
}
