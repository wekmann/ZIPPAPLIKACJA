package com.example.ui.screens

import androidx.compose.animation.core.animateIntAsState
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Notifications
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ShipmentEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.ShipmentStatus
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.components.ZippEntrance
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
  onTrackSubmit: (String) -> Unit,
  onGoTrack: () -> Unit,
  onGoCreate: () -> Unit,
  onGoAccount: () -> Unit,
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
  val recent = remember(shipments) { shipments.take(3) }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(18.dp),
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
                  Text("$unreadNotifications")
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

    // Hero Card with Logistics Illustration & Isolated Quick Track Search
    item(key = "hero") {
      ZippEntrance(delayMs = 0) {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(24.dp),
          color = ZippInk,
          shadowElevation = 6.dp,
        ) {
          Column {
            Box(modifier = Modifier.fillMaxWidth().height(176.dp)) {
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
                        listOf(Color.Black.copy(alpha = 0.08f), ZippInk.copy(alpha = 0.90f))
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
            }

            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                "Przesyłki z prędkością miasta",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
              )
              Text(
                "Nadawaj z etykietą PDF 100×150 mm lub etykietą cyfrową — piszesz tylko 9 cyfr na paczce, a Zipp nakleja etykietę fizyczną.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.84f),
              )

              QuickTrackBar(onTrackSubmit = onTrackSubmit, onGoTrack = onGoTrack)

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Button(
                  onClick = onGoCreate,
                  colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).height(50.dp).testTag("home_send_cta"),
                ) {
                  Icon(Icons.Outlined.AddBox, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Nadaj paczkę", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                  onClick = onGoTrack,
                  border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).height(50.dp).testTag("home_track_cta"),
                ) {
                  Text("Śledź paczkę", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }
    }

    // Animated Real Database Metrics Strip
    item(key = "metrics") {
      ZippEntrance(delayMs = 55) {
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

    // Recent Shipments Section Header
    item(key = "recent_header") {
      ZippEntrance(delayMs = 95) {
        Row(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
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
      }
    }

    if (recent.isEmpty()) {
      item(key = "recent_empty") {
        ZippEntrance(delayMs = 115) {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp).zippPressClickable(onClick = onGoCreate),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(
              modifier = Modifier.padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier = Modifier.size(48.dp).background(palette.orangeBg, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(24.dp))
              }
              Text("Brak przesyłek", style = MaterialTheme.typography.titleMedium)
              Text(
                "Nie masz jeszcze żadnych nadanych paczek. Dotknij tutaj lub kliknij „Nadaj paczkę”, aby utworzyć pierwszą przesyłkę.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        ZippEntrance(delayMs = 110 + idx * 40) {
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
                )
                val codeSuffix =
                  if (s.digitalCode.isNotBlank()) " · Kod: ${ZippFormatters.groupDigitalCode(s.digitalCode)}"
                  else ""
                Text(
                  "${s.senderCity} → ${s.recipientCity}$codeSuffix",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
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
      ZippEntrance(delayMs = 150) {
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
                    )
                  }
                  Text(
                    "od ${ZippFormatters.formatPln(method.basePricePln)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.orangeFg,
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

    // 72h Locker Info Footer
    item(key = "locker_footer") {
      ZippEntrance(delayMs = 190) {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Odbiór z automatu paczkowego Zipp", style = MaterialTheme.typography.titleMedium)
            Text(
              "Na odbiór przesyłki z automatu masz dokładnie 72 godziny od momentu jej dostarczenia. Aktualny czas pozostały do odbioru sprawdzisz w zakładce Śledzenie.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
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
    animationSpec = tween(if (reduced) 0 else 420),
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
