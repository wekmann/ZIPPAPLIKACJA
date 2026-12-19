package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.OfflineQueueEntity
import com.example.data.local.ShipmentEntity
import com.example.data.model.ShipmentStatus
import com.example.ui.components.BarcodeScannerCard
import com.example.ui.components.CourierRouteMapCard
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.ZippOrange
import com.example.util.RouteOptimizer
import com.example.util.ZippFormatters
import com.google.android.gms.location.LocationServices

import androidx.compose.material.icons.outlined.LocalPrintshop

@SuppressLint("MissingPermission")
@Composable
fun CourierPanel(
  shipments: List<ShipmentEntity>,
  offlineMode: Boolean,
  offlineQueue: List<OfflineQueueEntity>,
  onToggleOfflineMode: (Boolean) -> Unit,
  onSyncOfflineQueue: () -> Unit,
  onUpdateStatus: (String, ShipmentStatus, String, String, Boolean) -> Unit,
  onAttachPhysicalLabel: (ShipmentEntity) -> Unit,
  onOpenTracking: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var subTab by remember { mutableIntStateOf(0) } // 0=Lista, 1=Mapa GPS, 2=Skaner, 3=Historia
  var courierLat by remember { mutableStateOf(52.2297) }
  var courierLng by remember { mutableStateOf(21.0122) }
  var gpsStatus by remember { mutableStateOf("Brak odczytu GPS — pobierz lokalizację") }
  var failDialogTracking by remember { mutableStateOf<String?>(null) }
  var failReason by remember { mutableStateOf("Odbiorca nieobecny pod adresem") }

  val fetchLocation = {
    runCatching {
      val client = LocationServices.getFusedLocationProviderClient(context)
      client.lastLocation.addOnSuccessListener { loc ->
        if (loc != null) {
          courierLat = loc.latitude
          courierLng = loc.longitude
          gpsStatus = "GPS aktywny (${String.format("%.3f", loc.latitude)}, ${String.format("%.3f", loc.longitude)})"
        } else {
          gpsStatus = "Brak odczytu GPS — użyto lokalizacji hubu"
        }
      }
    }
  }

  val locationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
      val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
        result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      if (granted) {
        fetchLocation()
      } else {
        gpsStatus = "Brak zgody na GPS — użyto lokalizacji hubu"
      }
    }

  val activeStops = remember(shipments) {
    shipments.filter {
      it.status == ShipmentStatus.ASSIGNED_TO_COURIER.name ||
        it.status == ShipmentStatus.OUT_FOR_DELIVERY.name ||
        it.status == ShipmentStatus.FAILED_DELIVERY.name
    }
  }
  val historyStops = remember(shipments) {
    shipments.filter {
      it.status == ShipmentStatus.DELIVERED.name || it.status == ShipmentStatus.RETURNED_TO_SENDER.name
    }
  }
  val pendingCount = offlineQueue.count { !it.isSynced }
  val routePlan = remember(courierLat, courierLng, activeStops) {
    RouteOptimizer.optimizeRoute(courierLat, courierLng, activeStops)
  }

  if (failDialogTracking != null) {
    AlertDialog(
      onDismissRequest = { failDialogTracking = null },
      title = { Text("Nieudana próba doręczenia") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Podaj powód nieudanej próby dla przesyłki ${ZippFormatters.groupTracking(failDialogTracking!!)}:")
          OutlinedTextField(
            value = failReason,
            onValueChange = { failReason = it },
            label = { Text("Powód") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateStatus(
              failDialogTracking!!,
              ShipmentStatus.FAILED_DELIVERY,
              "W terenie",
              failReason,
              offlineMode,
            )
            failDialogTracking = null
          },
        ) {
          Text("Zapisz")
        }
      },
      dismissButton = {
        TextButton(onClick = { failDialogTracking = null }) { Text("Anuluj") }
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Offline mode banner
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (offlineMode) StatusWarningBg else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (offlineMode) StatusWarning else MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(
                if (offlineMode) Icons.Outlined.CloudOff else Icons.Outlined.CloudSync,
                contentDescription = null,
                tint = if (offlineMode) StatusWarning else ZippOrange,
              )
              Column {
                Text(if (offlineMode) "Tryb offline kuriera" else "Połączenie online", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Kolejka do synchronizacji: $pendingCount",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = offlineMode,
              onCheckedChange = onToggleOfflineMode,
              modifier = Modifier.testTag("courier_offline_switch"),
            )
          }
          if (pendingCount > 0) {
            Button(
              onClick = onSyncOfflineQueue,
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("courier_sync_queue_button"),
            ) {
              Text("Synchronizuj teraz ($pendingCount)")
            }
          }
        }
      }
    }

    // Mobile-first sub-tabs
    item {
      LazyRow(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        itemsIndexed(listOf("Lista (${activeStops.size})", "Mapa GPS", "Skaner", "Historia")) { idx, label ->
          FilterChip(
            selected = subTab == idx,
            onClick = { subTab = idx },
            label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
            modifier = Modifier.testTag("courier_tab_$idx"),
          )
        }
      }
    }

    when (subTab) {
      0 -> {
        if (activeStops.isEmpty()) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Text(
                "Brak przypisanych przesyłek do doręczenia.",
                modifier = Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        } else {
          items(routePlan.stops, key = { it.shipment.id }) { stop ->
            val s = stop.shipment
            val st = runCatching { ShipmentStatus.valueOf(s.status) }.getOrDefault(ShipmentStatus.OUT_FOR_DELIVERY)
            Surface(
              modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.Top,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      "#${stop.order} · ${s.recipientName}",
                      style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                      "${s.recipientStreet}, ${s.recipientZip} ${s.recipientCity}",
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Medium,
                    )
                    Text(
                      "${ZippFormatters.groupTracking(s.trackingNumber)} · ${stop.distanceFromPrevKm} km · tel. ${s.recipientPhone}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  ShipmentStatusBadge(st)
                }

                if (s.digitalCode.isNotBlank() && !s.physicalLabelAttached) {
                  OutlinedButton(
                    onClick = { onAttachPhysicalLabel(s) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("courier_attach_label_${s.trackingNumber}"),
                  ) {
                    Icon(Icons.Outlined.LocalPrintshop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                      "Kod ${ZippFormatters.groupDigitalCode(s.digitalCode)} — drukuj etykietę fizyczną",
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                } else if (s.digitalCode.isNotBlank()) {
                  Text(
                    "Kod z paczki: ${ZippFormatters.groupDigitalCode(s.digitalCode)} · Etykieta fizyczna naklejona",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                if (s.codAmountPln > 0.0) {
                  Text(
                    "Pobranie do odebrania: ${ZippFormatters.formatPln(s.codAmountPln)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = ZippOrange,
                  )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Button(
                    onClick = {
                      onUpdateStatus(
                        s.trackingNumber,
                        ShipmentStatus.DELIVERED,
                        "${s.recipientCity}, ${s.recipientStreet}",
                        "Doręczono odbiorcy",
                        offlineMode,
                      )
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("courier_deliver_${s.trackingNumber}"),
                  ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Doręczono", maxLines = 1)
                  }
                  OutlinedButton(
                    onClick = { failDialogTracking = s.trackingNumber },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("courier_fail_${s.trackingNumber}"),
                  ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Awizo / brak", maxLines = 1)
                  }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = {
                      onUpdateStatus(
                        s.trackingNumber,
                        ShipmentStatus.OUT_FOR_DELIVERY,
                        "${s.recipientCity} — na trasie",
                        "Wyruszyło do doręczenia",
                        offlineMode,
                      )
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                  ) {
                    Text("W doręczeniu", maxLines = 1)
                  }
                  OutlinedButton(
                    onClick = {
                      RouteOptimizer.openExternalNavigation(context, s.recipientLat, s.recipientLng, s.recipientStreet)
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                  ) {
                    Icon(Icons.Outlined.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nawiguj", maxLines = 1)
                  }
                }
              }
            }
          }
        }
      }

      1 -> {
        item {
          CourierRouteMapCard(
            plan = routePlan,
            gpsStatusLabel = gpsStatus,
            onRequestGps = {
              val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
              val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
              if (hasFine || hasCoarse) {
                fetchLocation()
              } else {
                locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
              }
            },
            onNavigateStop = { stop ->
              RouteOptimizer.openExternalNavigation(
                context,
                stop.shipment.recipientLat,
                stop.shipment.recipientLng,
                stop.shipment.recipientStreet,
              )
            },
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          )
        }
      }

      2 -> {
        item {
          BarcodeScannerCard(
            title = "Skaner kurierski QR / Code128",
            subtitle = "Szybkie otwarcie szczegółów paczki w terenie",
            availableTrackings = activeStops.map { it.trackingNumber },
            onCodeResolved = onOpenTracking,
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          )
        }
      }

      else -> {
        if (historyStops.isEmpty()) {
          item {
            Text("Brak zakończonych doręczeń.", style = MaterialTheme.typography.bodyMedium)
          }
        } else {
          items(historyStops, key = { it.id }) { s ->
            val st = runCatching { ShipmentStatus.valueOf(s.status) }.getOrDefault(ShipmentStatus.DELIVERED)
            Surface(
              onClick = { onOpenTracking(s.trackingNumber) },
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            ) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(s.recipientName, style = MaterialTheme.typography.titleMedium)
                  Text("${ZippFormatters.groupTracking(s.trackingNumber)} · ${s.recipientCity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ShipmentStatusBadge(st)
              }
            }
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}
