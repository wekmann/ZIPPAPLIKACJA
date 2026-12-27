package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.LocationOn
import com.example.data.firebase.CloudAddressEntry
import com.example.data.firebase.CloudLocker
import com.example.ui.components.LockerPickerDialog
import com.example.data.local.ShipmentEntity
import com.example.data.local.UserEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.LabelFormat
import com.example.data.model.ParcelSize
import com.example.data.model.PaymentMethod
import com.example.data.model.ShipmentType
import com.example.data.repository.CreateShipmentInput
import com.example.ui.components.DigitalCodeBadgeCard
import com.example.ui.components.PaymentMethodBadge
import com.example.ui.components.ZippAnimatedCheckmark
import com.example.ui.components.ZippAnimatedReveal
import com.example.ui.components.ZippEntrance
import com.example.ui.components.ZippLabelPreviewCard
import com.example.ui.components.zippPressClickable
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.ZippOrange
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
  savedShipments: List<ShipmentEntity> = emptyList(),
  addressBook: List<CloudAddressEntry> = emptyList(),
  activeLockers: List<CloudLocker> = emptyList(),
  favoriteLockerCodes: Set<String> = emptySet(),
  onToggleFavoriteLocker: (String) -> Unit = {},
  resendTemplate: ShipmentEntity? = null,
  onConsumeResendTemplate: () -> Unit = {},
  busy: Boolean,
  lastCreated: ShipmentEntity?,
  monoLogo: Boolean,
  onSubmit: (CreateShipmentInput) -> Unit,
  onResetCreated: () -> Unit,
  onOpenTracking: (String) -> Unit,
  onOpenPdf: (ShipmentEntity) -> Unit,
  onSharePdf: (ShipmentEntity) -> Unit,
  listState: LazyListState = rememberLazyListState(),
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  val palette = LocalZippColors.current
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

  // Sender (pre-filled only from signed-in account)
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
  var selectedLockerCode by remember { mutableStateOf("") }
  var showLockerPicker by remember { mutableStateOf(false) }

  // Payment
  var paymentMethod by remember { mutableStateOf(PaymentMethod.BLIK) }
  var blikCode by remember { mutableStateOf("") }
  var cardNetwork by remember { mutableStateOf("Visa") }
  var cardLastFour by remember { mutableStateOf("") }
  var pscPin by remember { mutableStateOf("") }

  LaunchedEffect(addressBook) {
    val defaultSender = addressBook.firstOrNull { it.entryType == "SENDER" && it.isDefault }
      ?: addressBook.firstOrNull { it.entryType == "SENDER" }
    if (defaultSender != null && senderStreet.isBlank()) {
      if (defaultSender.name.isNotBlank()) senderName = defaultSender.name
      senderStreet = defaultSender.street
      senderZip = defaultSender.zip
      senderCity = defaultSender.city
      if (defaultSender.phone.isNotBlank()) senderPhone = defaultSender.phone
      if (defaultSender.email.isNotBlank()) senderEmail = defaultSender.email
    }
  }

  LaunchedEffect(resendTemplate) {
    val t = resendTemplate ?: return@LaunchedEffect
    shipmentType = runCatching { ShipmentType.valueOf(t.shipmentType) }.getOrDefault(ShipmentType.PARCEL)
    deliveryMethod = runCatching { DeliveryMethod.valueOf(t.deliveryMethod) }.getOrDefault(DeliveryMethod.COURIER_STANDARD)
    parcelSize = runCatching { ParcelSize.valueOf(t.parcelSize) }.getOrDefault(ParcelSize.B)
    weightText = t.weightKg.toString()
    fragile = t.fragile
    codText = if (t.codAmountPln > 0.0) t.codAmountPln.toString() else "0"
    notes = t.notes
    maskPhone = t.maskRecipientPhone
    labelFormat = runCatching { LabelFormat.valueOf(t.labelFormat) }.getOrDefault(LabelFormat.PRINTABLE_PDF)
    senderName = t.senderName
    senderStreet = t.senderStreet
    senderZip = t.senderZip
    senderCity = t.senderCity
    senderPhone = t.senderPhone
    senderEmail = t.senderEmail
    recipientName = t.recipientName
    recipientStreet = t.recipientStreet
    recipientZip = t.recipientZip
    recipientCity = t.recipientCity
    recipientPhone = t.recipientPhone
    recipientEmail = t.recipientEmail
    step = 5
    validationError = null
    onConsumeResendTemplate()
  }

  val savedSenders = remember(addressBook) { addressBook.filter { it.entryType == "SENDER" } }
  val savedRecipients = remember(addressBook) { addressBook.filter { it.entryType == "RECIPIENT" } }

  val recentSenders =
    remember(savedShipments) {
      savedShipments
        .filter { it.senderStreet.isNotBlank() && it.senderZip.isNotBlank() }
        .distinctBy { "${it.senderName.lowercase()}|${it.senderStreet.lowercase()}" }
        .take(2)
    }
  val recentRecipients =
    remember(savedShipments) {
      savedShipments
        .filter { it.recipientStreet.isNotBlank() && it.recipientZip.isNotBlank() }
        .distinctBy { "${it.recipientName.lowercase()}|${it.recipientEmail.lowercase()}" }
        .take(3)
    }

  if (showLockerPicker) {
    LockerPickerDialog(
      lockers = activeLockers,
      favoriteCodes = favoriteLockerCodes,
      selectedCode = selectedLockerCode,
      onToggleFavorite = onToggleFavoriteLocker,
      onSelect = { lk ->
        selectedLockerCode = lk.code
        recipientStreet = "${lk.name} (${lk.street})"
        if (lk.zip.isNotBlank()) recipientZip = lk.zip
        if (lk.city.isNotBlank()) recipientCity = lk.city
        showLockerPicker = false
        validationError = null
      },
      onDismiss = { showLockerPicker = false },
    )
  }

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
      item(key = "created_banner") {
        ZippEntrance(delayMs = 0) {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
            shape = RoundedCornerShape(24.dp),
            color = palette.successBg,
            border = BorderStroke(1.dp, palette.successFg.copy(alpha = 0.38f)),
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              ZippAnimatedCheckmark(color = palette.successFg, size = 34.dp)
              Column(modifier = Modifier.weight(1f)) {
                Text("Przesyłka została utworzona", style = MaterialTheme.typography.titleLarge, color = palette.successFg)
                Text(
                  "Numer: ${ZippFormatters.groupTracking(lastCreated.trackingNumber)}",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }

      item(key = "created_actions") {
        ZippEntrance(delayMs = 60) {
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
    }
    return
  }

  fun validateCurrentStep(): String? =
    when (step) {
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
        PaymentMethod.BLIK -> if (blikCode.filter { it.isDigit() }.length != 6) "Wpisz 6-cyfrowy kod BLIK." else null
        PaymentMethod.PSC -> if (pscPin.filter { it.isDigit() }.length != 16) "Wpisz 16-cyfrowy kod paysafecard." else null
        PaymentMethod.CARD -> if (cardLastFour.filter { it.isDigit() }.length < 4) "Wpisz 4 ostatnie cyfry karty $cardNetwork." else null
        else -> null
      }
      else -> null
    }

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "wizard_header") {
      Column(modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Nadaj przesyłkę", style = MaterialTheme.typography.headlineLarge)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(
            STEP_TITLES[step],
            style = MaterialTheme.typography.titleMedium,
            color = palette.orangeFg,
          )
          Text(
            "Krok ${step + 1} z ${STEP_TITLES.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        // Smooth pill-dot step progress bar
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          STEP_TITLES.indices.forEach { idx ->
            val active = idx == step
            val done = idx < step
            val barColor by animateColorAsState(
              targetValue = when {
                active -> ZippOrange
                done -> ZippOrange.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.surfaceVariant
              },
              animationSpec = tween(if (reduced) 0 else 220),
              label = "stepDotColor",
            )
            val heightDp by animateDpAsState(
              targetValue = if (active) 8.dp else 6.dp,
              animationSpec = spring(stiffness = Spring.StiffnessMedium),
              label = "stepDotHeight",
            )
            Box(
              modifier =
                Modifier
                  .weight(if (active) 1.8f else 1f)
                  .height(heightDp)
                  .clip(CircleShape)
                  .background(barColor)
                  .align(Alignment.CenterVertically)
            )
          }
        }
      }
    }

    item(key = "wizard_card") {
      Surface(
        modifier =
          Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
            .animateContentSize(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMedium)),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        shadowElevation = 1.dp,
      ) {
        AnimatedContent(
          targetState = step,
          transitionSpec = {
            if (reduced) {
              fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
              val dir = if (targetState > initialState) 1 else -1
              (fadeIn(tween(175)) + slideInHorizontally(tween(175)) { dir * it / 12 }) togetherWith
                (fadeOut(tween(120)) + slideOutHorizontally(tween(120)) { -dir * it / 12 })
            }
          },
          label = "createStep",
        ) { currentStep ->
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            when (currentStep) {
              0 -> {
                Text("Wybierz rodzaj nadawanej przesyłki:", style = MaterialTheme.typography.titleMedium)
                ShipmentType.entries.forEach { t ->
                  OptionCard(
                    title = t.labelPl,
                    subtitle = t.descPl,
                    trailing =
                      when {
                        t.surchargePln == 0.0 -> "standard"
                        t.surchargePln > 0 -> "+${ZippFormatters.formatPln(t.surchargePln)}"
                        else -> ZippFormatters.formatPln(t.surchargePln)
                      },
                    selected = shipmentType == t,
                    onClick = { shipmentType = t },
                    testTag = "type_${t.name.lowercase()}",
                  )
                }
              }

              1 -> {
                if (savedSenders.isNotEmpty() || recentSenders.isNotEmpty()) {
                  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(savedSenders, key = { "book_s_${it.entryId}" }) { s ->
                      AssistChip(
                        onClick = {
                          if (s.name.isNotBlank()) senderName = s.name
                          senderStreet = s.street
                          senderZip = s.zip
                          senderCity = s.city
                          if (s.phone.isNotBlank()) senderPhone = s.phone
                          if (s.email.isNotBlank()) senderEmail = s.email
                          validationError = null
                        },
                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = ZippOrange) },
                        label = { Text("${s.label} (${s.city})", maxLines = 1) },
                      )
                    }
                    items(recentSenders, key = { it.trackingNumber }) { s ->
                      AssistChip(
                        onClick = {
                          senderName = s.senderName
                          senderStreet = s.senderStreet
                          senderZip = s.senderZip
                          senderCity = s.senderCity
                          senderPhone = s.senderPhone
                          if (s.senderEmail.isNotBlank()) senderEmail = s.senderEmail
                          validationError = null
                        },
                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = ZippOrange) },
                        label = { Text("Użyj: ${s.senderName} (${s.senderCity})", maxLines = 1) },
                      )
                    }
                  }
                }
                OutlinedTextField(senderName, { senderName = it }, label = { Text("Imię i nazwisko / firma") }, modifier = Modifier.fillMaxWidth().testTag("sender_name"))
                OutlinedTextField(senderStreet, { senderStreet = it }, label = { Text("Ulica i numer") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = senderZip,
                    onValueChange = { senderZip = ZippFormatters.formatPostalInput(it) },
                    label = { Text("Kod (XX-XXX)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.4f),
                  )
                  OutlinedTextField(senderCity, { senderCity = it }, label = { Text("Miasto") }, singleLine = true, modifier = Modifier.weight(0.6f))
                }
                OutlinedTextField(senderPhone, { senderPhone = it }, label = { Text("Telefon") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(senderEmail, { senderEmail = it }, label = { Text("E-mail") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
              }

              2 -> {
                if (savedRecipients.isNotEmpty() || recentRecipients.isNotEmpty()) {
                  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(savedRecipients, key = { "book_r_${it.entryId}" }) { r ->
                      AssistChip(
                        onClick = {
                          if (r.name.isNotBlank()) recipientName = r.name
                          recipientStreet = r.street
                          recipientZip = r.zip
                          recipientCity = r.city
                          if (r.phone.isNotBlank()) recipientPhone = r.phone
                          if (r.email.isNotBlank()) recipientEmail = r.email
                          validationError = null
                        },
                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = ZippOrange) },
                        label = { Text("${r.label} (${r.city})", maxLines = 1) },
                      )
                    }
                    items(recentRecipients, key = { it.trackingNumber }) { r ->
                      AssistChip(
                        onClick = {
                          recipientName = r.recipientName
                          recipientStreet = r.recipientStreet
                          recipientZip = r.recipientZip
                          recipientCity = r.recipientCity
                          recipientPhone = r.recipientPhone
                          recipientEmail = r.recipientEmail
                          validationError = null
                        },
                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = ZippOrange) },
                        label = { Text("${r.recipientName} (${r.recipientCity})", maxLines = 1) },
                      )
                    }
                  }
                }
                OutlinedTextField(recipientName, { recipientName = it }, label = { Text("Imię i nazwisko / firma") }, modifier = Modifier.fillMaxWidth().testTag("recipient_name"))
                OutlinedTextField(recipientStreet, { recipientStreet = it }, label = { Text("Ulica i numer") }, modifier = Modifier.fillMaxWidth().testTag("recipient_street"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = recipientZip,
                    onValueChange = { recipientZip = ZippFormatters.formatPostalInput(it) },
                    label = { Text("Kod (XX-XXX)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.4f).testTag("recipient_zip"),
                  )
                  OutlinedTextField(recipientCity, { recipientCity = it }, label = { Text("Miasto") }, singleLine = true, modifier = Modifier.weight(0.6f).testTag("recipient_city"))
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
                    onClick = {
                      deliveryMethod = m
                      if (!ZippFormatters.isLockerMethod(m.name)) selectedLockerCode = ""
                    },
                    testTag = "method_${m.name.lowercase()}",
                  )
                }
                ZippAnimatedReveal(visible = ZippFormatters.isLockerMethod(deliveryMethod.name)) {
                  Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.orangeBg.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, ZippOrange.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = ZippOrange)
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            if (selectedLockerCode.isNotBlank()) "Wybrany automat: $selectedLockerCode"
                            else "Wybierz automat paczkowy Zipp",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.orangeFg,
                          )
                          Text(
                            if (selectedLockerCode.isNotBlank()) "$recipientStreet, $recipientZip $recipientCity"
                            else "Dostępne automaty w sieci: ${activeLockers.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                      OutlinedButton(
                        onClick = { showLockerPicker = true },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_pick_locker_button"),
                      ) {
                        Text(if (selectedLockerCode.isNotBlank()) "Zmień automat paczkowy" else "Wybierz z listy / najbliższe GPS")
                      }
                    }
                  }
                }
              }

              4 -> {
                Text("Gabaryt paczki:", style = MaterialTheme.typography.titleMedium)
                ParcelSize.entries.forEach { s ->
                  val boxHeight = when (s) {
                    ParcelSize.A -> 14.dp
                    ParcelSize.B -> 22.dp
                    ParcelSize.C -> 32.dp
                  }
                  OptionCard(
                    title = s.labelPl,
                    subtitle = s.dimsPl,
                    trailing = if (s.surchargePln > 0) "+${ZippFormatters.formatPln(s.surchargePln)}" else "w cenie",
                    selected = parcelSize == s,
                    onClick = { parcelSize = s },
                    leadingIcon = {
                      Box(modifier = Modifier.width(34.dp).height(34.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(
                          modifier =
                            Modifier
                              .width(30.dp)
                              .height(boxHeight)
                              .background(
                                if (parcelSize == s) ZippOrange else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                RoundedCornerShape(7.dp),
                              ),
                          contentAlignment = Alignment.Center,
                        ) {
                          Text(
                            s.code,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                          )
                        }
                      }
                    },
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
                  Text("Oznaczenie KRUCHE (+5,00 PLN)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                  Switch(checked = fragile, onCheckedChange = { fragile = it })
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Maskuj telefon odbiorcy na etykiecie", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                  Switch(checked = maskPhone, onCheckedChange = { maskPhone = it })
                }
                OutlinedTextField(referenceNumber, { referenceNumber = it }, label = { Text("Nr referencyjny") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it }, label = { Text("Uwagi dla kuriera") }, modifier = Modifier.fillMaxWidth())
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
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text("Razem do zapłaty", style = MaterialTheme.typography.titleLarge)
                  AnimatedContent(
                    targetState = ZippFormatters.formatPln(totalPrice),
                    transitionSpec = {
                      if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                      else (fadeIn(tween(180)) + slideInVertically(tween(180)) { -it / 2 }) togetherWith
                        (fadeOut(tween(130)) + slideOutVertically(tween(130)) { it / 2 })
                    },
                    label = "summaryTotalPrice",
                  ) { priceText ->
                    Text(priceText, style = MaterialTheme.typography.titleLarge, color = palette.orangeFg)
                  }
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
                Text("Wybierz metodę płatności:", style = MaterialTheme.typography.titleMedium)
                PaymentMethod.entries.forEach { pm ->
                  OptionCard(
                    title = pm.labelPl,
                    subtitle = pm.descPl,
                    trailing = if (pm == PaymentMethod.CASH_COD) "w punkcie" else "online",
                    selected = paymentMethod == pm,
                    onClick = { paymentMethod = pm },
                    leadingIcon = { PaymentMethodBadge(method = pm) },
                    testTag = "pay_${pm.name.lowercase()}",
                  )
                }

                when (paymentMethod) {
                  PaymentMethod.BLIK -> OutlinedTextField(
                    value = blikCode,
                    onValueChange = { if (it.length <= 6) blikCode = it.filter(Char::isDigit) },
                    label = { Text("6-cyfrowy kod BLIK") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_blik_input"),
                  )
                  PaymentMethod.CARD -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      listOf("Visa", "Mastercard").forEach { net ->
                        FilterChip(
                          selected = cardNetwork == net,
                          onClick = { cardNetwork = net },
                          label = { Text(net) },
                          modifier = Modifier.testTag("card_network_${net.lowercase()}"),
                        )
                      }
                    }
                    OutlinedTextField(
                      value = cardLastFour,
                      onValueChange = { if (it.length <= 4) cardLastFour = it.filter(Char::isDigit) },
                      label = { Text("4 ostatnie cyfry karty $cardNetwork") },
                      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                      singleLine = true,
                      modifier = Modifier.fillMaxWidth().testTag("payment_card_input"),
                    )
                  }
                  PaymentMethod.PSC -> OutlinedTextField(
                    value = pscPin,
                    onValueChange = { if (it.length <= 16) pscPin = it.filter(Char::isDigit) },
                    label = { Text("16-cyfrowy kod paysafecard") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_psc_input"),
                  )
                  else -> Unit
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = palette.orangeBg,
                  border = BorderStroke(1.dp, ZippOrange.copy(alpha = 0.35f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    PaymentMethodBadge(method = paymentMethod)
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        "Wybrano: ${paymentMethod.labelPl}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        "Łącznie za przesyłkę",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                      )
                    }
                    AnimatedContent(
                      targetState = ZippFormatters.formatPln(totalPrice),
                      transitionSpec = {
                        if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else (fadeIn(tween(180)) + slideInVertically(tween(180)) { -it / 2 }) togetherWith
                          (fadeOut(tween(130)) + slideOutVertically(tween(130)) { it / 2 })
                      },
                      label = "paymentTotalPrice",
                    ) { priceText ->
                      Text(
                        priceText,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.orangeFg,
                        maxLines = 1,
                        softWrap = false,
                      )
                    }
                  }
                }
              }
            }

            ZippAnimatedReveal(visible = validationError != null) {
              Text(
                validationError.orEmpty(),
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
    item(key = "wizard_footer") {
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
            shape = RoundedCornerShape(999.dp),
          ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Wstecz")
          }
        }
        Button(
          enabled = !busy,
          shape = RoundedCornerShape(999.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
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
                  lockerCode = selectedLockerCode,
                )
              )
            }
          },
          modifier = Modifier.weight(1f).height(52.dp).testTag("create_next_button"),
        ) {
          if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
          } else {
            AnimatedContent(
              targetState = if (step < STEP_TITLES.lastIndex) "Dalej (${ZippFormatters.formatPln(totalPrice)})" else "Opłać i utwórz przesyłkę",
              transitionSpec = {
                if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else fadeIn(tween(160)) togetherWith fadeOut(tween(120))
              },
              label = "nextBtnLabel",
            ) { label ->
              Text(
                label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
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
  val palette = LocalZippColors.current
  val reduced = LocalReducedMotion.current
  val bg by animateColorAsState(
    targetValue = if (selected) palette.orangeBg else MaterialTheme.colorScheme.surface,
    animationSpec = tween(if (reduced) 0 else 180),
    label = "optionBg",
  )
  val borderColor by animateColorAsState(
    targetValue = if (selected) ZippOrange else MaterialTheme.colorScheme.outline,
    animationSpec = tween(if (reduced) 0 else 180),
    label = "optionBorder",
  )
  val borderWidth by animateDpAsState(
    targetValue = if (selected) 2.dp else 1.dp,
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "optionBorderWidth",
  )
  // Always crisp readable text on both light & dark themes (never white-on-white!)
  val titleColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
  val subtitleColor =
    if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
    else MaterialTheme.colorScheme.onSurfaceVariant
  val trailingColor = if (selected) palette.orangeFg else MaterialTheme.colorScheme.onSurface

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .zippPressClickable(pressedScale = 0.98f, onClick = onClick)
        .testTag(testTag),
    shape = RoundedCornerShape(18.dp),
    color = bg,
    contentColor = titleColor,
    border = BorderStroke(borderWidth, borderColor),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (leadingIcon != null) {
        leadingIcon()
      } else {
        Icon(
          if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
          contentDescription = null,
          tint = if (selected) palette.orangeFg else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          title,
          style = MaterialTheme.typography.titleMedium,
          color = titleColor,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = subtitleColor,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        trailing,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = trailingColor,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
private fun SummaryRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(
      label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.36f),
    )
    Text(
      value,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(0.64f),
    )
  }
}
