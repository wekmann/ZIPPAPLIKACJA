package com.example.util

import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import java.util.UUID
import kotlinx.coroutines.delay

data class PaymentRequest(
  val amountPln: Double,
  val method: PaymentMethod,
  val blikCode: String = "",
  val cardLastFour: String = "",
  val pscPin: String = "",
  val bankName: String = "",
  val trackingNumber: String,
)

data class PaymentResult(
  val success: Boolean,
  val status: PaymentStatus,
  val providerRef: String,
  val messagePl: String,
  val isSandbox: Boolean,
)

interface PaymentGatewayAdapter {
  suspend fun processPayment(request: PaymentRequest): PaymentResult
}

/**
 * Sandbox-safe payment adapter. Does NOT charge real money and holds NO hardcoded
 * merchant credentials. Replace with a Retrofit call to your backend endpoint
 * (Przelewy24 / PayU / Tpay / Stripe) that signs requests server-side.
 */
class ZippSandboxPaymentAdapter : PaymentGatewayAdapter {
  override suspend fun processPayment(request: PaymentRequest): PaymentResult {
    when (request.method) {
      PaymentMethod.BLIK -> {
        val code = request.blikCode.filter { it.isDigit() }
        if (code.length != 6) {
          return PaymentResult(
            success = false,
            status = PaymentStatus.FAILED,
            providerRef = "",
            messagePl = "Kod BLIK musi składać się z dokładnie 6 cyfr.",
            isSandbox = true,
          )
        }
        delay(450)
      }
      PaymentMethod.PSC -> {
        val pin = request.pscPin.filter { it.isDigit() }
        if (pin.length != 16) {
          return PaymentResult(
            success = false,
            status = PaymentStatus.FAILED,
            providerRef = "",
            messagePl = "Kod paysafecard musi zawierać 16 cyfr.",
            isSandbox = true,
          )
        }
        delay(450)
      }
      PaymentMethod.CARD -> {
        if (request.cardLastFour.filter { it.isDigit() }.length < 4) {
          return PaymentResult(
            success = false,
            status = PaymentStatus.FAILED,
            providerRef = "",
            messagePl = "Podaj poprawne dane karty.",
            isSandbox = true,
          )
        }
        delay(450)
      }
      PaymentMethod.TRANSFER_P24,
      PaymentMethod.GOOGLE_PAY,
      PaymentMethod.PAYPAL,
      PaymentMethod.REVOLUT_PAY,
      PaymentMethod.PAYPO -> {
        delay(250)
      }
      PaymentMethod.CASH_COD -> {
        return PaymentResult(
          success = true,
          status = PaymentStatus.PAY_AT_DROPOFF,
          providerRef = "COD-${UUID.randomUUID().toString().take(8).uppercase()}",
          messagePl = "Płatność gotówką lub kartą przy nadaniu w punkcie Zipp.",
          isSandbox = true,
        )
      }
    }

    val ref = "SBX-${request.method.name.take(3)}-${UUID.randomUUID().toString().take(8).uppercase()}"
    return PaymentResult(
      success = true,
      status = PaymentStatus.PAID_SANDBOX,
      providerRef = ref,
      messagePl =
        "Płatność ${request.method.labelPl} zapisana (${ZippFormatters.formatPln(request.amountPln)}). Brak obciążenia konta.",
      isSandbox = true,
    )
  }
}
