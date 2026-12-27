package com.example.data.auth

data class EmailOtpChallenge(
  val email: String,
  val expiresAtMs: Long,
)

/**
 * Contract for e-mail + password accounts with mandatory 6-digit e-mail verification (5-min TTL).
 * Replace [UnavailableEmailOtpClient] once a backend auth/SMTP endpoint (e.g., Cloud Function + SMTP)
 * is connected for the project.
 */
interface EmailOtpClient {
  suspend fun sendCode(email: String): Result<EmailOtpChallenge>
  suspend fun verifyCode(email: String, code: String): Result<Unit>
  suspend fun completeRegistration(email: String, code: String, password: String): Result<Unit>
  suspend fun signInWithEmailPassword(email: String, password: String): Result<Unit>
  suspend fun sendResetCode(email: String): Result<EmailOtpChallenge>
  suspend fun resetPassword(email: String, code: String, newPassword: String): Result<Unit>
}

object UnavailableEmailOtpClient : EmailOtpClient {
  private const val UNAVAILABLE_OTP_MESSAGE =
    "Wysyłanie kodów na adres e-mail nie jest jeszcze aktywne (brak podłączonego serwera pocztowego SMTP / Cloud Function). Skorzystaj z przycisku Google powyżej."

  private const val UNAVAILABLE_LOGIN_MESSAGE =
    "Logowanie hasłem i adresem e-mail nie jest jeszcze aktywne (brak podłączonego serwera autoryzacji e-mail). Skorzystaj z przycisku Google powyżej."

  override suspend fun sendCode(email: String): Result<EmailOtpChallenge> =
    Result.failure(IllegalStateException(UNAVAILABLE_OTP_MESSAGE))

  override suspend fun verifyCode(email: String, code: String): Result<Unit> =
    Result.failure(IllegalStateException(UNAVAILABLE_OTP_MESSAGE))

  override suspend fun completeRegistration(
    email: String,
    code: String,
    password: String,
  ): Result<Unit> =
    Result.failure(IllegalStateException(UNAVAILABLE_OTP_MESSAGE))

  override suspend fun signInWithEmailPassword(email: String, password: String): Result<Unit> =
    Result.failure(IllegalStateException(UNAVAILABLE_LOGIN_MESSAGE))

  override suspend fun sendResetCode(email: String): Result<EmailOtpChallenge> =
    Result.failure(IllegalStateException(UNAVAILABLE_OTP_MESSAGE))

  override suspend fun resetPassword(email: String, code: String, newPassword: String): Result<Unit> =
    Result.failure(IllegalStateException(UNAVAILABLE_OTP_MESSAGE))
}
