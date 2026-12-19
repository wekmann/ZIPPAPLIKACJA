package com.example.data.model

enum class UserRole(val labelPl: String, val shortPl: String) {
  CUSTOMER("Klient", "Klient"),
  SORTING_WORKER("Pracownik sortowni", "Sortownia"),
  COURIER("Kurier", "Kurier"),
  ADMIN("Administrator", "Admin");

  val isEmployee: Boolean
    get() = this != CUSTOMER

  val canAccessSorting: Boolean
    get() = this == SORTING_WORKER || this == ADMIN

  val canAccessCourier: Boolean
    get() = this == COURIER || this == ADMIN

  val canAccessAdmin: Boolean
    get() = this == ADMIN
}

enum class StaffAccountPermission {
  SORTING,
  COURIER,
  ADMIN,
}

enum class ShipmentStatus(
  val labelPl: String,
  val stepOrder: Int,
  val isTerminal: Boolean = false,
) {
  CREATED("Utworzona", 0),
  AWAITING_DROPOFF("Oczekuje na nadanie", 1),
  ACCEPTED("Przyjęta", 2),
  RECEIVED_AT_SORTING("Przyjęta w sortowni", 3),
  SORTING("W trakcie sortowania", 4),
  DISPATCHED_TO_HUB("Wysłana do oddziału docelowego", 5),
  RECEIVED_AT_HUB("W oddziale docelowym", 6),
  ASSIGNED_TO_COURIER("Przypisana do kuriera", 7),
  OUT_FOR_DELIVERY("W doręczeniu", 8),
  DELIVERED("Doręczona", 9, isTerminal = true),
  FAILED_DELIVERY("Nieudana próba doręczenia", 8),
  RETURNED_TO_SENDER("Zwrot do nadawcy", 9, isTerminal = true);

  companion object {
    val sortingAllowed: List<ShipmentStatus> =
      listOf(
        ACCEPTED,
        RECEIVED_AT_SORTING,
        SORTING,
        DISPATCHED_TO_HUB,
        RECEIVED_AT_HUB,
        ASSIGNED_TO_COURIER,
        RETURNED_TO_SENDER,
      )

    val courierAllowed: List<ShipmentStatus> =
      listOf(OUT_FOR_DELIVERY, DELIVERED, FAILED_DELIVERY, RETURNED_TO_SENDER)
  }
}

enum class ShipmentType(val labelPl: String, val descPl: String, val surchargePln: Double) {
  PARCEL("Paczka", "Standardowa przesyłka kartonowa", 0.0),
  ENVELOPE("Koperta", "Dokumenty i płaskie przesyłki", -2.0),
  NON_STANDARD("Niestandardowa", "Kształt cylindryczny lub ponadgabaryt", 14.0),
}

enum class DeliveryMethod(
  val labelPl: String,
  val chipPl: String,
  val etaPl: String,
  val basePricePln: Double,
  val isExpress: Boolean = false,
) {
  LOCKER_STANDARD("Automat Zipp 48h", "Standard 48h", "1–2 dni robocze · 72h na odbiór z automatu", 13.99),
  COURIER_STANDARD("Kurier Zipp 48h", "Standard 48h", "1–2 dni robocze", 17.99),
  LOCKER_EXPRESS("Automat Zipp Express", "Express", "Następny dzień roboczy · 72h na odbiór z automatu", 21.99, isExpress = true),
  COURIER_EXPRESS("Kurier Zipp Express", "Express", "Następny dzień roboczy", 26.99, isExpress = true),
}

enum class ParcelSize(
  val code: String,
  val labelPl: String,
  val dimsPl: String,
  val maxWeightKg: Double,
  val surchargePln: Double,
) {
  A("A", "Gabaryt A", "maks. 8 × 38 × 64 cm", 25.0, 0.0),
  B("B", "Gabaryt B", "maks. 19 × 38 × 64 cm", 25.0, 3.0),
  C("C", "Gabaryt C", "maks. 41 × 38 × 64 cm", 25.0, 6.0),
}

enum class LabelFormat(val labelPl: String, val descPl: String) {
  PRINTABLE_PDF("Etykieta do druku (PDF)", "Drukujesz sam i naklejasz etykietę 100×150 mm"),
  DIGITAL_QR("Etykieta cyfrowa (kod na paczkę)", "Piszesz 9 cyfr markerem na paczce — Zipp naklei etykietę fizyczną"),
}

enum class PaymentMethod(val labelPl: String, val descPl: String, val requiresOnlineCode: Boolean) {
  BLIK("BLIK", "Szybki 6-cyfrowy kod z aplikacji banku", true),
  GOOGLE_PAY("Google Pay", "Szybka płatność portfelem Google", false),
  PAYPAL("PayPal", "Konto PayPal lub karta w portfelu", false),
  CARD("Karta Visa / Mastercard", "Płatność kartą debetową lub kredytową", false),
  REVOLUT_PAY("Revolut Pay", "Natychmiastowa płatność z aplikacji Revolut", false),
  TRANSFER_P24("Przelew / Przelewy24", "Szybki przelew bankowy", false),
  PAYPO("PayPo — zapłać później", "Odroczona płatność do 30 dni", false),
  PSC("paysafecard (PSC)", "Kod przedpłacony 16-cyfrowy", true),
  CASH_COD("Gotówka / przy nadaniu", "Opłacenie w punkcie lub przy odbiorze", false),
}

enum class PaymentStatus(val labelPl: String) {
  PENDING("Oczekuje na płatność"),
  PAID_SANDBOX("Opłacono"),
  PAID("Opłacono"),
  PAY_AT_DROPOFF("Płatność przy nadaniu"),
  FAILED("Niepowodzenie płatności"),
}
