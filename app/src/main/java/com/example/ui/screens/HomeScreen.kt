package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ShipmentEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.ShipmentStatus
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.components.ZippAnimatedCounter
import com.example.ui.components.ZippEntrance
import com.example.ui.components.ZippParcelSkeletonCard
import com.example.ui.components.ZippSlidingProgressTrack
import com.example.ui.components.ZippWordmark
import com.example.ui.components.statusColors
import com.example.ui.components.zippPressClickable
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.RobotoMono
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters

@Composable
fun HomeScreen(
  shipments: List<ShipmentEntity>,
  unreadNotifications: Int,
  currentUserEmail: String? = null,
  isLoading: Boolean = false,
  isCloudSynced: Boolean = true,
  onTrackSubmit: (String) -> Unit,
  onCopyCode: (String) -> Unit = {},
  onGoTrack: () -> Unit,
  onGoCreate: () -> Unit,
  onGoAccount: () -> Unit,
  listState: LazyListState = rememberLazyListState(),
  modifier: Modifier = Modifier,
) {
  val palette = LocalZippColors.current
  val reduced = LocalReducedMotion.current
  val stats =
    remember(shipments) {
      val active = shipments.count {
        it.status != ShipmentStatus.DELIVERED.name && it.status != ShipmentStatus.RETURNED_TO_SENDER.name
      }
      val inTransit = shipments.count {
        it.status == ShipmentStatus.RECEIVED_AT_SORTING.name ||
          it.status == ShipmentStatus.SORTING.name ||
          it.status == ShipmentStatus.DISPATCHED_TO_HUB.name ||
          it.status == ShipmentStatus.RECEIVED_AT_HUB.name ||
          it.status == ShipmentStatus.ASSIGNED_TO_COURIER.name ||
          it.status == ShipmentStatus.OUT_FOR_DELIVERY.name
      }
      val delivered = shipments.count { it.status == ShipmentStatus.DELIVERED.name }
      Triple(active, inTransit, delivered)
    }
  val spotlight =
    remember(shipments) {
      shipments.firstOrNull {
        it.status == ShipmentStatus.DELIVERED.name && it.pickupDeadlineAt != null &&
          (it.pickupDeadlineAt - System.currentTimeMillis()) > 0L
      } ?: shipments.firstOrNull {
        it.status != ShipmentStatus.DELIVERED.name && it.status != ShipmentStatus.RETURNED_TO_SENDER.name
      } ?: shipments.firstOrNull()
    }
  var directionFilter by remember { mutableIntStateOf(0) } // 0=Wszystkie, 1=Odbierane, 2=Nadane
  val recent =
    remember(shipments, directionFilter, currentUserEmail) {
      val filtered =
        when (directionFilter) {
          1 -> shipments.filter { ZippFormatters.isIncomingFor(it, currentUserEmail) }
          2 -> shipments.filter { !ZippFormatters.isIncomingFor(it, currentUserEmail) }
          else -> shipments
        }
      filtered.take(8)
    }

  Column(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
  ) {
    // Solid flat courier top app bar (InPost Mobile / Mój DHL / DPD style)
    Surface(
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isCloudSynced) {
              Box(
                modifier =
                  Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(palette.successFg)
              )
            }
            ZippWordmark(markSize = 30.dp, textSize = 22.sp)
          }
          IconButton(
            onClick = onGoAccount,
            modifier = Modifier.testTag("home_notifications_button"),
          ) {
            BadgedBox(
              badge = {
                if (unreadNotifications > 0) {
                  Badge(containerColor = ZippOrange, contentColor = Color.White) {
                    Text(if (unreadNotifications > 9) "9+" else "$unreadNotifications")
                  }
                }
              }
            ) {
              Icon(
                Icons.Outlined.Notifications,
                contentDescription = stringResource(R.string.cd_notifications),
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
        AnimatedVisibility(
          visible = isLoading,
          enter = fadeIn(tween(120)) + expandVertically(),
          exit = fadeOut(tween(180)) + shrinkVertically(),
        ) {
          ZippSlidingProgressTrack(
            color = ZippOrange,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().height(2.dp),
          )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
      }
    }

    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Immediate tracking search bar right under the header (no marketing stock banner)
      item(key = "track_bar") {
        ZippEntrance(delayMs = 0) {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              QuickTrackBar(onTrackSubmit = onTrackSubmit, onGoTrack = onGoTrack)

              Button(
                onClick = onGoCreate,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("home_send_cta"),
              ) {
                Icon(Icons.Outlined.AddBox, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                  "Nadaj paczkę",
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                CompactActionTile(
                  icon = Icons.Outlined.Search,
                  label = "Śledź",
                  onClick = onGoTrack,
                  tag = "home_track_cta",
                  modifier = Modifier.weight(1f),
                )
                CompactActionTile(
                  icon = Icons.Outlined.QrCode2,
                  label = "Etykiety",
                  onClick = { if (spotlight != null) onTrackSubmit(spotlight.trackingNumber) else onGoTrack() },
                  tag = "home_labels_cta",
                  modifier = Modifier.weight(1f),
                )
                CompactActionTile(
                  icon = Icons.Outlined.Notifications,
                  label = "Alerty",
                  badgeCount = unreadNotifications,
                  onClick = onGoAccount,
                  tag = "home_alerts_cta",
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }

      item(key = "metrics") {
        ZippEntrance(delayMs = 45) {
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 0.5.dp,
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(22.dp)).zippPressClickable(pressedScale = 0.985f, onClick = onGoTrack),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StatCell(count = stats.first, label = "Aktywne", accentColor = palette.orangeFg, modifier = Modifier.weight(1f))
              Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline))
              StatCell(count = stats.second, label = "W drodze", accentColor = palette.infoFg, modifier = Modifier.weight(1f))
              Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline))
              StatCell(count = stats.third, label = "Doręczone", accentColor = palette.successFg, modifier = Modifier.weight(1f))
            }
          }
        }
      }

      // Section Header + clean underline/segment filter
      item(key = "parcels_header") {
        Column(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "Twoje przesyłki",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              "${shipments.size}",
              fontFamily = RobotoMono,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (shipments.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              val filters = listOf("Wszystkie", "Odbierane", "Nadane")
              items(filters.size) { idx ->
                val selected = directionFilter == idx
                val chipBg by animateColorAsState(
                  targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface,
                  animationSpec = tween(if (reduced) 0 else 180),
                  label = "filterChipBg",
                )
                val chipFg by animateColorAsState(
                  targetValue = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                  animationSpec = tween(if (reduced) 0 else 180),
                  label = "filterChipFg",
                )
                Surface(
                  onClick = { directionFilter = idx },
                  shape = RoundedCornerShape(999.dp),
                  color = chipBg,
                  border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                  modifier = Modifier.height(48.dp).testTag("home_filter_$idx"),
                ) {
                  Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                      filters[idx],
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.SemiBold,
                      color = chipFg,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (isLoading && shipments.isEmpty()) {
        item(key = "skeleton_1") {
          ZippParcelSkeletonCard(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp))
        }
        item(key = "skeleton_2") {
          ZippParcelSkeletonCard(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp))
        }
      } else if (recent.isEmpty()) {
        item(key = "recent_empty") {
          ZippEntrance(delayMs = 80) {
            Surface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .widthIn(max = 840.dp)
                  .clip(RoundedCornerShape(22.dp))
                  .zippPressClickable(pressedScale = 0.985f, onClick = onGoCreate),
              shape = RoundedCornerShape(22.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier.size(46.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    if (directionFilter == 1) "Brak przesyłek do odbioru"
                    else if (directionFilter == 2) "Brak nadanych przesyłek"
                    else "Brak przesyłek",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    "Nadaj pierwszą paczkę",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      } else {
        itemsIndexed(recent, key = { _, s -> "parcel_${s.trackingNumber}" }) { idx, s ->
          ZippEntrance(
            delayMs = (idx.coerceAtMost(4) * 35),
            modifier = Modifier.animateItem(
              fadeInSpec = tween(220),
              fadeOutSpec = tween(160),
              placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            ),
          ) {
            CourierParcelCard(
              shipment = s,
              isIncoming = ZippFormatters.isIncomingFor(s, currentUserEmail),
              onCopyCode = onCopyCode,
              onOpen = { onTrackSubmit(s.trackingNumber) },
              modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            )
          }
        }
      }

      // Flat clean service pricing list (like DPD / ORLEN Paczka cennik)
      item(key = "pricing") {
        ZippEntrance(delayMs = 110) {
          Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              "Usługi i ceny",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(
              modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)),
              shape = RoundedCornerShape(24.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
              shadowElevation = 0.5.dp,
            ) {
              Column {
                DeliveryMethod.entries.forEachIndexed { idx, method ->
                  val methodIcon = when {
                    method.isExpress -> Icons.Outlined.Bolt
                    method.name.startsWith("LOCKER_") -> Icons.Outlined.Warehouse
                    else -> Icons.Outlined.LocalShipping
                  }
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .zippPressClickable(pressedScale = 0.985f, onClick = onGoCreate)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Icon(methodIcon, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        method.labelPl,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        method.etaPl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Text(
                      "od ${ZippFormatters.formatPln(method.basePricePln)}",
                      fontFamily = RobotoMono,
                      fontWeight = FontWeight.Bold,
                      fontSize = 13.sp,
                      color = palette.orangeFg,
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                  if (idx < DeliveryMethod.entries.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                  }
                }
              }
            }
          }
        }
      }

      item(key = "bottom_spacer") { Spacer(Modifier.height(10.dp)) }
    }
  }
}

/** Signature InPost Mobile / Mój DHL / ORLEN Paczka parcel card with 4dp left status color bar. */
@Composable
private fun CourierParcelCard(
  shipment: ShipmentEntity,
  isIncoming: Boolean,
  onCopyCode: (String) -> Unit,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalZippColors.current
  val status = remember(shipment.status) {
    runCatching { ShipmentStatus.valueOf(shipment.status) }.getOrDefault(ShipmentStatus.CREATED)
  }
  val (accentFg, _) = statusColors(status)
  val stageIndex = when {
    status.stepOrder >= 9 -> 4
    status.stepOrder >= 7 -> 3
    status.stepOrder >= 3 -> 2
    else -> 1
  }

  Surface(
    modifier =
      modifier
        .clip(RoundedCornerShape(22.dp))
        .zippPressClickable(pressedScale = 0.982f, onClick = onOpen)
        .testTag("home_shipment_card_${shipment.trackingNumber}"),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    shadowElevation = 0.5.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = 12.dp, top = 14.dp, end = 14.dp, bottom = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Sleek rounded pill status indicator along left edge
      Box(
        modifier =
          Modifier
            .width(5.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(999.dp))
            .background(accentFg)
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(9.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Text(
              if (isIncoming) "ODBIERASZ" else "NADAJESZ",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              fontSize = 10.5.sp,
              letterSpacing = 0.6.sp,
              color = if (isIncoming) palette.infoFg else palette.orangeFg,
            )
            Text(
              "· ${shipment.senderCity} → ${shipment.recipientCity}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Icon(
            Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = "Otwórz śledzenie",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            ZippFormatters.groupTracking(shipment.trackingNumber),
            fontFamily = RobotoMono,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Spacer(Modifier.width(8.dp))
          ShipmentStatusBadge(status = status)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val inactiveTrack = MaterialTheme.colorScheme.surfaceVariant
          for (i in 1..4) {
            val segColor by animateColorAsState(
              targetValue = if (i <= stageIndex) accentFg else inactiveTrack,
              animationSpec = tween(durationMillis = 260, delayMillis = (i - 1) * 45),
              label = "parcelSegColor",
            )
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .height(5.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(segColor)
            )
          }
        }

        val deadline = shipment.pickupDeadlineAt
        if (shipment.status == ShipmentStatus.DELIVERED.name && deadline != null) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.warningBg)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = palette.warningFg, modifier = Modifier.size(15.dp))
            Text(
              "Odbiór w automacie: ${ZippFormatters.formatPickupCountdown(deadline)}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = palette.warningFg,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (shipment.digitalCode.isNotBlank()) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onCopyCode(shipment.digitalCode) }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                "KOD:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                ZippFormatters.groupDigitalCode(shipment.digitalCode),
                fontFamily = RobotoMono,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Icon(
              Icons.Outlined.ContentCopy,
              contentDescription = "Kopiuj kod",
              tint = palette.orangeFg,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CompactActionTile(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  tag: String,
  badgeCount: Int = 0,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.height(48.dp).testTag(tag),
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      BadgedBox(
        badge = {
          if (badgeCount > 0) {
            Badge(containerColor = ZippOrange, contentColor = Color.White) {
              Text(if (badgeCount > 9) "9+" else "$badgeCount")
            }
          }
        }
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(17.dp))
      }
      Spacer(Modifier.width(5.dp))
      Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun StatCell(
  count: Int,
  label: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(vertical = 10.dp, horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    ZippAnimatedCounter(
      count = count,
      fontFamily = RobotoMono,
      fontWeight = FontWeight.Bold,
      fontSize = 18.sp,
      color = accentColor,
    )
    Text(
      label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** Isolated input composable so typing never recomposes the rest of HomeScreen. */
@Composable
private fun QuickTrackBar(
  onTrackSubmit: (String) -> Unit,
  onGoTrack: () -> Unit,
) {
  var trackingQuery by remember { mutableStateOf("") }
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    OutlinedTextField(
      value = trackingQuery,
      onValueChange = { trackingQuery = it },
      placeholder = { Text("Wpisz numer przesyłki") },
      leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
      singleLine = true,
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.background,
          unfocusedContainerColor = MaterialTheme.colorScheme.background,
          focusedBorderColor = ZippOrange,
          unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          cursorColor = ZippOrange,
        ),
      shape = RoundedCornerShape(999.dp),
      modifier = Modifier.weight(1f).testTag("home_track_input"),
    )
    Button(
      onClick = {
        val target = trackingQuery.trim()
        if (target.isNotBlank()) onTrackSubmit(target) else onGoTrack()
      },
      shape = RoundedCornerShape(999.dp),
      colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.onSurface,
        contentColor = MaterialTheme.colorScheme.surface,
      ),
      elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
      modifier = Modifier.height(52.dp).testTag("home_track_button"),
    ) {
      Text("Szukaj", fontWeight = FontWeight.Bold)
    }
  }
}
