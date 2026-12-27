package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.firebase.CloudAddressEntry
import com.example.data.firebase.GoogleAuthHelper
import com.example.data.local.NotificationEntity
import com.example.data.local.ShipmentEntity
import com.example.data.local.UserEntity
import com.example.data.model.ShipmentStatus
import com.example.ui.components.BiometricPromptHelper
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.components.ZippAnimatedCounter
import com.example.ui.components.ZippEntrance
import com.example.ui.components.zippPressClickable
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.RobotoMono
import com.example.ui.theme.ZippOrange
import com.example.util.RemoteAppUpdate
import com.example.util.UpdateCheckState
import com.example.util.ZippFormatters
import com.example.util.ZippNotificationHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountScreen(
  currentUser: UserEntity?,
  shipments: List<ShipmentEntity>,
  notifications: List<NotificationEntity>,
  addressBook: List<CloudAddressEntry> = emptyList(),
  onSaveAddressBookEntry: (CloudAddressEntry) -> Unit = {},
  onDeleteAddressBookEntry: (String) -> Unit = {},
  biometricLockEnabled: Boolean = false,
  onSetBiometricLockEnabled: (Boolean) -> Unit = {},
  onBiometricMessage: (String) -> Unit = {},
  monoLogo: Boolean = false,
  onToggleMonoLogo: (Boolean) -> Unit = {},
  themeMode: Int = 0,
  onSetThemeMode: (Int) -> Unit = {},
  isCloudSynced: Boolean = false,
  cloudSyncError: String? = null,
  onRetryCloudSync: () -> Unit = {},
  activeGithubRepo: String = "",
  updateState: UpdateCheckState = UpdateCheckState.Idle,
  onSaveGithubRepo: (String) -> Unit = {},
  onCheckUpdates: () -> Unit = {},
  onDownloadUpdate: (RemoteAppUpdate) -> Unit = {},
  onOpenDownloadSite: () -> Unit = {},
  onSignOutComplete: () -> Unit,
  onMarkAllRead: () -> Unit,
  onMarkNotificationRead: (Long) -> Unit,
  onSendCheckNotification: () -> Unit,
  onOpenTracking: (String) -> Unit,
  listState: LazyListState = rememberLazyListState(),
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  val palette = LocalZippColors.current
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var notifsEnabled by remember { mutableStateOf(ZippNotificationHelper.areNotificationsEnabled(context)) }
  var deniedOnce by remember { mutableStateOf(false) }

  // Re-check system notification state whenever the user returns from Android Settings
  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        notifsEnabled = ZippNotificationHelper.areNotificationsEnabled(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      notifsEnabled = granted && ZippNotificationHelper.areNotificationsEnabled(context)
      if (!granted) deniedOnce = true
    }

  var showAddAddressDialog by remember { mutableStateOf(false) }

  if (showAddAddressDialog) {
    AddressBookEntryDialog(
      onDismiss = { showAddAddressDialog = false },
      onSave = { entry ->
        onSaveAddressBookEntry(entry)
        showAddAddressDialog = false
      },
    )
  }

  val unreadTotal = remember(notifications) { notifications.count { !it.isRead } }
  val recentNotifications = remember(notifications) { notifications.take(8) }
  val myShipments =
    remember(shipments, currentUser) {
      if (currentUser == null) emptyList()
      else shipments.filter {
        it.ownerUserId == currentUser.id ||
          it.senderEmail.equals(currentUser.email, true) ||
          it.recipientEmail.equals(currentUser.email, true)
      }
    }

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    if (currentUser != null) {
      item(key = "profile") {
        ZippEntrance(delayMs = 0) {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 1.dp,
          ) {
            Column {
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(bottomStart = 999.dp, bottomEnd = 999.dp))
                    .background(ZippOrange),
              )
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.orangeBg,
                    modifier = Modifier.size(56.dp),
                  ) {
                    Icon(
                      Icons.Outlined.Person,
                      contentDescription = null,
                      tint = ZippOrange,
                      modifier = Modifier.padding(13.dp),
                    )
                  }
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                      currentUser.fullName,
                      style = MaterialTheme.typography.titleLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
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
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Surface(shape = RoundedCornerShape(999.dp), color = palette.orangeBg) {
                        Text(
                          "Klient Zipp",
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.Bold,
                          color = palette.orangeFg,
                          maxLines = 1,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                      }
                      AnimatedContent(
                        targetState = isCloudSynced,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        label = "accountCloudSyncBadge",
                      ) { synced ->
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                          if (synced) {
                            Icon(
                              Icons.Outlined.CloudDone,
                              contentDescription = null,
                              tint = palette.successFg,
                              modifier = Modifier.size(16.dp),
                            )
                            Text(
                              "Zsynchronizowano",
                              style = MaterialTheme.typography.labelSmall,
                              color = palette.successFg,
                              maxLines = 1,
                            )
                          } else {
                            CircularProgressIndicator(
                              modifier = Modifier.size(13.dp),
                              strokeWidth = 1.8.dp,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                              "Synchronizacja…",
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                              maxLines = 1,
                            )
                          }
                        }
                      }
                    }
                  }
                }
                if (!isCloudSynced) {
                  Text(
                    cloudSyncError ?: "Brak połączenia z bazą.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (cloudSyncError != null) palette.dangerFg else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  OutlinedButton(
                    onClick = onRetryCloudSync,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_retry_cloud_sync_button"),
                  ) {
                    Text("Połącz ponownie", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                } else if (cloudSyncError != null) {
                  Text(
                    cloudSyncError,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.warningFg,
                  )
                  OutlinedButton(
                    onClick = onRetryCloudSync,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_retry_cloud_sync_button"),
                  ) {
                    Text("Odśwież synchronizację", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
                OutlinedButton(
                  onClick = { GoogleAuthHelper.signOut(credentialManager, scope, onSignOutComplete) },
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_logout_button"),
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



      item(key = "stats") {
        ZippEntrance(delayMs = 45) {
          Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            AccountStatPill("Twoje przesyłki", myShipments.size, Modifier.weight(1f))
            AccountStatPill("Nieprzeczytane", unreadTotal, Modifier.weight(1f))
          }
        }
      }

      item(key = "my_shipments") {
        ZippEntrance(delayMs = 80) {
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 0.5.dp,
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.QrCode2, contentDescription = null, tint = ZippOrange)
                Text(
                  "Twoje przesyłki i etykiety (${myShipments.size})",
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (myShipments.isEmpty()) {
                Text(
                  "Brak przesyłek.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                myShipments.forEach { s ->
                  val st = remember(s.status) {
                    runCatching { ShipmentStatus.valueOf(s.status) }.getOrDefault(ShipmentStatus.CREATED)
                  }
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .zippPressClickable { onOpenTracking(s.trackingNumber) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(
                        ZippFormatters.groupTracking(s.trackingNumber),
                        fontFamily = RobotoMono,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      val isIncoming =
                        currentUser.email.isNotBlank() &&
                          s.recipientEmail.equals(currentUser.email, ignoreCase = true) &&
                          !s.senderEmail.equals(currentUser.email, ignoreCase = true)
                      val directionLabel = if (isIncoming) "Odbierasz · " else ""
                      val codeSuffix =
                        if (s.digitalCode.isNotBlank()) " · Kod: ${ZippFormatters.groupDigitalCode(s.digitalCode)}"
                        else ""
                      Text(
                        "$directionLabel${s.senderCity} → ${s.recipientCity}$codeSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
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
                    ShipmentStatusBadge(st, animatePulse = false)
                  }
                }
              }
            }
          }
        }
      }

      item(key = "address_book") {
        ZippEntrance(delayMs = 100) {
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            shadowElevation = 0.5.dp,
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
                  Icon(Icons.Outlined.Contacts, contentDescription = null, tint = ZippOrange)
                  Text(
                    "Książka adresowa (${addressBook.size})",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                OutlinedButton(
                  onClick = { showAddAddressDialog = true },
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                  modifier = Modifier.height(48.dp).testTag("account_add_address_button"),
                ) {
                  Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Dodaj", maxLines = 1, softWrap = false)
                }
              }
              if (addressBook.isEmpty()) {
                Text(
                  "Brak zapisanych adresów. Dodaj stałego nadawcę lub odbiorcę, aby szybko wybierać go podczas nadawania paczek.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                addressBook.forEachIndexed { idx, entry ->
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Surface(
                          shape = RoundedCornerShape(999.dp),
                          color = if (entry.entryType == "SENDER") palette.orangeBg else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                          Text(
                            if (entry.entryType == "SENDER") "Nadawca" else "Odbiorca",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (entry.entryType == "SENDER") palette.orangeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                          )
                        }
                        if (entry.isDefault) {
                          Surface(shape = RoundedCornerShape(999.dp), color = palette.successBg) {
                            Text(
                              "Domyślny",
                              style = MaterialTheme.typography.labelSmall,
                              fontWeight = FontWeight.Bold,
                              color = palette.successFg,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                          }
                        }
                        if (entry.label.isNotBlank()) {
                          Text(
                            entry.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                      Text(
                        entry.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        "${entry.street}, ${entry.zip} ${entry.city}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    IconButton(
                      onClick = { onDeleteAddressBookEntry(entry.entryId.ifBlank { entry.id }) },
                      modifier = Modifier.testTag("account_delete_address_${entry.entryId.ifBlank { entry.id }}"),
                    ) {
                      Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Usuń adres",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  if (idx < addressBook.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                  }
                }
              }
            }
          }
        }
      }
    }

    item(key = "notifications") {
      ZippEntrance(delayMs = 120) {
        Surface(
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = 760.dp)
              .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
          shadowElevation = 0.5.dp,
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                Icon(
                  if (notifsEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                  contentDescription = null,
                  tint = if (notifsEnabled) ZippOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  "Powiadomienia ($unreadTotal)",
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (unreadTotal > 0) {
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

            // Live system notifications status strip + enable/check action
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = if (notifsEnabled) palette.successBg else palette.warningBg,
              border =
                BorderStroke(
                  1.dp,
                  (if (notifsEnabled) palette.successFg else palette.warningFg).copy(alpha = 0.35f),
                ),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  if (notifsEnabled) "Powiadomienia włączone" else "Powiadomienia wyłączone",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = if (notifsEnabled) palette.successFg else palette.warningFg,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                if (notifsEnabled) {
                  OutlinedButton(
                    onClick = onSendCheckNotification,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("notifications_test_button"),
                  ) {
                    Text("Sprawdź", maxLines = 1, softWrap = false)
                  }
                } else {
                  Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = {
                      if (!deniedOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                      } else {
                        ZippNotificationHelper.openNotificationSettings(context)
                      }
                    },
                    modifier = Modifier.testTag("notifications_enable_push_button"),
                  ) {
                    Text(
                      if (!deniedOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Włącz"
                      else "Ustawienia",
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                }
              }
            }

            if (recentNotifications.isEmpty()) {
              Text(
                "Brak powiadomień.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              recentNotifications.forEachIndexed { idx, n ->
                Column(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(16.dp))
                      .zippPressClickable {
                        if (!n.isRead) onMarkNotificationRead(n.id)
                        onOpenTracking(n.trackingNumber)
                      }
                      .background(if (!n.isRead) palette.orangeBg.copy(alpha = 0.65f) else Color.Transparent)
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
                      color = MaterialTheme.colorScheme.onSurface,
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
                  Text(
                    n.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (idx < recentNotifications.lastIndex) {
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
              }
            }
          }
        }
      }
    }

    item(key = "print_prefs") {
      ZippEntrance(delayMs = 150) {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
          shadowElevation = 0.5.dp,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Logo mono na etykietach PDF", style = MaterialTheme.typography.titleMedium)
              Text(
                "Druk termiczny 100×150 mm",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = monoLogo,
              onCheckedChange = onToggleMonoLogo,
              modifier = Modifier.testTag("account_mono_logo_switch"),
            )
          }
        }
      }
    }

    item(key = "theme_prefs") {
      ZippEntrance(delayMs = 55) {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
          shadowElevation = 0.5.dp,
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Outlined.Palette, contentDescription = null, tint = ZippOrange)
              Text("Wygląd aplikacji", style = MaterialTheme.typography.titleMedium)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("Systemowy", "Jasny", "Ciemny").forEachIndexed { idx, label ->
                FilterChip(
                  selected = themeMode == idx,
                  onClick = { onSetThemeMode(idx) },
                  label = { Text(label, maxLines = 1) },
                  modifier = Modifier.testTag("account_theme_$idx"),
                )
              }
            }
          }
        }
      }
    }

    item(key = "biometric_security") {
      ZippEntrance(delayMs = 162) {
        val deviceAuthReady = remember(context) { BiometricPromptHelper.isDeviceAuthAvailable(context) }
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
          shadowElevation = 0.5.dp,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = ZippOrange)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Blokada biometrią i PIN", style = MaterialTheme.typography.titleMedium)
              Text(
                if (deviceAuthReady) "Odcisk palca, twarz lub PIN przy starcie"
                else "Skonfiguruj blokadę ekranu w ustawieniach Androida",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = biometricLockEnabled,
              onCheckedChange = { wantEnable ->
                if (!deviceAuthReady) {
                  onBiometricMessage("Najpierw ustaw odcisk palca, twarz lub kod PIN w ustawieniach telefonu.")
                  return@Switch
                }
                BiometricPromptHelper.authenticate(
                  context = context,
                  title = if (wantEnable) "Włącz blokadę Zipp" else "Wyłącz blokadę Zipp",
                  subtitle = "Potwierdź tożsamość odciskiem palca, twarzą lub PIN-em",
                  onSuccess = { onSetBiometricLockEnabled(wantEnable) },
                  onError = { msg -> onBiometricMessage(msg) },
                )
              },
              modifier = Modifier.testTag("account_biometric_switch"),
            )
          }
        }
      }
    }

    item(key = "app_updates") {
      ZippEntrance(delayMs = 175) {
        var repoDraft by remember(activeGithubRepo) { mutableStateOf(activeGithubRepo) }
        var showRepoEdit by remember(activeGithubRepo) { mutableStateOf(activeGithubRepo.isBlank()) }

        Surface(
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = 760.dp)
              .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
          shadowElevation = 0.5.dp,
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = ZippOrange)
                Column {
                  Text(
                    "Aktualizacje aplikacji",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    "Wersja: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              TextButton(
                onClick = { showRepoEdit = !showRepoEdit },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
              ) {
                Text(if (showRepoEdit) "Ukryj" else "Źródło", maxLines = 1, softWrap = false)
              }
            }

            when (updateState) {
              is UpdateCheckState.UpdateAvailable -> {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = palette.orangeBg,
                  border = BorderStroke(1.dp, ZippOrange.copy(alpha = 0.45f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                      "Dostępna nowa wersja: ${updateState.update.versionName}",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = palette.orangeFg,
                    )
                    Text(
                      updateState.update.notes,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Button(
                      onClick = { onDownloadUpdate(updateState.update) },
                      colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_download_update_button"),
                    ) {
                      Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      Text("Pobierz i zainstaluj aktualizację", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  }
                }
              }
              is UpdateCheckState.UpToDate -> {
                Text(
                  "Aplikacja jest aktualna.",
                  style = MaterialTheme.typography.bodySmall,
                  color = palette.successFg,
                  fontWeight = FontWeight.Medium,
                )
              }
              is UpdateCheckState.Error -> {
                Text(
                  updateState.messagePl,
                  style = MaterialTheme.typography.bodySmall,
                  color = palette.dangerFg,
                )
              }
              is UpdateCheckState.NotConfigured -> {
                Text(
                  "Podaj repozytorium GitHub (np. login/zipp).",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              else -> Unit
            }

            if (showRepoEdit) {
              OutlinedTextField(
                value = repoDraft,
                onValueChange = { repoDraft = it },
                label = { Text("Repozytorium GitHub (login/nazwa)") },
                placeholder = { Text("np. janek/zipp-app") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("account_github_repo_input"),
              )
              OutlinedButton(
                onClick = { onSaveGithubRepo(repoDraft) },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_save_repo_button"),
              ) {
                Text("Zapisz źródło i sprawdź", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }

            OutlinedButton(
              enabled = updateState !is UpdateCheckState.Checking,
              onClick = onCheckUpdates,
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_check_updates_button"),
            ) {
              if (updateState is UpdateCheckState.Checking) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Sprawdzanie...")
              } else {
                Text("Sprawdź aktualizacje", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
            if (activeGithubRepo.isNotBlank()) {
              OutlinedButton(
                onClick = onOpenDownloadSite,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_open_download_site_button"),
              ) {
                Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Strona pobierania (.apk)", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }
    }

    item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun AccountStatPill(label: String, count: Int, modifier: Modifier = Modifier) {
  val palette = LocalZippColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    shadowElevation = 0.5.dp,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      ZippAnimatedCounter(
        count = count,
        color = palette.orangeFg,
        fontSize = MaterialTheme.typography.headlineMedium.fontSize,
        fontWeight = MaterialTheme.typography.headlineMedium.fontWeight ?: FontWeight.Bold,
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

@Composable
private fun AddressBookEntryDialog(
  onDismiss: () -> Unit,
  onSave: (CloudAddressEntry) -> Unit,
) {
  var entryType by remember { mutableStateOf("RECIPIENT") }
  var label by remember { mutableStateOf("") }
  var name by remember { mutableStateOf("") }
  var street by remember { mutableStateOf("") }
  var zip by remember { mutableStateOf("") }
  var city by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var isDefault by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(28.dp),
    title = { Text("Nowy adres w książce") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = entryType == "RECIPIENT",
            onClick = { entryType = "RECIPIENT" },
            label = { Text("Odbiorca") },
          )
          FilterChip(
            selected = entryType == "SENDER",
            onClick = { entryType = "SENDER" },
            label = { Text("Nadawca") },
          )
        }
        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text("Nazwa skrótu (opcjonalnie)") },
          placeholder = { Text("np. Dom, Biuro, Drukarnia") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("address_dialog_label"),
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it; errorText = null },
          label = { Text("Imię i nazwisko / Firma *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("address_dialog_name"),
        )
        OutlinedTextField(
          value = street,
          onValueChange = { street = it; errorText = null },
          label = { Text("Ulica i numer *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("address_dialog_street"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = zip,
            onValueChange = { zip = ZippFormatters.formatPostalInput(it); errorText = null },
            label = { Text("Kod *") },
            placeholder = { Text("00-000") },
            singleLine = true,
            modifier = Modifier.weight(0.44f).testTag("address_dialog_zip"),
          )
          OutlinedTextField(
            value = city,
            onValueChange = { city = it; errorText = null },
            label = { Text("Miasto *") },
            singleLine = true,
            modifier = Modifier.weight(0.56f).testTag("address_dialog_city"),
          )
        }
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Telefon") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("address_dialog_phone"),
        )
        OutlinedTextField(
          value = email,
          onValueChange = { email = it },
          label = { Text("E-mail") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("address_dialog_email"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Ustaw jako domyślny", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = isDefault, onCheckedChange = { isDefault = it })
        }
        if (errorText != null) {
          Text(
            errorText.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isBlank() || street.isBlank() || zip.length < 6 || city.isBlank()) {
            errorText = "Uzupełnij imię i nazwisko, ulicę, kod pocztowy i miasto."
            return@Button
          }
          onSave(
            CloudAddressEntry(
              entryType = entryType,
              label = label.trim(),
              name = name.trim(),
              street = street.trim(),
              zip = zip.trim(),
              city = city.trim(),
              phone = phone.trim(),
              email = email.trim(),
              isDefault = isDefault,
            )
          )
        },
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
        modifier = Modifier.testTag("address_dialog_save"),
      ) {
        Text("Zapisz")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Anuluj") }
    },
  )
}
