package io.github.raghavsatyadev.cashbackpicker.update

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

private const val LATEST_RELEASE =
  "https://api.github.com/repos/raghavsatyadev/CashbackPicker/releases/latest"
private const val TIMEOUT_MS = 15_000

internal data class ReleaseApk(val version: String, val url: String, val size: Long)

/** Blocking GitHub calls; run them off the main thread. Nothing about the user is sent. */
internal object GitHubReleases {
  /** The APK of the latest published release, or null when there is none. */
  fun latestApk(): ReleaseApk? {
    val connection = open(LATEST_RELEASE)
    try {
      connection.setRequestProperty("Accept", "application/vnd.github+json")
      val code = connection.responseCode
      if (code == HttpURLConnection.HTTP_NOT_FOUND) return null
      if (code != HttpURLConnection.HTTP_OK) throw IOException("GitHub answered $code")
      val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
      val assets = release.getJSONArray("assets")
      return (0 until assets.length())
        .map(assets::getJSONObject)
        .firstOrNull { it.getString("name").endsWith(".apk", ignoreCase = true) }
        ?.let {
          ReleaseApk(
            version = release.getString("tag_name").removePrefix("v"),
            url = it.getString("browser_download_url"),
            size = it.getLong("size"),
          )
        }
    } finally {
      connection.disconnect()
    }
  }

  /** Streams [apk] into [target]. [onProgress] gets 0..1 and may throw to stop the download. */
  fun download(apk: ReleaseApk, target: File, onProgress: (Float) -> Unit) {
    if (!apk.url.startsWith("https://")) throw IOException("Insecure download URL")
    val connection = open(apk.url)
    try {
      if (connection.responseCode != HttpURLConnection.HTTP_OK) {
        throw IOException("Download answered ${connection.responseCode}")
      }
      connection.inputStream.use { input ->
        target.outputStream().use { output ->
          val buffer = ByteArray(64 * 1024)
          var total = 0L
          var percent = -1
          while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            total += read
            val now = if (apk.size > 0) (total * 100 / apk.size).toInt().coerceAtMost(100) else 0
            if (now != percent) {
              percent = now
              onProgress(now / 100f)
            }
          }
          if (total != apk.size) throw IOException("Incomplete download")
        }
      }
    } finally {
      connection.disconnect()
    }
  }

  private fun open(url: String): HttpURLConnection =
    (URL(url).openConnection() as HttpURLConnection).apply {
      connectTimeout = TIMEOUT_MS
      readTimeout = TIMEOUT_MS
      setRequestProperty("User-Agent", "CashbackPicker")
    }
}

/** Compares dotted versions; a leading "v" and any "-suffix" are ignored. */
internal fun isNewerVersion(remote: String, current: String): Boolean {
  fun parts(version: String) =
    version.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
  val a = parts(remote)
  val b = parts(current)
  for (i in 0 until maxOf(a.size, b.size)) {
    val diff = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
    if (diff != 0) return diff > 0
  }
  return false
}
