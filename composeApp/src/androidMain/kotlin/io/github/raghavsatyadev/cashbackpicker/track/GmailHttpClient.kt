package io.github.raghavsatyadev.cashbackpicker.track

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.appJson
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

actual fun createMailClient(config: MailConfig, settings: Settings): MailClient = GmailHttpClient(config, settings)

/**
 * Gmail API over HttpURLConnection: `users.messages.list` with `q=-in:spam after:` and `users.messages.get`.
 * With an OAuth client in the build ([MailConfig.googleSignIn]) the token comes from Google
 * sign-in for `gmail.readonly` ([GoogleGmailAuth]) and calls go to Google; Dev builds without one
 * talk to the local mock (fake token from its /token). Only the token is kept; mail is not.
 */
internal class GmailHttpClient(private val config: MailConfig, private val settings: Settings) : MailClient {

  override suspend fun signIn(): Boolean {
    if (config.googleSignIn) {
      val token = GoogleGmailAuth.token(interactive = true) ?: return false
      settings.putString(TOKEN_KEY, token)
      return true
    }
    return withContext(Dispatchers.IO) {
      val res = request("POST", "/token", null, "grant_type=authorization_code&code=debug-mock".encodeToByteArray())
      if (res.first != 200) return@withContext false
      val t = appJson.decodeFromString(TokenResponse.serializer(), res.second)
      settings.putString(TOKEN_KEY, t.access_token)
      true
    }
  }

  override fun signOut() {
    if (config.googleSignIn) settings.getStringOrNull(TOKEN_KEY)?.let(GoogleGmailAuth::clear)
    settings.remove(TOKEN_KEY)
  }

  override suspend fun listSince(sinceMs: Long): List<String> =
    withContext(Dispatchers.IO) {
      val q = URLEncoder.encode("-in:spam after:${sinceMs / 1000}", "UTF-8")
      val res = authed("/gmail/v1/users/me/messages?q=$q&includeSpamTrash=true&maxResults=100")
      appJson.decodeFromString(ListResponse.serializer(), res).messages.map { it.id }
    }

  override suspend fun get(id: String): MailItem? =
    withContext(Dispatchers.IO) {
      val m = appJson.decodeFromString(Message.serializer(), authed("/gmail/v1/users/me/messages/$id?format=full"))
      val header = { name: String -> m.payload.headers.firstOrNull { it.name.equals(name, true) }?.value.orEmpty() }
      val body = plainText(m.payload) ?: m.snippet
      // The receiving server puts its own Authentication-Results first; a forwarded ARC copy is the fallback.
      val auth = m.payload.headers.firstOrNull { it.name.equals("Authentication-Results", true) }?.value
        ?: m.payload.headers.firstOrNull { it.name.equals("ARC-Authentication-Results", true) }?.value
      MailItem(header("From"), header("Subject"), body, m.internalDate.toLongOrNull() ?: return@withContext null, auth)
    }

  private fun plainText(p: Part): String? {
    if (p.mimeType == "text/plain" && p.body?.data != null) return String(Base64.getUrlDecoder().decode(p.body.data))
    return p.parts.firstNotNullOfOrNull(::plainText)
  }

  private suspend fun authed(path: String): String {
    val token = accessToken()
    val res = request("GET", path, token, null)
    check(res.first == 200) { "gmail http-${res.first}" }
    return res.second
  }

  /** Google access tokens last about an hour, so each call asks Play services for a current one (no UI). */
  private suspend fun accessToken(): String {
    if (config.googleSignIn) {
      val fresh = GoogleGmailAuth.token(interactive = false) ?: error("not signed in")
      settings.putString(TOKEN_KEY, fresh)
      return fresh
    }
    return settings.getStringOrNull(TOKEN_KEY) ?: error("not signed in")
  }

  private fun request(method: String, path: String, token: String?, body: ByteArray?): Pair<Int, String> {
    val conn = URL(config.baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
    try {
      conn.requestMethod = method
      conn.connectTimeout = 15_000
      conn.readTimeout = 20_000
      conn.instanceFollowRedirects = false
      token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
      if (body != null) {
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        conn.outputStream.use { it.write(body) }
      }
      val code = conn.responseCode
      val text = (if (code >= 400) conn.errorStream else conn.inputStream)?.use { it.readBytes().decodeToString() }.orEmpty()
      return code to text
    } finally {
      conn.disconnect()
    }
  }

  @Suppress("PropertyName") @Serializable private class TokenResponse(val access_token: String)

  @Serializable private class Ref(val id: String)

  @Serializable private class ListResponse(val messages: List<Ref> = emptyList())

  @Serializable private class Header(val name: String, val value: String)

  @Serializable private class Body(val data: String? = null)

  @Serializable
  private class Part(
    val mimeType: String = "",
    val headers: List<Header> = emptyList(),
    val body: Body? = null,
    val parts: List<Part> = emptyList(),
  )

  @Serializable private class Message(val snippet: String = "", val internalDate: String = "", val payload: Part = Part())

  private companion object {
    const val TOKEN_KEY = "gmail.token.v1"
  }
}
