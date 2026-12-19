package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AuditLogEntity
import com.example.data.local.HubEntity
import com.example.data.local.ShipmentEntity
import com.example.data.local.UserEntity
import com.example.data.model.ShipmentStatus
import com.example.ui.StaffPortalViewModel
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.components.zippPressClickable
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters

private enum class PortalTab(val label: String) {
  DATABASE("Baza paczek"),
  SORTING("Sortownia"),
  COURIER("Kurier"),
  TEAM("Zespół i role"),
  SYSTEM("Oddziały i logi"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffPortalScreen(
  onClose: () -> Unit,
  portalVm: StaffPortalViewModel = viewModel(),
) {
  val context = LocalContext.current
  val palette = LocalZippColors.current

  BackHandler { onClose() }

  val portalAdminClaimed by portalVm.portalAdminClaimed.collectAsStateWithLifecycle()
  val staffUser by portalVm.staffUser.collectAsStateWithLifecycle()
  val pendingPasswordSetupUser by portalVm.pendingPasswordSetupUser.collectAsStateWithLifecycle()
  val busy by portalVm.busy.collectAsStateWithLifecycle()
  val authError by portalVm.authError.collectAsStateWithLifecycle()
  val message by portalVm.message.collectAsStateWithLifecycle()

  val allShipments by portalVm.allShipments.collectAsStateWithLifecycle()
  val allUsers by portalVm.allUsers.collectAsStateWithLifecycle()
  val cloudUsers by portalVm.cloudUsers.collectAsStateWithLifecycle()
  val activeCouriers by portalVm.activeCouriers.collectAsStateWithLifecycle()
  val hubs by portalVm.hubs.collectAsStateWithLifecycle()
  val auditLogs by portalVm.auditLogs.collectAsStateWithLifecycle()
  val offlineQueue by portalVm.offlineQueue.collectAsStateWithLifecycle()
  val courierOfflineMode by portalVm.courierOfflineMode.collectAsStateWithLifecycle()
  val monoLogo by portalVm.monoLogo.collectAsStateWithLifecycle()

  val selectedShipment by portalVm.selectedShipment.collectAsStateWithLifecycle()
  val selectedHistory by portalVm.selectedHistory.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(message) {
    message?.let {
      snackbarHostState.showSnackbar(it)
      portalVm.clearMessage()
    }
  }

  val activeStaff = staffUser
  if (activeStaff == null) {
    StaffAuthGateScreen(
      portalAdminClaimed = portalAdminClaimed,
      pendingPasswordSetupUser = pendingPasswordSetupUser,
      busy = busy,
      authError = authError,
      onBootstrapAdmin = portalVm::bootstrapAdminPassword,
      onStaffLogin = portalVm::staffSignIn,
      onCompleteFirstPassword = portalVm::completeFirstStaffPassword,
      onCancelPendingSetup = portalVm::cancelPendingPasswordSetup,
      onClearError = portalVm::clearAuthError,
      onBack = onClose,
    )
    return
  }

  val availableTabs = remember(activeStaff) {
    buildList {
      add(PortalTab.DATABASE)
      if (activeStaff.hasSortingAccess) add(PortalTab.SORTING)
      if (activeStaff.hasCourierAccess) add(PortalTab.COURIER)
      if (activeStaff.hasAdminAccess) {
        add(PortalTab.TEAM)
        add(PortalTab.SYSTEM)
      }
    }
  }
  var selectedTab by remember(activeStaff.id) { mutableStateOf(PortalTab.DATABASE) }
  if (selectedTab !in availableTabs) selectedTab = PortalTab.DATABASE

  var showCreateStaffDialog by remember { mutableStateOf(false) }
  var showCreateHubDialog by remember { mutableStateOf(false) }

  var searchQuery by remember { mutableStateOf("") }
  var statusFilter by remember { mutableStateOf<ShipmentStatus?>(null) }
  var sortScanInput by remember { mutableStateOf("") }

  selectedShipment?.let { ship ->
    StaffShipmentInspectorDialog(
      shipment = ship,
      history = selectedHistory,
      actor = activeStaff,
      activeCouriers = activeCouriers,
      monoLogo = monoLogo,
      offlineMode = selectedTab == PortalTab.COURIER && courierOfflineMode,
      onDismiss = portalVm::closeShipmentDetail,
      onChangeStatus = { newSt, loc, note ->
        portalVm.updateShipmentStatus(
          trackingNumber = ship.trackingNumber,
          newStatus = newSt,
          locationText = loc,
          note = note,
          offlineMode = selectedTab == PortalTab.COURIER && courierOfflineMode,
        )
      },
      onAssignCourier = { courier -> portalVm.assignCourier(ship.trackingNumber, courier) },
      onConfirmPhysicalLabel = { portalVm.markPhysicalLabelAttached(ship.trackingNumber) },
      onOpenPdf = { portalVm.openLabelPdf(context, ship) },
      onSharePdf = { portalVm.shareLabelPdf(context, ship) },
      onDeleteShipment = { portalVm.deleteShipment(ship.trackingNumber) },
    )
  }

  if (showCreateStaffDialog && activeStaff.hasAdminAccess) {
    CreateStaffAccountDialog(
      hubs = hubs,
      busy = busy,
      onDismiss = { showCreateStaffDialog = false },
      onCreate = { fullName, username, email, phone, initialPassword, canSort, canDeliver, makeAdmin, hubId ->
        portalVm.createStaffMember(
          fullName = fullName,
          username = username,
          email = email,
          phone = phone,
          initialPassword = initialPassword,
          canSort = canSort,
          canDeliver = canDeliver,
          makeAdmin = makeAdmin,
          hubId = hubId,
        ) {
          showCreateStaffDialog = false
        }
      },
    )
  }

  if (showCreateHubDialog && activeStaff.hasAdminAccess) {
    CreateHubDialog(
      onDismiss = { showCreateHubDialog = false },
      onCreate = { code, name, city, address, region ->
        portalVm.createHub(code, name, city, address, region) {
          showCreateHubDialog = false
        }
      },
    )
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("staff_portal_back_button")) {
              Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Wróć")
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                activeStaff.fullName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val roleLabel = buildList {
                if (activeStaff.hasAdminAccess) add("Admin")
                if (activeStaff.canSort) add("Sortownia")
                if (activeStaff.canDeliver) add("Kurier")
              }.joinToString(" · ").ifBlank { activeStaff.role }
              Text(
                roleLabel,
                style = MaterialTheme.typography.labelSmall,
                color = ZippOrange,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
              )
            }
            IconButton(onClick = portalVm::refreshCloudSync, modifier = Modifier.testTag("staff_portal_refresh_button")) {
              Icon(Icons.Outlined.Refresh, contentDescription = "Odśwież")
            }
            IconButton(onClick = portalVm::logoutStaff, modifier = Modifier.testTag("staff_portal_logout_button")) {
              Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Wyloguj z panelu")
            }
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          ) {
            availableTabs.forEach { tab ->
              FilterChip(
                selected = selectedTab == tab,
                onClick = { selectedTab = tab },
                label = { Text(tab.label, maxLines = 1) },
                modifier = Modifier.testTag("staff_tab_${tab.name}"),
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    val filteredShipments = remember(allShipments, searchQuery, statusFilter) {
      val q = searchQuery.trim().lowercase()
      allShipments.filter { s ->
        val matchesStatus = statusFilter == null || s.status == statusFilter?.name
        val matchesQ =
          q.isEmpty() ||
            s.trackingNumber.lowercase().contains(q) ||
            s.digitalCode.contains(q) ||
            s.senderName.lowercase().contains(q) ||
            s.recipientName.lowercase().contains(q) ||
            s.senderCity.lowercase().contains(q) ||
            s.recipientCity.lowercase().contains(q) ||
            s.recipientPhone.lowercase().contains(q)
        matchesStatus && matchesQ
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background),
      contentPadding = PaddingValues(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      when (selectedTab) {
        PortalTab.DATABASE -> {
          item(key = "db_search") {
            Column(
              modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text("Szukaj po nr paczki, kodzie 9-cyfr., nadawcy, odbiorcy, mieście...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("staff_db_search"),
              )
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                  selected = statusFilter == null,
                  onClick = { statusFilter = null },
                  label = { Text("Wszystkie (${allShipments.size})") },
                )
                listOf(
                  ShipmentStatus.CREATED,
                  ShipmentStatus.RECEIVED_AT_SORTING,
                  ShipmentStatus.OUT_FOR_DELIVERY,
                  ShipmentStatus.DELIVERED,
                  ShipmentStatus.FAILED_DELIVERY,
                ).forEach { st ->
                  FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = if (statusFilter == st) null else st },
                    label = { Text(st.labelPl, maxLines = 1) },
                  )
                }
              }
            }
          }

          if (filteredShipments.isEmpty()) {
            item(key = "db_empty") {
              EmptyCard("Brak przesyłek pasujących do filtra.")
            }
          } else {
            items(filteredShipments, key = { it.trackingNumber }) { shipment ->
              Box(modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp)) {
                PortalShipmentCard(
                  shipment = shipment,
                  onClick = { portalVm.openShipmentDetail(shipment.trackingNumber) },
                )
              }
            }
          }
        }

        PortalTab.SORTING -> {
          item(key = "sort_controls") {
            Surface(
              modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = ZippOrange)
                  Text("Szybkie przyjęcie na sortowni", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedTextField(
                  value = sortScanInput,
                  onValueChange = { sortScanInput = it },
                  label = { Text("Numer przesyłki lub 9-cyfrowy kod z paczki") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("sorting_scan_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  Button(
                    enabled = sortScanInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                    onClick = {
                      portalVm.updateShipmentStatus(
                        trackingNumber = sortScanInput,
                        newStatus = ShipmentStatus.RECEIVED_AT_SORTING,
                        locationText = hubs.firstOrNull()?.name ?: "Sortownia Zipp",
                        note = "Skan przyjęcia na sortowni",
                      )
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("sorting_receive_button"),
                  ) {
                    Text("Przyjmij", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                  OutlinedButton(
                    enabled = sortScanInput.isNotBlank(),
                    onClick = { portalVm.markPhysicalLabelAttached(sortScanInput) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("sorting_confirm_label_button"),
                  ) {
                    Icon(Icons.Outlined.Verified, contentDescription = null, tint = palette.successFg, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Etykieta OK", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
              }
            }
          }

          items(allShipments, key = { "sort_${it.trackingNumber}" }) { shipment ->
            Box(modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp)) {
              PortalShipmentCard(
                shipment = shipment,
                actionLabel = "Przyjmij / sortuj",
                onQuickAction = {
                  portalVm.updateShipmentStatus(
                    trackingNumber = shipment.trackingNumber,
                    newStatus = ShipmentStatus.SORTING,
                    locationText = hubs.firstOrNull()?.name ?: "Sortownia główna Zipp",
                    note = "Szybkie sortowanie",
                  )
                },
                onClick = { portalVm.openShipmentDetail(shipment.trackingNumber) },
              )
            }
          }
        }

        PortalTab.COURIER -> {
          item(key = "courier_offline_card") {
            Surface(
              modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("Tryb pracy offline kuriera", style = MaterialTheme.typography.titleMedium)
                    Text(
                      "Oczekujących zdarzeń w kolejce: ${offlineQueue.size}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Switch(
                    checked = courierOfflineMode,
                    onCheckedChange = portalVm::setCourierOfflineMode,
                    modifier = Modifier.testTag("courier_offline_switch"),
                  )
                }
                if (offlineQueue.isNotEmpty()) {
                  Button(
                    onClick = portalVm::flushOfflineQueue,
                    colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("courier_sync_queue_button"),
                  ) {
                    Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Synchronizuj kolejkę offline (${offlineQueue.size})")
                  }
                }
              }
            }
          }

          val courierShipments = allShipments.filter {
            activeStaff.hasAdminAccess ||
              it.assignedCourierId == activeStaff.id ||
              it.status in setOf(
                ShipmentStatus.RECEIVED_AT_HUB.name,
                ShipmentStatus.ASSIGNED_TO_COURIER.name,
                ShipmentStatus.OUT_FOR_DELIVERY.name,
                ShipmentStatus.FAILED_DELIVERY.name,
              )
          }
          if (courierShipments.isEmpty()) {
            item(key = "courier_empty") { EmptyCard("Brak przypisanych paczek kurierskich.") }
          } else {
            items(courierShipments, key = { "cour_${it.trackingNumber}" }) { shipment ->
              Box(modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp)) {
                PortalShipmentCard(
                  shipment = shipment,
                  actionLabel = if (shipment.status == ShipmentStatus.OUT_FOR_DELIVERY.name) "Doręcz" else "Wydaj do doręczenia",
                  onQuickAction = {
                    val targetSt =
                      if (shipment.status == ShipmentStatus.OUT_FOR_DELIVERY.name) ShipmentStatus.DELIVERED
                      else ShipmentStatus.OUT_FOR_DELIVERY
                    portalVm.updateShipmentStatus(
                      trackingNumber = shipment.trackingNumber,
                      newStatus = targetSt,
                      locationText = shipment.recipientCity,
                      note = if (targetSt == ShipmentStatus.DELIVERED) "Doręczono przez kuriera" else "Kurier w drodze do odbiorcy",
                      offlineMode = courierOfflineMode,
                    )
                  },
                  onClick = { portalVm.openShipmentDetail(shipment.trackingNumber) },
                )
              }
            }
          }
        }

        PortalTab.TEAM -> {
          item(key = "team_section") {
            Box(modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp)) {
              StaffPortalTeamSection(
                currentAdmin = activeStaff,
                allUsers = allUsers,
                cloudUsers = cloudUsers,
                hubs = hubs,
                onOpenCreateStaff = { showCreateStaffDialog = true },
                onUpdateLocalRoles = portalVm::updateStaffRoles,
                onUpdateCloudRoles = portalVm::updateCloudUserPermissions,
              )
            }
          }
        }

        PortalTab.SYSTEM -> {
          item(key = "hubs_header") {
            Column(
              modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = { showCreateHubDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("system_add_hub_button"),
              ) {
                Icon(Icons.Outlined.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Dodaj oddział / sortownię")
              }
              Text("Oddziały Zipp (${hubs.size})", style = MaterialTheme.typography.titleMedium)
            }
          }
          items(hubs, key = { "hub_${it.id}" }) { hub ->
            Box(modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp)) {
              HubCard(hub)
            }
          }
          item(key = "audit_header") {
            Box(modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp).padding(top = 6.dp)) {
              Text("Dziennik operacji (${auditLogs.size})", style = MaterialTheme.typography.titleMedium)
            }
          }
          items(auditLogs.take(40), key = { "audit_${it.id}" }) { log ->
            Box(modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp)) {
              AuditLogCard(log)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PortalShipmentCard(
  shipment: ShipmentEntity,
  actionLabel: String? = null,
  onQuickAction: (() -> Unit)? = null,
  onClick: () -> Unit,
) {
  val status = remember(shipment.status) {
    runCatching { ShipmentStatus.valueOf(shipment.status) }.getOrDefault(ShipmentStatus.CREATED)
  }
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier =
      Modifier
        .fillMaxWidth()
        .zippPressClickable(onClick = onClick)
        .testTag("portal_shipment_${shipment.trackingNumber}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          ZippFormatters.groupTracking(shipment.trackingNumber),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        ShipmentStatusBadge(status, animatePulse = false)
      }
      Text(
        "Nadawca: ${shipment.senderName} (${shipment.senderCity})",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        "Odbiorca: ${shipment.recipientName} · ${shipment.recipientStreet}, ${shipment.recipientZip} ${shipment.recipientCity}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val codeInfo =
          if (shipment.digitalCode.isNotBlank()) "Kod ${ZippFormatters.groupDigitalCode(shipment.digitalCode)}"
          else "Etykieta PDF"
        Text(
          "${shipment.regionCode} → ${shipment.destinationCode} · $codeInfo",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!shipment.assignedCourierName.isNullOrBlank()) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(14.dp))
            Text(shipment.assignedCourierName, style = MaterialTheme.typography.labelSmall, color = ZippOrange)
          }
        }
      }
      if (actionLabel != null && onQuickAction != null) {
        OutlinedButton(
          onClick = onQuickAction,
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text(actionLabel)
        }
      }
    }
  }
}

@Composable
private fun HubCard(hub: HubEntity) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text("${hub.code} · ${hub.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Text("${hub.city}, ${hub.address} (region ${hub.regionCode})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun AuditLogCard(log: AuditLogEntity) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(log.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ZippOrange)
        Text(ZippFormatters.formatDateTime(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Text("${log.actorName} (${log.actorRole}) · ${log.targetRef}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
      if (log.details.isNotBlank()) {
        Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

@Composable
private fun EmptyCard(text: String) {
  Surface(
    modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(18.dp),
    )
  }
}
