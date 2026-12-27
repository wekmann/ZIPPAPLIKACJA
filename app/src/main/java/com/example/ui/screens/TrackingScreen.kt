package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreTime
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.ImageBitmap
import com.example.data.firebase.CloudLocker
import com.example.ui.components.LockerPickerDialog
import com.example.util.BarcodeBitmapCache
import com.example.data.local.ShipmentEntity
import com.example.data.local.StatusHistoryEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.LabelFormat
import com.example.data.model.ParcelSize
import com.example.data.model.ShipmentStatus
import com.example.ui.components.DigitalCodeBadgeCard
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.components.StatusTimeline
import com.example.ui.components.ZippAnimatedCheckmark
import com.example.ui.components.ZippAnimatedReveal
import com.example.ui.components.ZippEntrance
import com.example.ui.components.ZippLabelPreviewCard
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.RobotoMono
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackingScreen(
  activeTracking: String,
  allShipments: List<ShipmentEntity>,
  shipment: ShipmentEntity?,
  history: List<StatusHistoryEntity>,
  monoLogo: Boolean,
  currentUserEmail: String? = null,
  activeLockers: List<CloudLocker> = emptyList(),
  favoriteLockerCodes: Set<String> = emptySet(),
  onToggleFavoriteLocker: (String) -> Unit = {},
  onToggleMonoLogo: (Boolean) -> Unit,
  onSearch: (String) -> Unit,
  onOpenPdf: (ShipmentEntity) -> Unit,
  onSharePdf: (ShipmentEntity) -> Unit,
  onShareStatus: (ShipmentEntity) -> Unit = {},
  onResend: (ShipmentEntity) -> Unit = {},
  onOpenLockerRemotely: (ShipmentEntity) -> Unit = {},
  onExtendPickupDeadline: (ShipmentEntity) -> Unit = {},
  onRedirectShipment: (ShipmentEntity, DeliveryMethod, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
  onCopied: (String) -> Unit = {},
  listState: LazyListState = rememberLazyListState(),
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val palette = LocalZippColors.current
  val reduced = LocalReducedMotion.current
  var input by remember(activeTracking) { mutableStateOf(activeTracking) }
  var previewTab by remember { mutableIntStateOf(0) }
  var listFilter by remember { mutableIntStateOf(0) } // 0=Wszystkie, 1=Aktywne, 2=Odbierane, 3=Nadane, 4=Doręczone
  var showFullDetails by remember(shipment?.trackingNumber) { mutableStateOf(false) }
  var showRemoteOpenDialog by remember(shipment?.trackingNumber) { mutableStateOf(false) }
  var showRedirectDialog by remember(shipment?.trackingNumber) { mutableStateOf(false) }
  var showRedirectLockerPicker by remember { mutableStateOf(false) }
  var redirectSelectedLocker by remember { mutableStateOf<CloudLocker?>(null) }

  val filteredChips =
    remember(allShipments, listFilter, currentUserEmail) {
      val base =
        when (listFilter) {
          1 -> allShipments.filter { it.status != ShipmentStatus.DELIVERED.name && it.status != ShipmentStatus.RETURNED_TO_SENDER.name }
          2 -> allShipments.filter { ZippFormatters.isIncomingFor(it, currentUserEmail) }
          3 -> allShipments.filter { !ZippFormatters.isIncomingFor(it, currentUserEmail) }
          4 -> allShipments.filter { it.status == ShipmentStatus.DELIVERED.name }
          else -> allShipments
        }
      base.take(12)
    }

  LaunchedEffect(shipment?.trackingNumber, shipment?.labelFormat) {
    if (shipment != null) {
      previewTab = if (shipment.labelFormat == LabelFormat.DIGITAL_QR.name) 1 else 0
    }
  }

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item(key = "track_header") {
      Column(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp)) {
        Text("Śledzenie przesyłki", style = MaterialTheme.typography.headlineLarge)
      }
    }

    item(key = "track_search") {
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
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.weight(1f).testTag("tracking_search_input"),
        )
        Button(
          onClick = { onSearch(input.trim()) },
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.height(54.dp).testTag("tracking_search_button"),
        ) {
          Text("Szukaj")
        }
      }
    }

    if (allShipments.isNotEmpty()) {
      item(key = "track_filters") {
        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val labels = listOf("Wszystkie", "Aktywne", "Odbierane", "Nadane", "Doręczone")
            items(labels.size) { idx ->
              FilterChip(
                selected = listFilter == idx,
                onClick = { listFilter = idx },
                label = { Text(labels[idx], maxLines = 1) },
              )
            }
          }
          if (filteredChips.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(filteredChips, key = { it.trackingNumber }) { s ->
                FilterChip(
                  selected = s.trackingNumber == shipment?.trackingNumber,
                  onClick = {
                    input = s.trackingNumber
                    onSearch(s.trackingNumber)
                  },
                  label = { Text(s.trackingNumber.takeLast(6), maxLines = 1) },
                  modifier = Modifier.animateItem().testTag("tracking_chip_${s.trackingNumber}"),
                )
              }
            }
          }
        }
      }
    }

    if (shipment == null) {
      item(key = "track_empty") {
        ZippEntrance(delayMs = 40) {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 0.5.dp,
          ) {
            Column(
              modifier = Modifier.padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(36.dp))
              Text(
                if (allShipments.isEmpty()) "Brak przesyłek"
                else "Nie znaleziono przesyłki",
                style = MaterialTheme.typography.titleLarge,
              )
              Text(
                if (allShipments.isEmpty()) "Nadaj pierwszą paczkę."
                else "Wpisz numer przesyłki.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    } else {
      val st = runCatching { ShipmentStatus.valueOf(shipment.status) }.getOrDefault(ShipmentStatus.CREATED)
      val method = runCatching { DeliveryMethod.valueOf(shipment.deliveryMethod) }.getOrDefault(DeliveryMethod.COURIER_STANDARD)
      val size = runCatching { ParcelSize.valueOf(shipment.parcelSize) }.getOrDefault(ParcelSize.A)

      item(key = "track_summary_${shipment.trackingNumber}") {
        ZippEntrance(delayMs = 0) {
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 1.dp,
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              val isIncoming = ZippFormatters.isIncomingFor(shipment, currentUserEmail)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isIncoming) palette.infoBg else palette.orangeBg,
                  ) {
                    Text(
                      if (isIncoming) "ODBIERASZ PACZKĘ" else "NADANA PRZEZ CIEBIE",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = if (isIncoming) palette.infoFg else palette.orangeFg,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      ZippFormatters.groupTracking(shipment.trackingNumber),
                      fontFamily = RobotoMono,
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(
                      onClick = {
                        ZippFormatters.copyToClipboard(context, "Numer Zipp", shipment.trackingNumber)
                        onCopied("Skopiowano numer ${shipment.trackingNumber}")
                      },
                      modifier = Modifier.testTag("tracking_copy_button"),
                    ) {
                      Icon(
                        Icons.Outlined.ContentCopy,
                        contentDescription = "Kopiuj numer przesyłki",
                        tint = ZippOrange,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                  Text(
                    "${shipment.senderCity} → ${shipment.recipientCity}  ·  ${shipment.destinationCode}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                ShipmentStatusBadge(status = st, animatePulse = true)
              }

              // 4-Stage Visual Milestone Strip (DHL / InPost inspired)
              DeliveryMilestoneStrip(status = st, reduced = reduced)

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoColumn("Usługa", method.chipPl, Modifier.weight(1f))
                InfoColumn("Gabaryt", "${size.code} · ${ZippFormatters.formatKg(shipment.weightKg)}", Modifier.weight(1f))
                InfoColumn("Rejon", shipment.regionCode, Modifier.weight(0.8f))
                InfoColumn("Koszt", ZippFormatters.formatPln(shipment.pricePln), Modifier.weight(1f))
              }

              TextButton(
                onClick = { showFullDetails = !showFullDetails },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                modifier = Modifier.testTag("tracking_toggle_details_button"),
              ) {
                Text(
                  if (showFullDetails) "Ukryj pełne dane adresowe" else "Pokaż nadawcę, odbiorcę i szczegóły",
                  style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                  if (showFullDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }

              ZippAnimatedReveal(visible = showFullDetails) {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nadawca: ${shipment.senderName}", style = MaterialTheme.typography.labelLarge)
                    Text(
                      "${shipment.senderStreet}, ${shipment.senderZip} ${shipment.senderCity} · ${shipment.senderEmail}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Odbiorca: ${shipment.recipientName}", style = MaterialTheme.typography.labelLarge)
                    val phoneTxt =
                      if (shipment.maskRecipientPhone) ZippFormatters.maskPhone(shipment.recipientPhone)
                      else shipment.recipientPhone
                    Text(
                      "${shipment.recipientStreet}, ${shipment.recipientZip} ${shipment.recipientCity} · tel. $phoneTxt",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (shipment.codAmountPln > 0.0 || shipment.fragile || shipment.notes.isNotBlank()) {
                      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (shipment.fragile) Text("Oznaczenie: KRUCHE", style = MaterialTheme.typography.labelSmall, color = palette.orangeFg)
                        if (shipment.codAmountPln > 0.0) Text("Pobranie: ${ZippFormatters.formatPln(shipment.codAmountPln)}", style = MaterialTheme.typography.labelSmall)
                        if (shipment.notes.isNotBlank()) Text("Uwagi: ${shipment.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                    }
                  }
                }
              }

              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text("Aktualna lokalizacja", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(shipment.currentLocationText, style = MaterialTheme.typography.titleMedium)
                  if (!shipment.assignedCourierName.isNullOrBlank()) {
                    Text(
                      "Rejon doręczenia: ${shipment.assignedCourierName}",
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
                val totalWindowMs = ZippFormatters.LOCKER_PICKUP_WINDOW_MS.toFloat()
                val remainingMs = (deadline - nowMs).coerceAtLeast(0L)
                val fraction = (remainingMs.toFloat() / totalWindowMs).coerceIn(0f, 1f)
                val animatedFraction by animateFloatAsState(
                  targetValue = fraction,
                  animationSpec = tween(if (reduced) 0 else 520),
                  label = "lockerCountdownFraction",
                )
                val expired = remainingMs <= 0L
                val fg = if (expired) palette.dangerFg else palette.warningFg
                val bg = if (expired) palette.dangerBg else palette.warningBg
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = bg,
                  border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
                  modifier = Modifier.fillMaxWidth().testTag("tracking_locker_countdown"),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Icon(Icons.Outlined.Schedule, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
                      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                          "Odbiór w automacie paczkowym (72 godz.)",
                          style = MaterialTheme.typography.labelLarge,
                          fontWeight = FontWeight.Bold,
                          color = fg,
                        )
                        Text(
                          ZippFormatters.formatPickupCountdown(deadline, nowMs),
                          style = MaterialTheme.typography.titleMedium,
                          color = if (expired) fg else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                          "Termin odbioru: ${ZippFormatters.formatDateTime(deadline)}",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                    LinearProgressIndicator(
                      progress = { animatedFraction },
                      modifier = Modifier.fillMaxWidth().height(6.dp),
                      color = fg,
                      trackColor = fg.copy(alpha = 0.18f),
                      strokeCap = StrokeCap.Round,
                    )

                    if (ZippFormatters.isLockerMethod(shipment.deliveryMethod) || shipment.destinationCode.contains("-")) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Button(
                          onClick = {
                            onOpenLockerRemotely(shipment)
                            showRemoteOpenDialog = true
                          },
                          colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                          shape = RoundedCornerShape(999.dp),
                          modifier = Modifier.weight(1f).height(48.dp).testTag("tracking_open_locker_button"),
                        ) {
                          Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                          Spacer(Modifier.width(6.dp))
                          Text(
                            if (shipment.lockerOpenedAtMs != null) "Skrytka otwarta" else "Otwórz skrytkę",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                        OutlinedButton(
                          enabled = !shipment.pickupExtended && !expired,
                          onClick = { onExtendPickupDeadline(shipment) },
                          shape = RoundedCornerShape(999.dp),
                          modifier = Modifier.weight(0.85f).height(48.dp).testTag("tracking_extend_pickup_button"),
                        ) {
                          Icon(Icons.Outlined.MoreTime, contentDescription = null, modifier = Modifier.size(18.dp))
                          Spacer(Modifier.width(4.dp))
                          Text(
                            if (shipment.pickupExtended) "Przedłużono" else "+24h odbiór",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                    }
                  }
                }
              }

              val canRedirect =
                shipment.status !in setOf(
                  ShipmentStatus.OUT_FOR_DELIVERY.name,
                  ShipmentStatus.DELIVERED.name,
                  ShipmentStatus.RETURNED_TO_SENDER.name,
                ) && shipment.redirectCount < 3

              if (canRedirect) {
                OutlinedButton(
                  onClick = {
                    redirectSelectedLocker = null
                    showRedirectDialog = true
                  },
                  shape = RoundedCornerShape(999.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tracking_redirect_button"),
                ) {
                  Icon(Icons.Outlined.AltRoute, contentDescription = null, modifier = Modifier.size(18.dp), tint = ZippOrange)
                  Spacer(Modifier.width(6.dp))
                  Text(
                    "Przekieruj paczkę (${3 - shipment.redirectCount} pozostałe)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                  onClick = { onShareStatus(shipment) },
                  modifier = Modifier.weight(1f).height(48.dp).testTag("tracking_share_status_button"),
                ) {
                  Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Udostępnij status", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                  onClick = { onResend(shipment) },
                  modifier = Modifier.weight(1f).height(48.dp).testTag("tracking_resend_button"),
                ) {
                  Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Nadaj ponownie", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }

      // Label Preview + PDF Export
      item(key = "track_label_${shipment.trackingNumber}") {
        ZippEntrance(delayMs = 55) {
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 0.5.dp,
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
                transitionSpec = {
                  if (reduced) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                  } else {
                    val dir = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(180)) + slideInHorizontally(tween(180)) { dir * it / 12 }) togetherWith
                      (fadeOut(tween(120)) + slideOutHorizontally(tween(120)) { -dir * it / 12 })
                  }
                },
                label = "labelPreviewSwitch",
              ) { tab ->
                if (tab == 0) {
                  ZippLabelPreviewCard(shipment = shipment, monoLogo = monoLogo)
                } else {
                  DigitalCodeBadgeCard(
                    trackingNumber = shipment.trackingNumber,
                    digitalCode = shipment.digitalCode,
                    physicalLabelAttached = shipment.physicalLabelAttached,
                    onCopied = { onCopied("Skopiowano kod na paczkę") },
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  "Logo mono (druk termiczny)",
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.weight(1f),
                )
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
      }

      // Vertical History Timeline
      item(key = "track_history_${shipment.trackingNumber}") {
        ZippEntrance(delayMs = 100) {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 0.5.dp,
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
    }

    item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
  }

  val activeShipment = shipment
  if (showRemoteOpenDialog && activeShipment != null) {
    val pickupPin = activeShipment.trackingNumber.takeLast(6)
    var qrBitmap by remember(activeShipment.trackingNumber) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(activeShipment.trackingNumber) {
      qrBitmap = BarcodeBitmapCache.getQr("ZIPP_OPEN|${activeShipment.trackingNumber}|$pickupPin", 340)
    }
    AlertDialog(
      onDismissRequest = { showRemoteOpenDialog = false },
      shape = RoundedCornerShape(28.dp),
      title = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ZippAnimatedCheckmark(color = palette.successFg, size = 28.dp)
          Text("Skrytka otwarta zdalnie", style = MaterialTheme.typography.titleLarge)
        }
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            "Automat: ${activeShipment.destinationCode.ifBlank { activeShipment.recipientCity }}",
            style = MaterialTheme.typography.labelLarge,
            color = palette.orangeFg,
          )
          Text(
            "Kod odbioru: $pickupPin",
            fontFamily = RobotoMono,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
          )
          qrBitmap?.let { bmp ->
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = Color.White,
              modifier = Modifier.padding(4.dp),
            ) {
              Image(
                bitmap = bmp,
                contentDescription = "Kod QR do odbioru z automatu",
                modifier = Modifier.size(180.dp).padding(10.dp),
              )
            }
          }
          Text(
            "Zeskanuj kod QR przy automacie lub wpisz 6-cyfrowy kod. Wyjmij paczkę i zamknij drzwiczki.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = { showRemoteOpenDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
          shape = RoundedCornerShape(999.dp),
        ) {
          Text("Gotowe")
        }
      },
    )
  }

  if (showRedirectLockerPicker) {
    LockerPickerDialog(
      lockers = activeLockers,
      favoriteCodes = favoriteLockerCodes,
      selectedCode = redirectSelectedLocker?.code.orEmpty(),
      onToggleFavorite = onToggleFavoriteLocker,
      onSelect = { lk ->
        redirectSelectedLocker = lk
        showRedirectLockerPicker = false
      },
      onDismiss = { showRedirectLockerPicker = false },
    )
  }

  if (showRedirectDialog && activeShipment != null) {
    var redirectToLocker by remember { mutableStateOf(true) }
    var newStreet by remember(activeShipment.trackingNumber) { mutableStateOf(activeShipment.recipientStreet) }
    var newZip by remember(activeShipment.trackingNumber) { mutableStateOf(activeShipment.recipientZip) }
    var newCity by remember(activeShipment.trackingNumber) { mutableStateOf(activeShipment.recipientCity) }
    var newNotes by remember(activeShipment.trackingNumber) { mutableStateOf(activeShipment.notes) }
    var errText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(redirectSelectedLocker) {
      redirectSelectedLocker?.let { lk ->
        newStreet = "${lk.name} (${lk.street})"
        if (lk.zip.isNotBlank()) newZip = lk.zip
        if (lk.city.isNotBlank()) newCity = lk.city
        errText = null
      }
    }

    AlertDialog(
      onDismissRequest = { showRedirectDialog = false },
      shape = RoundedCornerShape(28.dp),
      title = { Text("Przekieruj paczkę w trasie", style = MaterialTheme.typography.titleLarge) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = redirectToLocker,
              onClick = { redirectToLocker = true },
              label = { Text("Do automatu", maxLines = 1) },
            )
            FilterChip(
              selected = !redirectToLocker,
              onClick = { redirectToLocker = false },
              label = { Text("Nowy adres", maxLines = 1) },
            )
          }
          if (redirectToLocker) {
            OutlinedButton(
              onClick = { showRedirectLockerPicker = true },
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("redirect_pick_locker_button"),
            ) {
              Text(
                redirectSelectedLocker?.let { "${it.code} · ${it.city}" } ?: "Wybierz automat z listy",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          OutlinedTextField(
            value = newStreet,
            onValueChange = { newStreet = it; errText = null },
            label = { Text(if (redirectToLocker) "Automat / ulica" else "Nowa ulica i numer") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = newZip,
              onValueChange = { newZip = ZippFormatters.formatPostalInput(it); errText = null },
              label = { Text("Kod") },
              singleLine = true,
              modifier = Modifier.weight(0.42f),
            )
            OutlinedTextField(
              value = newCity,
              onValueChange = { newCity = it; errText = null },
              label = { Text("Miasto") },
              singleLine = true,
              modifier = Modifier.weight(0.58f),
            )
          }
          OutlinedTextField(
            value = newNotes,
            onValueChange = { newNotes = it },
            label = { Text("Uwagi (opcjonalnie)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (errText != null) {
            Text(errText.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
          }
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            if (newStreet.trim().length < 2 || newCity.trim().length < 2) {
              errText = "Uzupełnij ulicę/automat oraz miasto."
              return@Button
            }
            val method =
              if (redirectToLocker) DeliveryMethod.LOCKER_STANDARD
              else DeliveryMethod.COURIER_STANDARD
            val dest = redirectSelectedLocker?.code.orEmpty()
            onRedirectShipment(activeShipment, method, dest, newStreet, newZip, newCity, newNotes)
            showRedirectDialog = false
          },
          modifier = Modifier.testTag("redirect_confirm_button"),
        ) {
          Text("Potwierdź")
        }
      },
      dismissButton = {
        TextButton(onClick = { showRedirectDialog = false }) {
          Text("Anuluj")
        }
      },
    )
  }
}

private data class Milestone(val label: String, val icon: ImageVector, val minOrder: Int)

private val MILESTONES = listOf(
  Milestone("Nadana", Icons.Outlined.Inventory2, 0),
  Milestone("Sortownia", Icons.Outlined.Warehouse, 3),
  Milestone("W drodze", Icons.Outlined.LocalShipping, 7),
  Milestone("Gotowa", Icons.Outlined.CheckCircle, 9),
)

@Composable
private fun DeliveryMilestoneStrip(status: ShipmentStatus, reduced: Boolean) {
  val palette = LocalZippColors.current
  val currentOrder = status.stepOrder

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      MILESTONES.forEachIndexed { idx, m ->
        val reached = currentOrder >= m.minOrder
        val barColor by animateColorAsState(
          targetValue = if (reached) ZippOrange else MaterialTheme.colorScheme.surfaceVariant,
          animationSpec = tween(durationMillis = if (reduced) 0 else 280, delayMillis = if (reduced) 0 else idx * 55),
          label = "milestoneBar_$idx",
        )
        val labelColor by animateColorAsState(
          targetValue = if (reached) palette.orangeFg else MaterialTheme.colorScheme.onSurfaceVariant,
          animationSpec = tween(durationMillis = if (reduced) 0 else 280, delayMillis = if (reduced) 0 else idx * 55),
          label = "milestoneLabel_$idx",
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(barColor)
          )
          Text(
            m.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
          )
        }
      }
    }
  }
}

@Composable
private fun InfoColumn(label: String, value: String, modifier: Modifier = Modifier) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      value,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
