package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.example.data.local.ShipmentEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.ParcelSize
import com.example.data.model.ShipmentStatus
import com.example.data.model.ShipmentType
import java.security.SecureRandom
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object ZippFormatters {
  private val plLocale = Locale.forLanguageTag("pl-PL")
  private val random = SecureRandom()
  private val moneyFormat =
    DecimalFormat("#,##0.00", DecimalFormatSymbols(plLocale).apply { decimalSeparator = ',' })
  private val weightFormat =
    DecimalFormat("0.0", DecimalFormatSymbols(plLocale).apply { decimalSeparator = ',' })

  fun generateTrackingNumber(date: Date = Date()): String {
    val yy = SimpleDateFormat("yy", plLocale).format(date)
    val mm = SimpleDateFormat("MM", plLocale).format(date)
    val dd = SimpleDateFormat("dd", plLocale).format(date)
    val tail = buildString { repeat(9) { append(random.nextInt(10)) } }
    return "2$yy$mm$dd$tail"
  }

  fun generateDigitalCode(): String =
    buildString { repeat(9) { append(random.nextInt(10)) } }

  fun groupDigitalCode(code: String): String {
    val clean = code.filter { it.isDigit() }
    return if (clean.isEmpty()) code else clean.chunked(3).joinToString(" ")
  }

  fun groupTracking(tracking: String): String {
    val clean = tracking.filter { it.isDigit() }
    return if (clean.isEmpty()) tracking else clean.chunked(4).joinToString(" ")
  }

  /** Auto-formats up to 5 digits into Polish XX-XXX postal code while typing. */
  fun formatPostalInput(raw: String): String {
    val digits = raw.filter { it.isDigit() }.take(5)
    return if (digits.length > 2) "${digits.take(2)}-${digits.drop(2)}" else digits
  }

  fun isIncomingFor(shipment: ShipmentEntity, userEmail: String?): Boolean {
    val clean = userEmail?.trim().orEmpty()
    if (clean.isBlank()) return false
    return shipment.recipientEmail.equals(clean, ignoreCase = true) &&
      !shipment.senderEmail.equals(clean, ignoreCase = true)
  }

  fun buildTrackingShareText(shipment: ShipmentEntity, status: ShipmentStatus): String {
    val lines = buildList {
      add("Przesyłka Zipp nr ${groupTracking(shipment.trackingNumber)}")
      add("Status: ${status.labelPl}")
      add("Trasa: ${shipment.senderCity} → ${shipment.recipientCity}")
      if (shipment.currentLocationText.isNotBlank()) {
        add("Lokalizacja: ${shipment.currentLocationText}")
      }
      if (shipment.digitalCode.isNotBlank()) {
        add("Kod na paczkę: ${groupDigitalCode(shipment.digitalCode)}")
      }
      val deadline = shipment.pickupDeadlineAt
      if (status == ShipmentStatus.DELIVERED && deadline != null) {
        add("Odbiór w automacie: ${formatPickupCountdown(deadline)} (do ${formatDateTime(deadline)})")
      }
    }
    return lines.joinToString("\n")
  }

  fun copyToClipboard(context: Context, label: String, text: String) {
    val mgr = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    mgr.setPrimaryClip(ClipData.newPlainText(label, text))
  }

  fun regionCode(zip: String): String {
    val digits = zip.filter { it.isDigit() }
    return "R" + digits.take(2).padEnd(2, '0')
  }

  fun destinationCode(city: String, zip: String): String {
    val normalized =
      city
        .trim()
        .uppercase(plLocale)
        .replace('Ą', 'A')
        .replace('Ć', 'C')
        .replace('Ę', 'E')
        .replace('Ł', 'L')
        .replace('Ń', 'N')
        .replace('Ó', 'O')
        .replace('Ś', 'S')
        .replace('Ź', 'Z')
        .replace('Ż', 'Z')
        .filter { it.isLetter() }
    val letters = normalized.take(2).padEnd(2, 'X')
    val firstDigit = zip.firstOrNull { it.isDigit() } ?: '0'
    return "PL/$letters$firstDigit"
  }

  fun maskPhone(phone: String): String {
    val digits = phone.filter { it.isDigit() }
    return if (digits.length >= 4) {
      "*** **${digits[digits.length - 4]} ${digits.takeLast(3)}"
    } else {
      "*** *** ***"
    }
  }

  fun formatPln(amount: Double): String = "${moneyFormat.format(amount)} PLN"

  fun formatKg(weightKg: Double): String = "${weightFormat.format(weightKg)} kg"

  fun formatDate(timestampMs: Long): String =
    SimpleDateFormat("dd.MM.yyyy", plLocale).format(Date(timestampMs))

  fun formatDateTime(timestampMs: Long): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", plLocale).format(Date(timestampMs))

  const val LOCKER_PICKUP_WINDOW_MS = 72L * 3_600_000L

  fun isLockerMethod(methodName: String): Boolean = methodName.startsWith("LOCKER_")

  fun formatPickupCountdown(deadlineMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val remaining = deadlineMs - nowMs
    if (remaining <= 0L) return "Czas 72 godz. na odbiór upłynął"
    val totalMinutes = remaining / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return "${hours} godz. ${minutes.toString().padStart(2, '0')} min"
  }

  fun formatTime(timestampMs: Long): String =
    SimpleDateFormat("HH:mm", plLocale).format(Date(timestampMs))

  fun calculatePrice(
    type: ShipmentType,
    method: DeliveryMethod,
    size: ParcelSize,
    weightKg: Double,
    fragile: Boolean,
    codAmountPln: Double,
  ): Double {
    val base = method.basePricePln + type.surchargePln + size.surchargePln
    val weightExtra = if (weightKg > 5.0) ((weightKg - 5.0) * 1.5) else 0.0
    val fragileExtra = if (fragile) 5.0 else 0.0
    val codExtra = if (codAmountPln > 0.0) 4.5 else 0.0
    val total = (base + weightExtra + fragileExtra + codExtra).coerceAtLeast(9.99)
    return (total * 100.0).roundToLong() / 100.0
  }

  fun isValidPolishZip(zip: String): Boolean = Regex("^\\d{2}-\\d{3}$").matches(zip.trim())

  fun isValidEmail(email: String): Boolean =
    Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(email.trim())

  fun cityCoordinates(city: String): Pair<Double, Double> {
    val c = city.lowercase(plLocale)
    return when {
      "warszaw" in c -> 52.2297 to 21.0122
      "krak" in c -> 50.0647 to 19.9450
      "gdań" in c || "gdansk" in c -> 54.3520 to 18.6466
      "wroc" in c -> 51.1079 to 17.0385
      "pozna" in c -> 52.4064 to 16.9252
      "łód" in c || "lodz" in c -> 51.7592 to 19.4560
      "katow" in c -> 50.2649 to 19.0238
      "szczec" in c -> 53.4285 to 14.5528
      "lubli" in c -> 51.2465 to 22.5684
      else -> 50.0619 to 19.9369
    }
  }
}
