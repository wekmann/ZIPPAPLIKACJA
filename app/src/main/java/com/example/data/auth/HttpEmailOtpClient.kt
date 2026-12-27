package com.example.data.auth

import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class HttpEmailOtpClient(
  private val endpointUrl: String = BuildConfig.EMAIL_AUTH_API_URL,
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .build(),
) : EmailOtpClient {

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  override suspend fun sendCode(email: String): Result<EmailOtpChallenge> =
    postJson(
      JSONObject()
        .put("action", "send_code")
        .put("email", email.trim().lowercase())
    ).mapCatching { json ->
      val expiresAtMs = json.optLong("expiresAtMs", System.currentTimeMillis() + 5 * 60 * 1000L)
      EmailOtpChallenge(
        email = json.optString("email", email.trim().lowercase()),
        expiresAtMs = expiresAtMs,
      )
    }

  override suspend fun verifyCode(email: String, code: String): Result<Unit> =
    postJson(
      JSONObject()
        .put("action", "verify_code")
        .put("email", email.trim().lowercase())
        .put("code", code.trim())
    ).map { Unit }

  override suspend fun completeRegistration(
    email: String,
    code: String,
    password: String,
  ): Result<Unit> =
    postJson(
      JSONObject()
        .put("action", "complete_registration")
        .put("email", email.trim().lowercase())
        .put("code", code.trim())
        .put("password", password)
    ).map { Unit }

  override suspend fun signInWithEmailPassword(email: String, password: String): Result<Unit> {
    val authJsonResult =
      postJson(
        JSONObject()
          .put("action", "sign_in")
          .put("email", email.trim().lowercase())
          .put("password", password)
      )
    val customToken =
      authJsonResult.getOrElse { return Result.failure(it) }.optString("customToken").trim()
    if (customToken.isBlank()) {
      return Result.failure(IllegalStateException("Serwer nie zwrócił tokenu logowania."))
    }
    return runCatching {
      Firebase.auth.signInWithCustomToken(customToken).await()
      Unit
    }.recoverCatching { err ->
      throw IllegalStateException(
        err.localizedMessage?.takeIf { it.isNotBlank() }
          ?: "Nie udało się zalogować po weryfikacji hasła."
      )
    }
  }

  override suspend fun sendResetCode(email: String): Result<EmailOtpChallenge> =
    postJson(
      JSONObject()
        .put("action", "send_reset_code")
        .put("email", email.trim().lowercase())
    ).mapCatching { json ->
      val expiresAtMs = json.optLong("expiresAtMs", System.currentTimeMillis() + 5 * 60 * 1000L)
      EmailOtpChallenge(
        email = json.optString("email", email.trim().lowercase()),
        expiresAtMs = expiresAtMs,
      )
    }

  override suspend fun resetPassword(
    email: String,
    code: String,
    newPassword: String,
  ): Result<Unit> =
    postJson(
      JSONObject()
        .put("action", "reset_password")
        .put("email", email.trim().lowercase())
        .put("code", code.trim())
        .put("newPassword", newPassword)
    ).map { Unit }

  private suspend fun postJson(payload: JSONObject): Result<JSONObject> =
    withContext(Dispatchers.IO) {
      if (!endpointUrl.startsWith("https://")) {
        return@withContext Result.failure(
          IllegalStateException("Adres serwera e-mail musi używać szyfrowanego połączenia HTTPS.")
        )
      }
      val request =
        Request.Builder()
          .url(endpointUrl)
          .post(payload.toString().toRequestBody(jsonMediaType))
          .header("Accept", "application/json")
          .build()
      try {
        client.newCall(request).execute().use { response ->
          val rawBody = response.body?.string().orEmpty()
          val json = runCatching { JSONObject(rawBody) }.getOrNull()
          if (response.isSuccessful && json != null && json.optBoolean("ok", true)) {
            Result.success(json)
          } else {
            val serverMessage = json?.optString("error")?.trim().orEmpty()
            val fallback =
              when (response.code) {
                404 ->
                  "Endpoint wysyłki e-mail (/api/email-auth) nie został jeszcze wdrożony na Vercel."
                503 ->
                  "Wysyłka e-mail nie jest jeszcze skonfigurowana na serwerze Vercel."
                else ->
                  "Serwer zwrócił błąd (${response.code}). Spróbuj ponownie za chwilę."
              }
            Result.failure(IllegalStateException(serverMessage.ifBlank { fallback }))
          }
        }
      } catch (_: IOException) {
        Result.failure(
          IllegalStateException("Brak połączenia z serwerem Zipp. Sprawdź internet i spróbuj ponownie.")
        )
      } catch (e: Exception) {
        Result.failure(
          IllegalStateException(e.message ?: "Wystąpił błąd podczas komunikacji z serwerem.")
        )
      }
    }
}
