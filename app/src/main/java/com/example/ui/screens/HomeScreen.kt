package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Badge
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
import androidx.compose.runtime.LaunchedEffect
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
import com.example.ui.components.ZippWordmark
import com.example.ui.components.zippPressClickable
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ZippInk
import com.example.ui.theme.ZippOrange
import com.example.ui.theme.ZippOrangeSoft
import com.example.util.ZippFormatters

@Composable
fun HomeScreen(
  shipments: List<ShipmentEntity>,
  hubsCount: Int,
  unreadNotifications: Int,
  showPortal: Boolean = false,
  onTrackSubmit: (String) -> Unit,
  onGoTrack: () -> Unit,
  onGoCreate: () -> Unit,
  onGoPortal: () -> Unit,
  onGoAccount: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  var entered by remember { mutableStateOf(reduced) }
  var trackingQuery by remember { mutableStateOf("") }

  LaunchedEffect(Unit) { entered = true }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // Top Brand Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ZippWordmark(markSize = 34.dp, textSize = 26.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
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
          if (showPortal) {
            OutlinedButton(
              onClick = onGoPortal,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier.testTag("home_employee_portal_button"),
            ) {
              Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Portal", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }

    // Hero Card with Logistics Illustration & Quick Track Search
    item {
      AnimatedVisibility(
        visible = entered,
        enter =
          if (reduced) fadeIn(tween(0))
          else fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 12 },
      ) {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(24.dp),
          color = ZippInk,
        ) {
          Column {
            Box(
              modifier = Modifier.fillMaxWidth().height(180.dp),
            ) {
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
                        listOf(Color.Transparent, ZippInk.copy(alpha = 0.85f))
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
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
                color = Color.White.copy(alpha = 0.82f),
              )

              // Quick Tracking Input
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = trackingQuery,
                  onValueChange = { trackingQuery = it },
                  placeholder = { Text("Numer przesyłki") },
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
                      unfocusedLeadingIconColor = Color.Gray,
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
                  colors = ButtonDefaults.buttonColors(containerColor = ZippOrange),
                  modifier = Modifier.height(54.dp).testTag("home_track_button"),
                ) {
                  Text("Śledź")
                }
              }

              // Primary CTAs
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Button(
                  onClick = onGoCreate,
                  colors = ButtonDefaults.buttonColors(containerColor = ZippOrange),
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

    // Real Database Metrics Strip (strictly computed from user shipments)
    item {
      val activeCount = shipments.count {
        it.status != ShipmentStatus.DELIVERED.name && it.status != ShipmentStatus.RETURNED_TO_SENDER.name
      }
      val inTransitCount = shipments.count {
        it.status == ShipmentStatus.RECEIVED_AT_SORTING.name ||
          it.status == ShipmentStatus.SORTING.name ||
          it.status == ShipmentStatus.DISPATCHED_TO_HUB.name ||
          it.status == ShipmentStatus.RECEIVED_AT_HUB.name ||
          it.status == ShipmentStatus.ASSIGNED_TO_COURIER.name ||
          it.status == ShipmentStatus.OUT_FOR_DELIVERY.name
      }
      val deliveredCount = shipments.count { it.status == ShipmentStatus.DELIVERED.name }
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        MetricPill("$activeCount", "Aktywne", Icons.Outlined.Inventory2, Modifier.weight(1f))
        MetricPill("$inTransitCount", "W drodze", Icons.Outlined.LocalShipping, Modifier.weight(1f))
        MetricPill("$deliveredCount", "Doręczone", Icons.Outlined.CheckCircle, Modifier.weight(1f))
      }
    }

    // Recent Shipments
    item {
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
        if (shipments.isEmpty()) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(30.dp))
              Text("Brak przesyłek", style = MaterialTheme.typography.titleMedium)
              Text(
                "Nie masz jeszcze żadnych nadanych paczek. Kliknij „Nadaj paczkę”, aby utworzyć pierwszą przesyłkę.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          shipments.take(3).forEach { s ->
            val st = runCatching { ShipmentStatus.valueOf(s.status) }.getOrDefault(ShipmentStatus.CREATED)
            Surface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .zippPressClickable { onTrackSubmit(s.trackingNumber) }
                  .testTag("home_shipment_card_${s.trackingNumber}"),
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier.size(44.dp).background(ZippOrangeSoft, RoundedCornerShape(12.dp)),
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
                  ShipmentStatusBadge(status = st)
                  if (s.status == ShipmentStatus.DELIVERED.name && s.pickupDeadlineAt != null) {
                    Text(
                      "Odbiór w automacie: ${ZippFormatters.formatPickupCountdown(s.pickupDeadlineAt)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = ZippOrange,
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
    }

    // Pricing / Cennik
    item {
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
          Column(modifier = Modifier.padding(16.dp)) {
            DeliveryMethod.entries.forEachIndexed { idx, method ->
              val methodIcon = when {
                method.isExpress -> Icons.Outlined.Bolt
                method.name.startsWith("LOCKER_") -> Icons.Outlined.Warehouse
                else -> Icons.Outlined.LocalShipping
              }
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier.size(38.dp).background(ZippOrangeSoft, RoundedCornerShape(10.dp)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(methodIcon, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(method.labelPl, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (method.isExpress) {
                      Surface(color = ZippInk, shape = RoundedCornerShape(4.dp)) {
                        Text(
                          "24H",
                          style = MaterialTheme.typography.labelSmall,
                          color = Color.White,
                          modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                      }
                    }
                  }
                  Text(
                    method.etaPl,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  "od ${ZippFormatters.formatPln(method.basePricePln)}",
                  style = MaterialTheme.typography.titleMedium,
                  color = ZippOrange,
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

    // Clean Footer (no employee/courier platform CTA on customer Home)
    item {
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

    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun MetricPill(value: String, label: String, icon: ImageVector, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Box(
        modifier = Modifier.size(30.dp).background(ZippOrangeSoft, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(16.dp))
      }
      Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun RoleTag(label: String, icon: ImageVector) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = ZippOrangeSoft,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(icon, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(14.dp))
      Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = ZippOrange)
    }
  }
}

@Composable
private fun ContactRow(icon: ImageVector, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Icon(icon, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(16.dp))
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
