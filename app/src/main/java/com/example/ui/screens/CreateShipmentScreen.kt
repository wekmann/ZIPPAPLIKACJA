package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payment
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ShipmentEntity
import com.example.data.local.UserEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.LabelFormat
import com.example.data.model.ParcelSize
import com.example.data.model.PaymentMethod
import com.example.data.model.ShipmentType
import com.example.data.repository.CreateShipmentInput
import androidx.compose.material.icons.outlined.Edit
import com.example.ui.components.DigitalCodeBadgeCard
import com.example.ui.components.ZippLabelPreviewCard
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.ZippOrange
import com.example.ui.theme.ZippOrangeSoft
import com.example.util.ZippFormatters

private val STEP_TITLES = listOf(
  "1. Typ przesyłki",
  "2. Dane nadawcy",
  "3. Dane odbiorcy",
  "4. Metoda dostawy",
  "5. Wymiary i opcje",
  "6. Podsumowanie",
  "7. Format etykiety",
  "8. Płatność i potwierdzenie",
)

@Composable
fun CreateShipmentScreen(
  currentUser: UserEntity?,
  busy: Boolean,
  lastCreated: ShipmentEntity?,
  monoLogo: Boolean,
  onSubmit: (CreateShipmentInput) -> Unit,
  onResetCreated: () -> Unit,
  onOpenTracking: (String) -> Unit,
  onOpenPdf: (ShipmentEntity) -> Unit,
  onSharePdf: (ShipmentEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  var step by remember { mutableIntStateOf(0) }
  var validationError by remember { mutableStateOf<String?>(null) }

  var shipmentType by remember { mutableStateOf(ShipmentType.PARCEL) }
  var deliveryMethod by remember { mutableStateOf(DeliveryMethod.COURIER_STANDARD) }
  var parcelSize by remember { mutableStateOf(ParcelSize.B) }
  var weightText by remember { mutableStateOf("2.5") }
  var fragile by remember { mutableStateOf(false) }
  var codText by remember { mutableStateOf("0") }
  var notes by remember { mutableStateOf("") }
  var referenceNumber by remember { mutableStateOf("") }
  var maskPhone by remember { mutableStateOf(true) }
  var labelFormat by remember { mutableStateOf(LabelFormat.PRINTABLE_PDF) }

  // Sender (pre-filled only from real signed-in account, no mock defaults)
  var senderName by remember(currentUser) { mutableStateOf(currentUser?.fullName.orEmpty()) }
  var senderStreet by remember { mutableStateOf("") }
  var senderZip by remember { mutableStateOf("") }
  var senderCity by remember { mutableStateOf("") }
  var senderPhone by remember(currentUser) { mutableStateOf(currentUser?.phone.orEmpty()) }
  var senderEmail by remember(currentUser) { mutableStateOf(currentUser?.email.orEmpty()) }

  // Recipient
  var recipientName by remember { mutableStateOf("") }
  var recipientStreet by remember { mutableStateOf("") }
  var recipientZip by remember { mutableStateOf("") }
  var recipientCity by remember { mutableStateOf("") }
  var recipientPhone by remember { mutableStateOf("") }
  var recipientEmail by remember { mutableStateOf("") }

  // Payment
  var paymentMethod by remember { mutableStateOf(PaymentMethod.BLIK) }
  var blikCode by remember { mutableStateOf("") }
  var cardLastFour by remember { mutableStateOf("") }
  var pscPin by remember { mutableStateOf("") }

  val weightVal = weightText.replace(',', '.').toDoubleOrNull() ?: 1.0
  val codVal = codText.replace(',', '.').toDoubleOrNull() ?: 0.0
  val totalPrice =
    remember(shipmentType, deliveryMethod, parcelSize, weightVal, fragile, codVal) {
      ZippFormatters.calculatePrice(shipmentType, deliveryMethod, parcelSize, weightVal, fragile, codVal)
    }

  if (lastCreated != null) {
    LazyColumn(
      modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
      contentPadding = PaddingValues(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
          shape = RoundedCornerShape(20.dp),
          color = StatusSuccessBg,
          border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.35f)),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(32.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Przesyłka została utworzona", style = MaterialTheme.typography.titleLarge, color = StatusSuccess)
              Text(
                "Numer: ${ZippFormatters.groupTracking(lastCreated.trackingNumber)}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
          }
        }
      }

      item {
        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          val isDigital = lastCreated.labelFormat == LabelFormat.DIGITAL_QR.name
          if (isDigital) {
            DigitalCodeBadgeCard(
              trackingNumber = lastCreated.trackingNumber,
              digitalCode = lastCreated.digitalCode,
              physicalLabelAttached = lastCreated.physicalLabelAttached,
            )
          } else {
            ZippLabelPreviewCard(shipment = lastCreated, monoLogo = monoLogo)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { onOpenPdf(lastCreated) },
              modifier = Modifier.weight(1f).height(48.dp).testTag("created_download_pdf_button"),
            ) {
              Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (isDigital) "Podgląd PDF" else "Pobierz PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
              onClick = { onSharePdf(lastCreated) },
              modifier = Modifier.weight(1f).height(48.dp).testTag("created_share_pdf_button"),
            ) {
              Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Udostępnij", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
          Button(
            onClick = { onOpenTracking(lastCreated.trackingNumber) },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("created_track_button"),
          ) {
            Text("Przejdź do śledzenia przesyłki")
          }
          OutlinedButton(
            onClick = {
              step = 0
              onResetCreated()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("created_new_shipment_button"),
          ) {
            Text("Nadaj kolejną przesyłkę")
          }
        }
      }
    }
    return
  }

  fun validateCurrentStep(): String? {
    return when (step) {
      1 -> when {
        senderName.trim().length < 2 -> "Podaj imię i nazwisko lub firmę nadawcy."
        senderStreet.trim().length < 3 -> "Podaj ulicę i numer nadawcy."
        !ZippFormatters.isValidPolishZip(senderZip) -> "Kod pocztowy nadawcy musi mieć format XX-XXX."
        senderCity.trim().length < 2 -> "Podaj miasto nadawcy."
        senderPhone.filter { it.isDigit() }.length < 9 -> "Podaj poprawny telefon nadawcy."
        !ZippFormatters.isValidEmail(senderEmail) -> "Podaj poprawny e-mail nadawcy."
        else -> null
      }
      2 -> when {
        recipientName.trim().length < 2 -> "Podaj imię i nazwisko lub firmę odbiorcy."
        recipientStreet.trim().length < 3 -> "Podaj ulicę i numer odbiorcy."
        !ZippFormatters.isValidPolishZip(recipientZip) -> "Kod pocztowy odbiorcy musi mieć format XX-XXX."
        recipientCity.trim().length < 2 -> "Podaj miasto odbiorcy."
        recipientPhone.filter { it.isDigit() }.length < 9 -> "Podaj poprawny telefon odbiorcy."
        !ZippFormatters.isValidEmail(recipientEmail) -> "Podaj poprawny e-mail odbiorcy."
        else -> null
      }
      4 -> when {
        weightVal <= 0.0 || weightVal > 30.0 -> "Waga musi mieścić się w przedziale 0,1–30 kg."
        codVal < 0.0 || codVal > 10_000.0 -> "Kwota pobrania musi być w zakresie 0–10 000 PLN."
        else -> null
      }
      7 -> when (paymentMethod) {
        PaymentMethod.BLIK -> if (blikCode.filter { it.isDigit() }.length != 6) "Wpisz 6-cyfrowy kod BLIK (testowy)." else null
        PaymentMethod.PSC -> if (pscPin.filter { it.isDigit() }.length != 16) "Wpisz 16-cyfrowy kod paysafecard (testowy)." else null
        PaymentMethod.CARD -> if (cardLastFour.filter { it.isDigit() }.length < 4) "Wpisz 4 ostatnie cyfry karty (testowo)." else null
        else -> null
      }
      else -> null
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Nadaj przesyłkę", style = MaterialTheme.typography.headlineLarge)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(
            STEP_TITLES[step],
            style = MaterialTheme.typography.titleMedium,
            color = ZippOrange,
          )
          Text(
            "Krok ${step + 1} z ${STEP_TITLES.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val wizardProgress by androidx.compose.animation.core.animateFloatAsState(
          targetValue = (step + 1).toFloat() / STEP_TITLES.size.toFloat(),
          animationSpec = androidx.compose.animation.core.tween(if (reduced) 0 else 280),
          label = "wizardProgress",
        )
        LinearProgressIndicator(
          progress = { wizardProgress },
          modifier = Modifier.fillMaxWidth().height(8.dp),
          color = ZippOrange,
          trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        AnimatedContent(
          targetState = step,
          transitionSpec = {
            if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else fadeIn(tween(200)) togetherWith fadeOut(tween(150))
          },
          label = "createStep",
        ) { currentStep ->
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (currentStep) {
              0 -> {
                Text("Wybierz rodzaj nadawanej przesyłki:", style = MaterialTheme.typography.titleMedium)
                ShipmentType.entries.forEach { t ->
                  OptionCard(
                    title = t.labelPl,
                    subtitle = t.descPl,
                    trailing = if (t.surchargePln == 0.0) "standard" else if (t.surchargePln > 0) "+${ZippFormatters.formatPln(t.surchargePln)}" else ZippFormatters.formatPln(t.surchargePln),
                    selected = shipmentType == t,
                    onClick = { shipmentType = t },
                    testTag = "type_${t.name.lowercase()}",
                  )
                }
              }

              1 -> {
                OutlinedTextField(senderName, { senderName = it }, label = { Text("Imię i nazwisko / firma") }, modifier = Modifier.fillMaxWidth().testTag("sender_name"))
                OutlinedTextField(senderStreet, { senderStreet = it }, label = { Text("Ulica i numer") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(senderZip, { senderZip = it }, label = { Text("Kod (XX-XXX)") }, modifier = Modifier.weight(0.4f))
                  OutlinedTextField(senderCity, { senderCity = it }, label = { Text("Miasto") }, modifier = Modifier.weight(0.6f))
                }
                OutlinedTextField(senderPhone, { senderPhone = it }, label = { Text("Telefon") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(senderEmail, { senderEmail = it }, label = { Text("E-mail") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
              }

              2 -> {
                OutlinedTextField(recipientName, { recipientName = it }, label = { Text("Imię i nazwisko / firma") }, modifier = Modifier.fillMaxWidth().testTag("recipient_name"))
                OutlinedTextField(recipientStreet, { recipientStreet = it }, label = { Text("Ulica i numer") }, modifier = Modifier.fillMaxWidth().testTag("recipient_street"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(recipientZip, { recipientZip = it }, label = { Text("Kod (XX-XXX)") }, modifier = Modifier.weight(0.4f).testTag("recipient_zip"))
                  OutlinedTextField(recipientCity, { recipientCity = it }, label = { Text("Miasto") }, modifier = Modifier.weight(0.6f).testTag("recipient_city"))
                }
                OutlinedTextField(recipientPhone, { recipientPhone = it }, label = { Text("Telefon") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth().testTag("recipient_phone"))
                OutlinedTextField(recipientEmail, { recipientEmail = it }, label = { Text("E-mail") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth().testTag("recipient_email"))
              }

              3 -> {
                Text("Wybierz sposób doręczenia:", style = MaterialTheme.typography.titleMedium)
                DeliveryMethod.entries.forEach { m ->
                  OptionCard(
                    title = m.labelPl,
                    subtitle = m.etaPl,
                    trailing = ZippFormatters.formatPln(m.basePricePln),
                    selected = deliveryMethod == m,
                    onClick = { deliveryMethod = m },
                    testTag = "method_${m.name.lowercase()}",
                  )
                }
              }

              4 -> {
                Text("Gabaryt paczki:", style = MaterialTheme.typography.titleMedium)
                ParcelSize.entries.forEach { s ->
                  OptionCard(
                    title = s.labelPl,
                    subtitle = s.dimsPl,
                    trailing = if (s.surchargePln > 0) "+${ZippFormatters.formatPln(s.surchargePln)}" else "w cenie",
                    selected = parcelSize == s,
                    onClick = { parcelSize = s },
                    testTag = "size_${s.code.lowercase()}",
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("Waga (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedTextField(
                    value = codText,
                    onValueChange = { codText = it },
                    label = { Text("Pobranie (PLN)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("Oznaczenie KRUCHE (+5,00 PLN)", style = MaterialTheme.typography.bodyMedium)
                    Text("Czarna etykieta ostrzegawcza na liście", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Switch(checked = fragile, onCheckedChange = { fragile = it })
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Maskuj telefon odbiorcy na etykiecie", style = MaterialTheme.typography.bodyMedium)
                  Switch(checked = maskPhone, onCheckedChange = { maskPhone = it })
                }
                OutlinedTextField(referenceNumber, { referenceNumber = it }, label = { Text("Nr referencyjny (opcjonalnie)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it }, label = { Text("Uwagi dla kuriera (opcjonalnie)") }, modifier = Modifier.fillMaxWidth())
              }

              5 -> {
                Text("Sprawdź dane zamówienia:", style = MaterialTheme.typography.titleMedium)
                SummaryRow("Typ przesyłki", shipmentType.labelPl)
                SummaryRow("Dostawa", "${deliveryMethod.labelPl} (${deliveryMethod.chipPl})")
                SummaryRow("Gabaryt / Waga", "${parcelSize.code} · ${ZippFormatters.formatKg(weightVal)}")
                SummaryRow("Nadawca", "$senderName\n$senderStreet, $senderZip $senderCity")
                SummaryRow("Odbiorca", "$recipientName\n$recipientStreet, $recipientZip $recipientCity")
                SummaryRow("Rejon / Dest.", "${ZippFormatters.regionCode(recipientZip)} · ${ZippFormatters.destinationCode(recipientCity, recipientZip)}")
                if (fragile) SummaryRow("Dodatki", "KRUCHE (+5,00 PLN)")
                if (codVal > 0.0) SummaryRow("Pobranie", ZippFormatters.formatPln(codVal))
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("Razem do zapłaty", style = MaterialTheme.typography.titleLarge)
                  Text(ZippFormatters.formatPln(totalPrice), style = MaterialTheme.typography.titleLarge, color = ZippOrange)
                }
              }

              6 -> {
                Text("Wybierz format etykiety:", style = MaterialTheme.typography.titleMedium)
                LabelFormat.entries.forEach { f ->
                  OptionCard(
                    title = f.labelPl,
                    subtitle = f.descPl,
                    trailing = if (f == LabelFormat.PRINTABLE_PDF) "PDF" else "KOD",
                    selected = labelFormat == f,
                    onClick = { labelFormat = f },
                    leadingIcon = {
                      Icon(
                        if (f == LabelFormat.PRINTABLE_PDF) Icons.Outlined.PictureAsPdf else Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = if (labelFormat == f) ZippOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    },
                    testTag = "label_${f.name.lowercase()}",
                  )
                }
              }

              7 -> {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = ZippOrangeSoft,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(18.dp))
                    Text(
                      "Tryb testowy płatności: transakcje nie obciążają realnych kont. Podłączenie bramki produkcyjnej opisano w dokumentacji wdrożenia.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
                PaymentMethod.entries.forEach { pm ->
                  OptionCard(
                    title = pm.labelPl,
                    subtitle = pm.descPl,
                    trailing = if (pm == PaymentMethod.CASH_COD) "w punkcie" else "online",
                    selected = paymentMethod == pm,
                    onClick = { paymentMethod = pm },
                    leadingIcon = {
                      Icon(
                        Icons.Outlined.Payment,
                        contentDescription = null,
                        tint = if (paymentMethod == pm) ZippOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    },
                    testTag = "pay_${pm.name.lowercase()}",
                  )
                }
                when (paymentMethod) {
                  PaymentMethod.BLIK -> OutlinedTextField(
                    value = blikCode,
                    onValueChange = { if (it.length <= 6) blikCode = it.filter(Char::isDigit) },
                    label = { Text("6-cyfrowy kod BLIK (testowy)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_blik_input"),
                  )
                  PaymentMethod.CARD -> OutlinedTextField(
                    value = cardLastFour,
                    onValueChange = { if (it.length <= 4) cardLastFour = it.filter(Char::isDigit) },
                    label = { Text("4 ostatnie cyfry karty (testowo)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_card_input"),
                  )
                  PaymentMethod.PSC -> OutlinedTextField(
                    value = pscPin,
                    onValueChange = { if (it.length <= 16) pscPin = it.filter(Char::isDigit) },
                    label = { Text("16-cyfrowy kod paysafecard (testowy)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_psc_input"),
                  )
                  else -> Unit
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("Kwota zamówienia", style = MaterialTheme.typography.titleMedium)
                  Text(ZippFormatters.formatPln(totalPrice), style = MaterialTheme.typography.titleLarge, color = ZippOrange)
                }
              }
            }

            if (validationError != null) {
              Text(
                validationError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }
      }
    }

    // Navigation Footer
    item {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (step > 0) {
          OutlinedButton(
            onClick = {
              validationError = null
              step--
            },
            modifier = Modifier.weight(1f).height(52.dp).testTag("create_prev_button"),
          ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Wstecz")
          }
        }
        Button(
          enabled = !busy,
          onClick = {
            val err = validateCurrentStep()
            if (err != null) {
              validationError = err
              return@Button
            }
            validationError = null
            if (step < STEP_TITLES.lastIndex) {
              step++
            } else {
              onSubmit(
                CreateShipmentInput(
                  shipmentType = shipmentType,
                  deliveryMethod = deliveryMethod,
                  parcelSize = parcelSize,
                  weightKg = weightVal,
                  fragile = fragile,
                  codAmountPln = codVal,
                  senderName = senderName,
                  senderStreet = senderStreet,
                  senderZip = senderZip,
                  senderCity = senderCity,
                  senderPhone = senderPhone,
                  senderEmail = senderEmail,
                  recipientName = recipientName,
                  recipientStreet = recipientStreet,
                  recipientZip = recipientZip,
                  recipientCity = recipientCity,
                  recipientPhone = recipientPhone,
                  recipientEmail = recipientEmail,
                  maskRecipientPhone = maskPhone,
                  notes = notes,
                  referenceNumber = referenceNumber,
                  labelFormat = labelFormat,
                  paymentMethod = paymentMethod,
                  blikCode = blikCode,
                  cardLastFour = cardLastFour,
                  pscPin = pscPin,
                )
              )
            }
          },
          modifier = Modifier.weight(1f).height(52.dp).testTag("create_next_button"),
        ) {
          if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
          } else {
            Text(
              if (step < STEP_TITLES.lastIndex) "Dalej (${ZippFormatters.formatPln(totalPrice)})"
              else "Opłać i utwórz przesyłkę",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun OptionCard(
  title: String,
  subtitle: String,
  trailing: String,
  selected: Boolean,
  onClick: () -> Unit,
  leadingIcon: (@Composable () -> Unit)? = null,
  testTag: String,
) {
  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = RoundedCornerShape(14.dp),
    color = if (selected) ZippOrangeSoft else MaterialTheme.colorScheme.surface,
    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ZippOrange else MaterialTheme.colorScheme.outline),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (leadingIcon != null) {
        leadingIcon()
      } else {
        Icon(
          if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
          contentDescription = null,
          tint = if (selected) ZippOrange else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Text(trailing, style = MaterialTheme.typography.labelLarge, color = if (selected) ZippOrange else MaterialTheme.colorScheme.onSurface)
    }
  }
}

@Composable
private fun SummaryRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.36f))
    Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(0.64f))
  }
}
