package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.example.ui.components.ZippEntrance
import com.example.ui.components.ZippShimmerBar
import com.example.ui.components.ZippWordmark
import com.example.ui.components.zippPressClickable
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.ZippInk
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters

@Composable
fun HomeScreen(
  shipments: List<ShipmentEntity>,
  unreadNotifications: Int,
  currentUserEmail: String? = null,
  onTrackSubmit: (String) -> Unit,
  onCopyCode: (String) -> Unit = {},
  onGoTrack: () -> Unit,
  onGoCreate: () -> Unit,
  onGoAccount: () -> Unit,
  listState: LazyListState = rememberLazyListState(),
  modifier: Modifier = Modifier,
) {
  val palette = LocalZippColors.current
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
      filtered.take(4)
    }

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top Brand Header
    item(key = "header") {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ZippWordmark(markSize = 34.dp, textSize = 26.sp)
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
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
        }
      }
    }

    // Hero Card with Logistics Banner & Quick Track Search
    item(key = "hero") {
      ZippEntrance(delayMs = 0) {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(24.dp),
          color = ZippInk,
          shadowElevation = 6.dp,
        ) {
          Column {
            Box(modifier = Modifier.fillMaxWidth().height(152.dp)) {
              Image(
                painter = painterResource(R.drawable.zipp_hero_logistics),
                contentDescription = stringResource(R.string.cd_hero_banner),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
              )
              Box(
                modifier =
                  Modifier
                    .fillMaxSize()
                    .background(
                      Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.08f), ZippInk.copy(alpha = 0.92f))
                      )
                    ),
              )
              Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
                shape = RoundedCornerShape(999.dp),
                color = ZippOrange,
              ) {
                Text(
                  "Sieć kurierska nowej generacji",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                )
              }
              Text(
                "Przesyłki z prędkością miasta",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp, vertical = 12.dp),
              )
            }

            Column(
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              QuickTrackBar(onTrackSubmit = onTrackSubmit, onGoTrack = onGoTrack)
            }
          }
        }
      }
    }

    // 4-Across Quick Action Grid (InPost / ORLEN Paczka / DHL style)
    item(key = "quick_actions") {
      ZippEntrance(delayMs = 40) {
        Row(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          QuickActionTile(
            icon = Icons.Outlined.AddBox,
            label = "Nadaj",
            highlight = true,
            onClick = onGoCreate,
            tag = "home_send_cta",
            modifier = Modifier.weight(1f),
          )
          QuickActionTile(
            icon = Icons.Outlined.Search,
            label = "Śledź",
            highlight = false,
            onClick = onGoTrack,
            tag = "home_track_cta",
            modifier = Modifier.weight(1f),
          )
          QuickActionTile(
            icon = Icons.Outlined.QrCode2,
            label = "Etykiety",
            highlight = false,
            onClick = { if (spotlight != null) onTrackSubmit(spotlight.trackingNumber) else onGoTrack() },
            tag = "home_labels_cta",
            modifier = Modifier.weight(1f),
          )
          QuickActionTile(
            icon = Icons.Outlined.Notifications,
            label = "Alerty",
            highlight = false,
            badgeCount = unreadNotifications,
            onClick = onGoAccount,
            tag = "home_alerts_cta",
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Active Shipment Spotlight Card (InPost style)
    if (spotlight != null) {
      item(key = "spotlight_${spotlight.trackingNumber}") {
        ZippEntrance(delayMs = 70) {
          ActiveSpotlightCard(
            shipment = spotlight,
            isIncoming = ZippFormatters.isIncomingFor(spotlight, currentUserEmail),
            onCopyCode = onCopyCode,
            onOpen = { onTrackSubmit(spotlight.trackingNumber) },
          )
        }
      }
    }

    // Animated Real Database Metrics Strip
    item(key = "metrics") {
      ZippEntrance(delayMs = 95) {
        Row(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          MetricPill(stats.first, "Aktywne", Icons.Outlined.Inventory2, onGoTrack, Modifier.weight(1f))
          MetricPill(stats.second, "W drodze", Icons.Outlined.LocalShipping, onGoTrack, Modifier.weight(1f))
          MetricPill(stats.third, "Doręczone", Icons.Outlined.CheckCircle, onGoTrack, Modifier.weight(1f))
        }
      }
    }

    // Recent Shipments Section Header + Direction Filter
    item(key = "recent_header") {
      ZippEntrance(delayMs = 80) {
        Column(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Ostatnie przesyłki", style = MaterialTheme.typography.titleLarge)
            if (shipments.isNotEmpty()) {
              Text(
                "${shipments.size} w bazie",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (shipments.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              val filters = listOf("Wszystkie", "Odbierane", "Nadane")
              items(filters.size) { idx ->
                FilterChip(
                  selected = directionFilter == idx,
                  onClick = { directionFilter = idx },
                  label = { Text(filters[idx], maxLines = 1) },
                  modifier = Modifier.testTag("home_filter_$idx"),
                )
              }
            }
          }
        }
      }
    }

    if (recent.isEmpty()) {
      item(key = "recent_empty") {
        ZippEntrance(delayMs = 130) {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp).clip(RoundedCornerShape(20.dp)).zippPressClickable(onClick = onGoCreate),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Image(
                painter = painterResource(R.drawable.zipp_courier_delivery),
                contentDescription = stringResource(R.string.cd_locker_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(74.dp).clip(RoundedCornerShape(14.dp)),
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Gotowy na pierwszą paczkę?", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Nadaj przesyłkę z etykietą PDF lub kodem 9 cyfr pisanym markerem na paczce.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Icon(
                Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = "Nadaj paczkę",
                tint = ZippOrange,
              )
            }
          }
        }
      }
    } else {
      itemsIndexed(recent, key = { _, s -> "recent_${s.trackingNumber}" }) { idx, s ->
        val st = remember(s.status) {
          runCatching { ShipmentStatus.valueOf(s.status) }.getOrDefault(ShipmentStatus.CREATED)
        }
        ZippEntrance(delayMs = idx * 20, modifier = Modifier.animateItem()) {
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .clip(RoundedCornerShape(18.dp))
                .zippPressClickable { onTrackSubmit(s.trackingNumber) }
                .testTag("home_shipment_card_${s.trackingNumber}"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier.size(44.dp).background(palette.orangeBg, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ZippOrange)
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  ZippFormatters.groupTracking(s.trackingNumber),
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val isIncoming = ZippFormatters.isIncomingFor(s, currentUserEmail)
                val directionTag = if (isIncoming) "Odbierasz" else "Nadajesz"
                val codeSuffix =
                  if (s.digitalCode.isNotBlank()) " · Kod: ${ZippFormatters.groupDigitalCode(s.digitalCode)}"
                  else ""
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isIncoming) palette.infoBg else palette.orangeBg,
                  ) {
                    Text(
                      directionTag,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = if (isIncoming) palette.infoFg else palette.orangeFg,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                  Text(
                    "${s.senderCity} → ${s.recipientCity}$codeSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                }
                ShipmentStatusBadge(status = st, animatePulse = false)
                if (s.status == ShipmentStatus.DELIVERED.name && s.pickupDeadlineAt != null) {
                  Text(
                    "Odbiór w automacie: ${ZippFormatters.formatPickupCountdown(s.pickupDeadlineAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.orangeFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              Icon(
                Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = "Otwórz śledzenie",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // Pricing / Cennik (clean — NO "24h" / "24H" badges!)
    item(key = "pricing") {
      ZippEntrance(delayMs = 155) {
        Column(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Cennik i usługi", style = MaterialTheme.typography.titleLarge)
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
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
                      .clip(RoundedCornerShape(12.dp))
                      .zippPressClickable(pressedScale = 0.985f, onClick = onGoCreate)
                      .padding(horizontal = 6.dp, vertical = 11.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier = Modifier.size(40.dp).background(palette.orangeBg, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(methodIcon, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(20.dp))
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      method.labelPl,
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      method.etaPl,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Text(
                    "od ${ZippFormatters.formatPln(method.basePricePln)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.orangeFg,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
                if (idx < DeliveryMethod.entries.lastIndex) {
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
              }
            }
          }
        }
      }
    }

    // 72h Locker Info Card
    item(key = "locker_footer") {
      ZippEntrance(delayMs = 185) {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier.size(40.dp).background(palette.orangeBg, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Outlined.Schedule, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("72 godziny na odbiór z automatu", style = MaterialTheme.typography.titleMedium)
              Text(
                "Czas pozostały do odbioru sprawdzisz zawsze na żywo w zakładce Śledź.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun ActiveSpotlightCard(
  shipment: ShipmentEntity,
  isIncoming: Boolean,
  onCopyCode: (String) -> Unit,
  onOpen: () -> Unit,
) {
  val palette = LocalZippColors.current
  val reduced = LocalReducedMotion.current
  val status = remember(shipment.status) {
    runCatching { ShipmentStatus.valueOf(shipment.status) }.getOrDefault(ShipmentStatus.CREATED)
  }
  val progressTarget = (status.stepOrder.toFloat() / 9f).coerceIn(0.08f, 1f)
  val progress by animateFloatAsState(
    targetValue = progressTarget,
    animationSpec = tween(if (reduced) 0 else 450),
    label = "spotlightProgress",
  )

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .widthIn(max = 840.dp)
        .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium))
        .clip(RoundedCornerShape(20.dp))
        .zippPressClickable(onClick = onOpen),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.5.dp, ZippOrange.copy(alpha = 0.55f)),
  ) {
    Column {
      ZippShimmerBar(color = ZippOrange)
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          if (isIncoming) "ODBIERASZ PRZESYŁKĘ" else "AKTYWNA PRZESYŁKA",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = if (isIncoming) palette.infoFg else palette.orangeFg,
          letterSpacing = 0.6.sp,
          modifier = Modifier.weight(1f),
        )
        ShipmentStatusBadge(status = status, animatePulse = true)
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            "${shipment.senderCity} → ${shipment.recipientCity}",
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            "Nr ${ZippFormatters.groupTracking(shipment.trackingNumber)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Icon(
          Icons.AutoMirrored.Outlined.ArrowForward,
          contentDescription = "Otwórz szczegóły",
          tint = ZippOrange,
        )
      }
      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(7.dp),
        color = ZippOrange,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        strokeCap = StrokeCap.Round,
      )
      val deadline = shipment.pickupDeadlineAt
      if (shipment.status == ShipmentStatus.DELIVERED.name && deadline != null) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = palette.warningBg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = palette.warningFg, modifier = Modifier.size(16.dp))
            Text(
              "Odbiór w automacie: ${ZippFormatters.formatPickupCountdown(deadline)}",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = palette.warningFg,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
      if (shipment.digitalCode.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = palette.orangeBg,
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .zippPressClickable { onCopyCode(shipment.digitalCode) },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              "Kod na paczkę: ${ZippFormatters.groupDigitalCode(shipment.digitalCode)}",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = palette.orangeFg,
            )
            Icon(Icons.Outlined.ContentCopy, contentDescription = "Kopiuj kod", tint = palette.orangeFg, modifier = Modifier.size(16.dp))
          }
        }
      }
    }
    }
  }
}

@Composable
private fun QuickActionTile(
  icon: ImageVector,
  label: String,
  highlight: Boolean,
  onClick: () -> Unit,
  tag: String,
  badgeCount: Int = 0,
  modifier: Modifier = Modifier,
) {
  val palette = LocalZippColors.current
  Surface(
    modifier = modifier.clip(RoundedCornerShape(18.dp)).zippPressClickable(onClick = onClick).testTag(tag),
    shape = RoundedCornerShape(18.dp),
    color = if (highlight) ZippOrange else MaterialTheme.colorScheme.surface,
    border = if (highlight) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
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
        Box(
          modifier =
            Modifier
              .size(36.dp)
              .background(
                if (highlight) Color.White.copy(alpha = 0.22f) else palette.orangeBg,
                CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            icon,
            contentDescription = label,
            tint = if (highlight) Color.White else ZippOrange,
            modifier = Modifier.size(19.dp),
          )
        }
      }
      Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (highlight) Color.White else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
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
      placeholder = { Text("Numer przesyłki", color = Color(0xFF667085)) },
      leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
      singleLine = true,
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedContainerColor = Color.White,
          unfocusedContainerColor = Color.White,
          focusedTextColor = ZippInk,
          unfocusedTextColor = ZippInk,
          focusedBorderColor = ZippOrange,
          unfocusedBorderColor = Color.Transparent,
          focusedLeadingIconColor = ZippOrange,
          unfocusedLeadingIconColor = Color(0xFF667085),
          cursorColor = ZippOrange,
        ),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.weight(1f).testTag("home_track_input"),
    )
    Button(
      onClick = {
        val target = trackingQuery.trim()
        if (target.isNotBlank()) onTrackSubmit(target) else onGoTrack()
      },
      shape = RoundedCornerShape(14.dp),
      colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
      modifier = Modifier.height(54.dp).testTag("home_track_button"),
    ) {
      Text("Śledź")
    }
  }
}

@Composable
private fun MetricPill(
  count: Int,
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalZippColors.current
  val reduced = LocalReducedMotion.current
  val animatedCount by animateIntAsState(
    targetValue = count,
    animationSpec = tween(if (reduced) 0 else 280),
    label = "metricCount",
  )
  Surface(
    modifier = modifier.clip(RoundedCornerShape(18.dp)).zippPressClickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
      Box(
        modifier = Modifier.size(32.dp).background(palette.orangeBg, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(16.dp))
      }
      Text(
        "$animatedCount",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
