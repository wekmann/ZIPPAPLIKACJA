package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class RemoteAppUpdate(
  val versionCode: Int,
  val versionName: String,
  val apkUrl: String,
  val releaseUrl: String,
  val notes: String,
)

sealed interface UpdateCheckState {
  data object Idle : UpdateCheckState
  data object Checking : UpdateCheckState
  data object NotConfigured : UpdateCheckState
  data class UpToDate(val versionName: String, val versionCode: Int) : UpdateCheckState
  data class UpdateAvailable(val update: RemoteAppUpdate) : UpdateCheckState
  data class Error(val messagePl: String) : UpdateCheckState
}

object AppUpdateChecker {
  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  /**
   * Normalizes "owner/repo" or "https://github.com/owner/repo" into "owner/repo".
   */
  fun normalizeRepoSlug(raw: String): String {
    val trimmed = raw.trim().removeSuffix("/").removeSuffix(".git")
    if (trimmed.isBlank()) return ""
    val fromUrl =
      if (trimmed.contains("github.com/", ignoreCase = true)) {
        trimmed.substringAfter("github.com/", "").trim('/')
      } else {
        trimmed.trim('/')
      }
    val parts = fromUrl.split('/').filter { it.isNotBlank() }
    if (parts.size < 2) return ""
    val owner = parts[0].filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
    val repo = parts[1].filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
    return if (owner.isNotBlank() && repo.isNotBlank()) "$owner/$repo" else ""
  }

  fun buildDownloadPageUrl(rawRepoSlug: String): String {
    val slug = normalizeRepoSlug(rawRepoSlug)
    if (slug.isBlank()) return ""
    val parts = slug.split('/')
    return "https://${parts[0].lowercase()}.github.io/${parts[1]}/"
  }

  suspend fun check(
    rawRepoSlug: String,
    currentVersionCode: Int,
    currentVersionName: String,
  ): UpdateCheckState = withContext(Dispatchers.IO) {
    val slug = normalizeRepoSlug(rawRepoSlug)
    if (slug.isBlank()) return@withContext UpdateCheckState.NotConfigured

    val ts = System.currentTimeMillis()
    val parts = slug.split('/')
    val pagesJsonUrl = "https://${parts[0].lowercase()}.github.io/${parts[1]}/version.json?t=$ts"
    val releaseJsonUrl = "https://github.com/$slug/releases/download/latest/version.json?t=$ts"

    // 1. Check both GitHub Pages version.json and Releases latest/version.json with cache busting
    val fromManifest = fetchFromVersionJson(pagesJsonUrl, slug) ?: fetchFromVersionJson(releaseJsonUrl, slug)
    if (fromManifest != null) {
      return@withContext if (fromManifest.versionCode > currentVersionCode) {
        UpdateCheckState.UpdateAvailable(fromManifest)
      } else {
        UpdateCheckState.UpToDate(currentVersionName, currentVersionCode)
      }
    }

    // 2. Fallback: query GitHub public Releases API
    return@withContext fetchFromReleasesApi(slug, currentVersionCode, currentVersionName)
  }

  private fun fetchFromVersionJson(url: String, slug: String): RemoteAppUpdate? {
    return try {
      val req =
        Request.Builder()
          .url(url)
          .cacheControl(CacheControl.FORCE_NETWORK)
          .header("User-Agent", "ZippAndroid")
          .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return null
        val raw = resp.body?.string()?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val obj = JSONObject(raw)
        val vCode = obj.optInt("versionCode", 0)
        val vName = obj.optString("versionName", "").ifBlank { "1.0.$vCode" }
        val apkUrl =
          obj.optString("apkUrl", "")
            .ifBlank { "https://github.com/$slug/releases/download/latest/ZippKurier.apk" }
        val releaseUrl =
          obj.optString("releaseUrl", "")
            .ifBlank { "https://github.com/$slug/releases/tag/latest" }
        val notes = obj.optString("notes", "Nowa wersja aplikacji Zipp gotowa do instalacji.")
        if (vCode <= 0) return null
        RemoteAppUpdate(
          versionCode = vCode,
          versionName = vName,
          apkUrl = apkUrl,
          releaseUrl = releaseUrl,
          notes = notes,
        )
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun fetchFromReleasesApi(
    slug: String,
    currentVersionCode: Int,
    currentVersionName: String,
  ): UpdateCheckState {
    return try {
      val req =
        Request.Builder()
          .url("https://api.github.com/repos/$slug/releases/latest")
          .cacheControl(CacheControl.FORCE_NETWORK)
          .header("Accept", "application/vnd.github+json")
          .header("User-Agent", "ZippAndroid")
          .build()
      client.newCall(req).execute().use { resp ->
        if (resp.code == 404) {
          return UpdateCheckState.Error(
            "Nie znaleziono publicznego wydania w repozytorium $slug."
          )
        }
        if (!resp.isSuccessful) {
          return UpdateCheckState.Error("Serwer GitHub zwrócił kod ${resp.code}.")
        }
        val bodyStr = resp.body?.string().orEmpty()
        val obj = JSONObject(bodyStr)
        val tagName = obj.optString("tag_name", "").trim()
        val releaseName = obj.optString("name", tagName).trim()
        val htmlUrl = obj.optString("html_url", "https://github.com/$slug/releases/latest")
        val notes = obj.optString("body", "").trim().ifBlank { "Nowa wersja aplikacji Zipp." }

        val assets = obj.optJSONArray("assets")
        var apkUrl = ""
        if (assets != null) {
          for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val aName = a.optString("name", "")
            if (aName.endsWith(".apk", ignoreCase = true)) {
              apkUrl = a.optString("browser_download_url", "")
              break
            }
          }
        }
        if (apkUrl.isBlank()) apkUrl = htmlUrl

        val remoteVer = releaseName.removePrefix("Zipp").trim().removePrefix("v").trim()
        val parsedVersion = isVersionNewer(remoteVer, currentVersionName)
        if (parsedVersion) {
          UpdateCheckState.UpdateAvailable(
            RemoteAppUpdate(
              versionCode = currentVersionCode + 1,
              versionName = remoteVer.ifBlank { tagName.ifBlank { "nowa" } },
              apkUrl = apkUrl,
              releaseUrl = htmlUrl,
              notes = notes.take(220),
            )
          )
        } else {
          UpdateCheckState.UpToDate(currentVersionName, currentVersionCode)
        }
      }
    } catch (_: Exception) {
      UpdateCheckState.Error("Nie udało się sprawdzić aktualizacji. Sprawdź połączenie z internetem.")
    }
  }

  private fun isVersionNewer(remote: String, current: String): Boolean {
    if (remote.isBlank() || remote.equals("latest", ignoreCase = true)) return false
    val rParts = remote.split('.').mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    val cParts = current.split('.').mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    if (rParts.isEmpty() || cParts.isEmpty()) return false
    val maxLen = maxOf(rParts.size, cParts.size)
    for (i in 0 until maxLen) {
      val r = rParts.getOrElse(i) { 0 }
      val c = cParts.getOrElse(i) { 0 }
      if (r > c) return true
      if (r < c) return false
    }
    return false
  }

  fun openDownload(context: Context, url: String): Boolean {
    return runCatching {
      val intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }
}
