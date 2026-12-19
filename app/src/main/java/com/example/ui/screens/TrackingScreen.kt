package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ShipmentEntity
import com.example.data.local.StatusHistoryEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.LabelFormat
import com.example.data.model.ParcelSize
import com.example.data.model.ShipmentStatus
import com.example.ui.components.DigitalCodeBadgeCard
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.components.StatusTimeline
import com.example.ui.components.ZippLabelPreviewCard
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters
import kotlinx.coroutines.delay

@Composable
fun TrackingScreen(
  activeTracking: String,
  allShipments: List<ShipmentEntity>,
  shipment: ShipmentEntity?,
  history: List<StatusHistoryEntity>,
  monoLogo: Boolean,
  onToggleMonoLogo: (Boolean) -> Unit,
  onSearch: (String) -> Unit,
  onOpenPdf: (ShipmentEntity) -> Unit,
  onSharePdf: (ShipmentEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var input by remember(activeTracking) { mutableStateOf(activeTracking) }
  var previewTab by remember { mutableIntStateOf(0) }

  LaunchedEffect(shipment?.trackingNumber, shipment?.labelFormat) {
    if (shipment != null) {
      previewTab = if (shipment.labelFormat == LabelFormat.DIGITAL_QR.name) 1 else 0
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Column(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp)) {
        Text("Śledzenie przesyłki", style = MaterialTheme.typography.headlineLarge)
        Text(
          "Sprawdź aktualny status, kod na paczkę lub pobierz fizyczną etykietę PDF.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = input,
          onValueChange = { input = it },
          label = { Text("Numer przesyłki") },
          leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("tracking_search_input"),
        )
        Button(
          onClick = { onSearch(input.trim()) },
          modifier = Modifier.height(54.dp).testTag("tracking_search_button"),
        ) {
          Text("Szukaj")
        }
      }
    }

    if (allShipments.isNotEmpty()) {
      item {
        LazyRow(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(allShipments.take(6)) { s ->
            FilterChip(
              selected = s.trackingNumber == shipment?.trackingNumber,
              onClick = {
                input = s.trackingNumber
                onSearch(s.trackingNumber)
              },
              label = { Text(s.trackingNumber.takeLast(6), maxLines = 1) },
              modifier = Modifier.testTag("tracking_chip_${s.trackingNumber}"),
            )
          }
        }
      }
    }

    if (shipment == null) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(36.dp))
            Text(
              if (allShipments.isEmpty()) "Brak przesyłek w bazie"
              else "Nie znaleziono przesyłki",
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              if (allShipments.isEmpty()) "Nadaj pierwszą przesyłkę w zakładce Nadaj, aby śledzić ją tutaj."
              else "Wpisz numer przesyłki, aby zobaczyć jej status i etykietę.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      val st = runCatching { ShipmentStatus.valueOf(shipment.status) }.getOrDefault(ShipmentStatus.CREATED)
      val method = runCatching { DeliveryMethod.valueOf(shipment.deliveryMethod) }.getOrDefault(DeliveryMethod.COURIER_STANDARD)
      val size = runCatching { ParcelSize.valueOf(shipment.parcelSize) }.getOrDefault(ParcelSize.A)

      item {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  ZippFormatters.groupTracking(shipment.trackingNumber),
                  style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                  "${shipment.senderCity} → ${shipment.recipientCity}  ·  ${shipment.destinationCode}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              ShipmentStatusBadge(status = st)
            }

            val targetProgress = (st.stepOrder.toFloat() / 9f).coerceIn(0.08f, 1f)
            val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
              targetValue = targetProgress,
              animationSpec = androidx.compose.animation.core.tween(450),
              label = "trackingProgress",
            )
            LinearProgressIndicator(
              progress = { animatedProgress },
              modifier = Modifier.fillMaxWidth().height(9.dp),
              color = ZippOrange,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
              strokeCap = StrokeCap.Round,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              InfoColumn("Usługa", method.chipPl)
              InfoColumn("Gabaryt", "${size.code} · ${ZippFormatters.formatKg(shipment.weightKg)}")
              InfoColumn("Rejon", shipment.regionCode)
              InfoColumn("Koszt", ZippFormatters.formatPln(shipment.pricePln))
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Aktualna lokalizacja", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(shipment.currentLocationText, style = MaterialTheme.typography.titleMedium)
                if (!shipment.assignedCourierName.isNullOrBlank()) {
                  Text(
                    "Kurier / rejon: ${shipment.assignedCourierName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            val deadline = shipment.pickupDeadlineAt
            if (shipment.status == ShipmentStatus.DELIVERED.name && deadline != null) {
              var nowMs by remember(deadline) { mutableLongStateOf(System.currentTimeMillis()) }
              LaunchedEffect(deadline) {
                while (true) {
                  delay(60_000L)
                  nowMs = System.currentTimeMillis()
                }
              }
              val expired = (deadline - nowMs) <= 0L
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (expired) StatusDangerBg else StatusWarningBg,
                border = BorderStroke(1.dp, (if (expired) StatusDanger else StatusWarning).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("tracking_locker_countdown"),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = if (expired) StatusDanger else StatusWarning,
                    modifier = Modifier.size(22.dp),
                  )
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      "Odbiór w automacie paczkowym (72 godz.)",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = if (expired) StatusDanger else StatusWarning,
                    )
                    Text(
                      ZippFormatters.formatPickupCountdown(deadline, nowMs),
                      style = MaterialTheme.typography.titleMedium,
                      color = if (expired) StatusDanger else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      "Termin odbioru: ${ZippFormatters.formatDateTime(deadline)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Label Preview + PDF Export
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Etykieta i kod przesyłki", style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = previewTab == 0,
                onClick = { previewTab = 0 },
                label = { Text("Etykieta PDF", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tracking_tab_label"),
              )
              FilterChip(
                selected = previewTab == 1,
                onClick = { previewTab = 1 },
                label = { Text("Kod na paczkę", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tracking_tab_qr"),
              )
            }

            AnimatedContent(
              targetState = previewTab,
              transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
              label = "labelPreviewSwitch",
            ) { tab ->
              if (tab == 0) {
                ZippLabelPreviewCard(shipment = shipment, monoLogo = monoLogo)
              } else {
                DigitalCodeBadgeCard(
                  trackingNumber = shipment.trackingNumber,
                  digitalCode = shipment.digitalCode,
                  physicalLabelAttached = shipment.physicalLabelAttached,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Logo mono (druk termiczny)", style = MaterialTheme.typography.bodySmall)
              Switch(
                checked = monoLogo,
                onCheckedChange = onToggleMonoLogo,
                modifier = Modifier.testTag("tracking_mono_logo_switch"),
              )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { onOpenPdf(shipment) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("tracking_download_pdf_button"),
              ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("PDF 100×150", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              OutlinedButton(
                onClick = { onSharePdf(shipment) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("tracking_share_pdf_button"),
              ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Udostępnij", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }

      // Vertical History Timeline
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Historia zdarzeń (${history.size})", style = MaterialTheme.typography.titleLarge)
            if (history.isEmpty()) {
              Text("Brak wpisów w historii.", style = MaterialTheme.typography.bodySmall)
            } else {
              StatusTimeline(history = history)
            }
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun InfoColumn(label: String, value: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
  }
}
