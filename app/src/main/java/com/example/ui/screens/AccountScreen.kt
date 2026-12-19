package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.data.firebase.GoogleAuthHelper
import com.example.data.local.NotificationEntity
import com.example.data.local.ShipmentEntity
import com.example.data.local.UserEntity
import com.example.data.model.ShipmentStatus
import com.example.data.model.UserRole
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.components.ZippEntrance
import com.example.ui.components.zippPressClickable
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.ZippOrange
import com.example.ui.theme.ZippOrangeSoft
import com.example.util.ZippFormatters

@Composable
fun AccountScreen(
  currentUser: UserEntity?,
  shipments: List<ShipmentEntity>,
  notifications: List<NotificationEntity>,
  isLocalStaff: Boolean = false,
  onSignOutComplete: () -> Unit,
  onMarkAllRead: () -> Unit,
  onOpenTracking: (String) -> Unit,
  onGoPortal: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var hasNotifPermission by remember {
    mutableStateOf(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else true
    )
  }
  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      hasNotifPermission = it
    }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    if (currentUser != null) {
      val role = runCatching { UserRole.valueOf(currentUser.role) }.getOrDefault(UserRole.CUSTOMER)
      item {
        ZippEntrance(delayMs = 0) {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = ZippOrangeSoft,
                  modifier = Modifier.size(54.dp),
                ) {
                  Icon(Icons.Outlined.Person, contentDescription = null, tint = ZippOrange, modifier = Modifier.padding(13.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(currentUser.fullName, style = MaterialTheme.typography.titleLarge)
                  val accountSubtitle =
                    if (currentUser.username.isNotBlank()) "@${currentUser.username} · ${currentUser.email}"
                    else currentUser.email
                  Text(
                    accountSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Spacer(Modifier.height(4.dp))
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(6.dp), color = ZippOrangeSoft) {
                      Text(
                        role.labelPl,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ZippOrange,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                    Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                    Text(
                      if (isLocalStaff) "Konto służbowe" else "Konto Google",
                      style = MaterialTheme.typography.labelSmall,
                      color = StatusSuccess,
                    )
                  }
                }
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (role.isEmployee) {
                  Button(
                    onClick = onGoPortal,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("account_open_portal_button"),
                  ) {
                    Text("Panel ${role.shortPl}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
                OutlinedButton(
                  onClick = {
                    if (isLocalStaff) {
                      onSignOutComplete()
                    } else {
                      GoogleAuthHelper.signOut(credentialManager, scope, onSignOutComplete)
                    }
                  },
                  modifier = Modifier.weight(1f).height(48.dp).testTag("account_logout_button"),
                ) {
                  Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Wyloguj się", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }

      val myShipments = shipments.filter {
        it.ownerUserId == currentUser.id ||
          it.senderEmail.equals(currentUser.email, true) ||
          it.recipientEmail.equals(currentUser.email, true)
      }
      val unreadTotal = notifications.count { !it.isRead }
      item {
        ZippEntrance(delayMs = 45) {
          Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            AccountStatPill(
              label = "Twoje przesyłki",
              value = "${myShipments.size}",
              modifier = Modifier.weight(1f),
            )
            AccountStatPill(
              label = "Nieprzeczytane",
              value = "$unreadTotal",
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      item {
        ZippEntrance(delayMs = 80) {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.QrCode2, contentDescription = null, tint = ZippOrange)
                Text("Twoje przesyłki i etykiety (${myShipments.size})", style = MaterialTheme.typography.titleMedium)
              }
              if (myShipments.isEmpty()) {
                Text(
                  "Nie masz jeszcze przypisanych przesyłek. Nadaj paczkę w zakładce Nadaj.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                myShipments.forEach { s ->
                  val st = runCatching { ShipmentStatus.valueOf(s.status) }.getOrDefault(ShipmentStatus.CREATED)
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .zippPressClickable { onOpenTracking(s.trackingNumber) }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(ZippFormatters.groupTracking(s.trackingNumber), style = MaterialTheme.typography.titleMedium)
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
                    ShipmentStatusBadge(st)
                  }
                }
              }
            }
          }
        }
      }
    }

    item {
      ZippEntrance(delayMs = 150) {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = ZippOrange)
                Text(
                  "Powiadomienia (${notifications.count { !it.isRead }})",
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (notifications.any { !it.isRead }) {
                Spacer(Modifier.width(8.dp))
                TextButton(
                  onClick = onMarkAllRead,
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("notifications_mark_all_read"),
                ) {
                  Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Przeczytane", maxLines = 1, softWrap = false)
                }
              }
            }

            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              OutlinedButton(
                onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("notifications_enable_push_button"),
              ) {
                Text("Włącz powiadomienia systemowe Android", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }

            if (notifications.isEmpty()) {
              Text("Brak powiadomień.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
              notifications.take(8).forEachIndexed { idx, n ->
                Column(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(10.dp))
                      .zippPressClickable { onOpenTracking(n.trackingNumber) }
                      .background(if (!n.isRead) ZippOrangeSoft.copy(alpha = 0.55f) else Color.Transparent)
                      .padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      n.title,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = if (!n.isRead) FontWeight.Bold else FontWeight.Medium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      ZippFormatters.formatDateTime(n.createdAt),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                    )
                  }
                  Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (idx < notifications.take(8).lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              }
            }
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun AccountStatPill(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(value, style = MaterialTheme.typography.headlineMedium, color = ZippOrange)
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
