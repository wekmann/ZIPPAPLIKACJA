package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AuditLogEntity
import com.example.data.local.HubEntity
import com.example.data.local.OfflineQueueEntity
import com.example.data.local.ShipmentEntity
import com.example.data.local.UserEntity
import com.example.data.model.ShipmentStatus
import com.example.data.model.UserRole
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ZippOrange

@Composable
fun PortalScreen(
  currentUser: UserEntity?,
  shipments: List<ShipmentEntity>,
  hubs: List<HubEntity>,
  users: List<UserEntity>,
  couriers: List<UserEntity>,
  auditLogs: List<AuditLogEntity>,
  offlineMode: Boolean,
  offlineQueue: List<OfflineQueueEntity>,
  onCreateEmployee: (String, String, String, String, String, UserRole, Long?) -> Unit,
  onUpdateUserPermissions: (Long, UserRole, Boolean, Long?) -> Unit,
  onCreateHub: (String, String, String, String, String) -> Unit,
  onUpdateStatus: (String, ShipmentStatus, String, String, Long?, Boolean) -> Unit,
  onAssignCourier: (String, UserEntity) -> Unit,
  onToggleOfflineMode: (Boolean) -> Unit,
  onSyncOfflineQueue: () -> Unit,
  onAttachPhysicalLabel: (ShipmentEntity) -> Unit,
  onDeleteShipment: (String) -> Unit,
  onOpenTracking: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  val role = currentUser?.let { runCatching { UserRole.valueOf(it.role) }.getOrDefault(UserRole.CUSTOMER) } ?: UserRole.CUSTOMER
  if (!role.isEmployee) {
    Column(
      modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(Icons.Outlined.Lock, contentDescription = null, tint = ZippOrange)
          Text("Dostęp tylko dla pracowników Zipp", style = MaterialTheme.typography.titleLarge)
          Text(
            "Twoje konto Google ma rolę Klient. Poproś administratora o nadanie roli Pracownik sortowni, Kurier lub Administrator.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    return
  }

  var adminView by remember { mutableIntStateOf(0) } // 0=Sortownia, 1=Kurier, 2=Admin

  Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    if (role == UserRole.ADMIN) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(selected = adminView == 0, onClick = { adminView = 0 }, label = { Text("Sortownia") }, modifier = Modifier.weight(1f).testTag("portal_switch_sorting"))
        FilterChip(selected = adminView == 1, onClick = { adminView = 1 }, label = { Text("Kurier") }, modifier = Modifier.weight(1f).testTag("portal_switch_courier"))
        FilterChip(selected = adminView == 2, onClick = { adminView = 2 }, label = { Text("Admin") }, modifier = Modifier.weight(1f).testTag("portal_switch_admin"))
      }
    }

    val panelIndex = when (role) {
      UserRole.SORTING_WORKER -> 0
      UserRole.COURIER -> 1
      else -> adminView
    }

    AnimatedContent(
      targetState = panelIndex,
      transitionSpec = {
        if (reduced) {
          fadeIn(tween(0)) togetherWith fadeOut(tween(0))
        } else {
          val dir = if (targetState > initialState) 1 else -1
          (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { dir * it / 14 }) togetherWith
            (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -dir * it / 14 })
        }
      },
      modifier = Modifier.weight(1f),
      label = "portalPanelTransition",
    ) { idx ->
      when (idx) {
        0 ->
          SortingPanel(
            shipments = shipments,
            hubs = hubs,
            couriers = couriers,
            onUpdateStatus = { trk, st, loc, note, hubId ->
              onUpdateStatus(trk, st, loc, note, hubId, false)
            },
            onAssignCourier = onAssignCourier,
            onAttachPhysicalLabel = onAttachPhysicalLabel,
            onOpenTracking = onOpenTracking,
          )

        1 ->
          CourierPanel(
            shipments = shipments,
            offlineMode = offlineMode,
            offlineQueue = offlineQueue,
            onToggleOfflineMode = onToggleOfflineMode,
            onSyncOfflineQueue = onSyncOfflineQueue,
            onUpdateStatus = { trk, st, loc, note, offline ->
              onUpdateStatus(trk, st, loc, note, null, offline)
            },
            onAttachPhysicalLabel = onAttachPhysicalLabel,
            onOpenTracking = onOpenTracking,
          )

        else ->
          AdminPanel(
            users = users,
            shipments = shipments,
            hubs = hubs,
            auditLogs = auditLogs,
            onCreateEmployee = onCreateEmployee,
            onUpdateUserPermissions = onUpdateUserPermissions,
            onCreateHub = onCreateHub,
            onDeleteShipment = onDeleteShipment,
            onOpenTracking = onOpenTracking,
          )
      }
    }
  }
}
