package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HubEntity
import com.example.data.local.ShipmentEntity
import com.example.data.local.UserEntity
import com.example.data.model.ShipmentStatus
import com.example.ui.components.BarcodeScannerCard
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters

import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalPrintshop
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@Composable
fun SortingPanel(
  shipments: List<ShipmentEntity>,
  hubs: List<HubEntity>,
  couriers: List<UserEntity>,
  onUpdateStatus: (String, ShipmentStatus, String, String, Long?) -> Unit,
  onAssignCourier: (String, UserEntity) -> Unit,
  onAttachPhysicalLabel: (ShipmentEntity) -> Unit,
  onOpenTracking: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTracking by remember { mutableStateOf(shipments.firstOrNull()?.trackingNumber.orEmpty()) }
  var selectedHubId by remember(hubs) { mutableStateOf(hubs.firstOrNull()?.id) }
  var statusNote by remember { mutableStateOf("") }

  val selectedShipment =
    shipments.firstOrNull {
      it.trackingNumber == selectedTracking ||
        (it.digitalCode.isNotBlank() && it.digitalCode == selectedTracking)
    }
  val selectedHub = hubs.firstOrNull { it.id == selectedHubId }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column {
          Image(
            painter = painterResource(R.drawable.zipp_sorting_hub),
            contentDescription = stringResource(R.string.cd_sorting_banner),
            modifier = Modifier.fillMaxWidth().height(126.dp).clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
            contentScale = ContentScale.Crop,
          )
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Outlined.Warehouse, contentDescription = null, tint = ZippOrange)
            Column(modifier = Modifier.weight(1f)) {
              Text("Panel Sortowni", style = MaterialTheme.typography.titleLarge)
              Text(
                "Przyjęcia, sortowanie, wysyłki liniowe i przypisywanie do kurierów.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    item {
      BarcodeScannerCard(
        title = "Skanowanie lub wyszukiwanie paczki",
        subtitle = "Zeskanuj kod QR / Code128 lub wpisz numer przesyłki",
        availableTrackings = shipments.map { it.trackingNumber },
        onCodeResolved = { selectedTracking = it },
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
      )
    }

    if (hubs.isNotEmpty()) {
      item {
        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Aktywny oddział / sortownia:", style = MaterialTheme.typography.labelLarge)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(hubs) { hub ->
              FilterChip(
                selected = hub.id == selectedHubId,
                onClick = { selectedHubId = hub.id },
                label = { Text("${hub.code} (${hub.city})", maxLines = 1) },
              )
            }
          }
        }
      }
    }

    if (selectedShipment != null) {
      val st = runCatching { ShipmentStatus.valueOf(selectedShipment.status) }.getOrDefault(ShipmentStatus.CREATED)
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(ZippFormatters.groupTracking(selectedShipment.trackingNumber), style = MaterialTheme.typography.titleLarge)
                Text(
                  "Rejon: ${selectedShipment.regionCode}  ·  Destynacja: ${selectedShipment.destinationCode}",
                  style = MaterialTheme.typography.bodySmall,
                  color = ZippOrange,
                )
                Text(
                  "Odbiorca: ${selectedShipment.recipientName}, ${selectedShipment.recipientZip} ${selectedShipment.recipientCity}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              ShipmentStatusBadge(st)
            }

            if (selectedShipment.digitalCode.isNotBlank()) {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (selectedShipment.physicalLabelAttached) StatusSuccessBg else StatusWarningBg,
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      if (selectedShipment.physicalLabelAttached) Icons.Outlined.CheckCircle else Icons.Outlined.LocalPrintshop,
                      contentDescription = null,
                      tint = if (selectedShipment.physicalLabelAttached) StatusSuccess else StatusWarning,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        "Kod z paczki: ${ZippFormatters.groupDigitalCode(selectedShipment.digitalCode)}",
                        style = MaterialTheme.typography.titleMedium,
                      )
                      Text(
                        if (selectedShipment.physicalLabelAttached) "Etykieta fizyczna wydrukowana i naklejona"
                        else "Klient napisał kod na paczce — naklej etykietę fizyczną 100×150 mm",
                        style = MaterialTheme.typography.bodySmall,
                      )
                    }
                  }
                  if (!selectedShipment.physicalLabelAttached) {
                    Button(
                      onClick = { onAttachPhysicalLabel(selectedShipment) },
                      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sorting_attach_label_button"),
                    ) {
                      Icon(Icons.Outlined.LocalPrintshop, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(8.dp))
                      Text("Drukuj i oznacz etykietę fizyczną")
                    }
                  }
                }
              }
            }

            OutlinedTextField(
              value = statusNote,
              onValueChange = { statusNote = it },
              label = { Text("Notatka sortowni (np. rampa, wózek, kierunek)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("sorting_note_input"),
            )

            Text("Zmień status (uprawnienia sortowni):", style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              ShipmentStatus.sortingAllowed.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  pair.forEach { target ->
                    OutlinedButton(
                      onClick = {
                        onUpdateStatus(
                          selectedShipment.trackingNumber,
                          target,
                          selectedHub?.let { "${it.name} (${it.code})" } ?: selectedShipment.currentLocationText,
                          statusNote,
                          selectedHub?.id,
                        )
                        statusNote = ""
                      },
                      modifier = Modifier.weight(1f).height(48.dp).testTag("sorting_status_${target.name.lowercase()}"),
                    ) {
                      Text(target.labelPl, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                  }
                  if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
              }
            }

            if (couriers.isNotEmpty()) {
              Text("Przypisz kuriera:", style = MaterialTheme.typography.labelLarge)
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(couriers) { courier ->
                  Button(
                    onClick = { onAssignCourier(selectedShipment.trackingNumber, courier) },
                    modifier = Modifier.height(48.dp),
                  ) {
                    Text(courier.fullName, maxLines = 1)
                  }
                }
              }
            }

            Button(
              onClick = { onOpenTracking(selectedShipment.trackingNumber) },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sorting_open_history_button"),
            ) {
              Text("Pełna historia i etykieta")
            }
          }
        }
      }
    }

    item {
      Column(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Wszystkie przesyłki (${shipments.size})", style = MaterialTheme.typography.titleMedium)
        if (shipments.isEmpty()) {
          Text(
            "Brak przesyłek w bazie danych.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        shipments.forEach { s ->
          val st = runCatching { ShipmentStatus.valueOf(s.status) }.getOrDefault(ShipmentStatus.CREATED)
          Surface(
            onClick = { selectedTracking = s.trackingNumber },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
              if (s.trackingNumber == selectedTracking) 2.dp else 1.dp,
              if (s.trackingNumber == selectedTracking) ZippOrange else MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(ZippFormatters.groupTracking(s.trackingNumber), style = MaterialTheme.typography.titleMedium)
                val codeInfo =
                  if (s.digitalCode.isNotBlank()) "Kod ${ZippFormatters.groupDigitalCode(s.digitalCode)} · "
                  else ""
                Text("$codeInfo${s.destinationCode} · ${s.recipientCity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
              }
              Spacer(Modifier.width(8.dp))
              ShipmentStatusBadge(st)
            }
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}
