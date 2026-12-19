package com.example.data.auth

data class EmailOtpChallenge(
  val email: String,
  val expiresAtMs: Long,
)

/**
 * Contract for sending and verifying 6-digit one-time e-mail codes (5-minute TTL).
 * Replace [UnavailableEmailOtpClient] once an e-mail OTP endpoint (e.g., Cloud Function + SMTP)
 * is connected for the project.
 */
interface EmailOtpClient {
  suspend fun sendCode(email: String): Result<EmailOtpChallenge>
  suspend fun verifyCode(email: String, code: String): Result<Unit>
}

object UnavailableEmailOtpClient : EmailOtpClient {
  private const val UNAVAILABLE_MESSAGE =
    "Wysyłanie kodów na adres e-mail nie jest jeszcze aktywne. Skorzystaj z przycisku Google powyżej."

  override suspend fun sendCode(email: String): Result<EmailOtpChallenge> =
    Result.failure(IllegalStateException(UNAVAILABLE_MESSAGE))

  override suspend fun verifyCode(email: String, code: String): Result<Unit> =
    Result.failure(IllegalStateException(UNAVAILABLE_MESSAGE))
}
