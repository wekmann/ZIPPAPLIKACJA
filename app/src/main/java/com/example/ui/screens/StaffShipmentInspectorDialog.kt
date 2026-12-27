package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ShipmentEntity
import com.example.data.local.StatusHistoryEntity
import com.example.data.local.UserEntity
import com.example.data.model.DeliveryMethod
import com.example.data.model.LabelFormat
import com.example.data.model.ParcelSize
import com.example.data.model.ShipmentStatus
import com.example.ui.components.DigitalCodeBadgeCard
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.components.StatusTimeline
import com.example.ui.components.ZippLabelPreviewCard
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffShipmentInspectorDialog(
  shipment: ShipmentEntity,
  history: List<StatusHistoryEntity>,
  actor: UserEntity,
  activeCouriers: List<UserEntity>,
  monoLogo: Boolean,
  offlineMode: Boolean,
  onDismiss: () -> Unit,
  onChangeStatus: (ShipmentStatus, location: String, note: String) -> Unit,
  onAssignCourier: (UserEntity) -> Unit,
  onConfirmPhysicalLabel: () -> Unit,
  onOpenPdf: () -> Unit,
  onSharePdf: () -> Unit,
  onDeleteShipment: () -> Unit,
) {
  val context = LocalContext.current
  val palette = LocalZippColors.current
  val currentStatus = remember(shipment.status) {
    runCatching { ShipmentStatus.valueOf(shipment.status) }.getOrDefault(ShipmentStatus.CREATED)
  }
  val deliveryMethod = remember(shipment.deliveryMethod) {
    runCatching { DeliveryMethod.valueOf(shipment.deliveryMethod) }.getOrDefault(DeliveryMethod.COURIER_STANDARD)
  }
  val parcelSize = remember(shipment.parcelSize) {
    runCatching { ParcelSize.valueOf(shipment.parcelSize) }.getOrDefault(ParcelSize.A)
  }
  val allowedStatuses = remember(actor) {
    when {
      actor.hasAdminAccess -> ShipmentStatus.entries
      actor.hasSortingAccess && actor.hasCourierAccess ->
        (ShipmentStatus.sortingAllowed + ShipmentStatus.courierAllowed).distinct()
      actor.hasSortingAccess -> ShipmentStatus.sortingAllowed
      actor.hasCourierAccess -> ShipmentStatus.courierAllowed
      else -> emptyList()
    }
  }

  var selectedStatus by remember(shipment.status) { mutableStateOf(currentStatus) }
  var locationInput by remember(shipment.currentLocationText) { mutableStateOf(shipment.currentLocationText) }
  var noteInput by remember(shipment.trackingNumber) { mutableStateOf("") }
  var showPrintLabelEvenForDigital by remember(shipment.trackingNumber) { mutableStateOf(false) }
  var confirmDeleteDialog by remember { mutableStateOf(false) }

  if (confirmDeleteDialog && actor.hasAdminAccess) {
    AlertDialog(
      onDismissRequest = { confirmDeleteDialog = false },
      icon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = palette.dangerFg) },
      title = { Text("Usunąć paczkę z systemu?") },
      text = {
        Text(
          "Przesyłka ${ZippFormatters.groupTracking(shipment.trackingNumber)} (${shipment.senderName} → ${shipment.recipientName}) zostanie trwale usunięta z lokalnej bazy oraz zsynchronizowanej chmury."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            confirmDeleteDialog = false
            onDeleteShipment()
          },
          colors = ButtonDefaults.buttonColors(containerColor = palette.dangerFg, contentColor = Color.White),
          modifier = Modifier.testTag("inspector_confirm_delete_button"),
        ) {
          Text("Usuń trwale")
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmDeleteDialog = false }) { Text("Anuluj") }
      },
    )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      topBar = {
        Surface(color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("inspector_close_button")) {
              Icon(Icons.Outlined.Close, contentDescription = "Zamknij podgląd")
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                ZippFormatters.groupTracking(shipment.trackingNumber),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                "${shipment.regionCode} → ${shipment.destinationCode} · ${deliveryMethod.labelPl}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            ShipmentStatusBadge(currentStatus, animatePulse = false)
          }
        }
      },
    ) { innerPadding ->
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // 1. Sender & Recipient complete inspection card (unmasked phones for staff/admin)
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Nadawca i odbiorca", style = MaterialTheme.typography.titleMedium)
            PartyBlock(
              badge = "NADAWCA",
              name = shipment.senderName,
              street = shipment.senderStreet,
              cityLine = "${shipment.senderZip} ${shipment.senderCity}",
              phone = shipment.senderPhone,
              email = shipment.senderEmail,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PartyBlock(
              badge = "ODBIORCA",
              name = shipment.recipientName,
              street = shipment.recipientStreet,
              cityLine = "${shipment.recipientZip} ${shipment.recipientCity}",
              phone = shipment.recipientPhone,
              email = shipment.recipientEmail,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              MetaChip("Gabaryt ${parcelSize.code}", ZippFormatters.formatKg(shipment.weightKg))
              MetaChip("Opłata", ZippFormatters.formatPln(shipment.pricePln))
              MetaChip(
                "Pobranie",
                if (shipment.codAmountPln > 0.0) ZippFormatters.formatPln(shipment.codAmountPln) else "Brak",
              )
              if (shipment.fragile) MetaChip("Uwaga", "KRUCHE")
              if (!shipment.assignedCourierName.isNullOrBlank()) {
                MetaChip("Kurier", shipment.assignedCourierName)
              }
            }
            if (shipment.notes.isNotBlank()) {
              Text(
                "Uwagi nadawcy: ${shipment.notes}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // 2. Label Preview & PDF Export
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Podgląd etykiety i kod nadania", style = MaterialTheme.typography.titleMedium)
              if (shipment.labelFormat == LabelFormat.DIGITAL_QR.name) {
                TextButton(
                  onClick = { showPrintLabelEvenForDigital = !showPrintLabelEvenForDigital },
                ) {
                  Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(if (showPrintLabelEvenForDigital) "Pokaż kod" else "Etykieta 100×150")
                }
              }
            }

            if (shipment.labelFormat == LabelFormat.DIGITAL_QR.name && !showPrintLabelEvenForDigital) {
              DigitalCodeBadgeCard(
                trackingNumber = shipment.trackingNumber,
                digitalCode = shipment.digitalCode,
                physicalLabelAttached = shipment.physicalLabelAttached,
                onCopied = {
                  ZippFormatters.copyToClipboard(context, "Kod Zipp", shipment.digitalCode)
                },
              )
            } else {
              ZippLabelPreviewCard(
                shipment = shipment.copy(maskRecipientPhone = false),
                monoLogo = monoLogo,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = onOpenPdf,
                colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                modifier = Modifier.weight(1f).height(48.dp).testTag("inspector_open_pdf_button"),
              ) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Etykieta PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              OutlinedButton(
                onClick = onSharePdf,
                modifier = Modifier.weight(1f).height(48.dp).testTag("inspector_share_pdf_button"),
              ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Udostępnij", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }

            if (!shipment.physicalLabelAttached && (actor.hasAdminAccess || actor.hasSortingAccess || actor.hasCourierAccess)) {
              OutlinedButton(
                onClick = onConfirmPhysicalLabel,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inspector_confirm_label_button"),
              ) {
                Icon(Icons.Outlined.Verified, contentDescription = null, tint = palette.successFg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Potwierdź naklejenie etykiety fizycznej")
              }
            }
          }
        }

        // 3. Status Control
        if (allowedStatuses.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                if (actor.hasAdminAccess) "Zmiana statusu (wszystkie uprawnienia Admina)"
                else "Zmiana statusu przesyłki",
                style = MaterialTheme.typography.titleMedium,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                allowedStatuses.forEach { st ->
                  FilterChip(
                    selected = selectedStatus == st,
                    onClick = { selectedStatus = st },
                    label = { Text(st.labelPl, maxLines = 1) },
                    modifier = Modifier.testTag("inspector_status_${st.name}"),
                  )
                }
              }
              OutlinedTextField(
                value = locationInput,
                onValueChange = { locationInput = it },
                label = { Text("Lokalizacja / oddział") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                label = { Text("Notatka operacyjna (opcjonalnie)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              Button(
                onClick = { onChangeStatus(selectedStatus, locationInput, noteInput) },
                colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inspector_save_status_button"),
              ) {
                Text(if (offlineMode) "Zapisz status (kolejka offline)" else "Zapisz nowy status")
              }
            }
          }
        }

        // 4. Courier Assignment (Admin or Sorter)
        if ((actor.hasAdminAccess || actor.hasSortingAccess) && activeCouriers.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = ZippOrange)
                Text("Przypisz kuriera", style = MaterialTheme.typography.titleMedium)
              }
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                activeCouriers.forEach { courier ->
                  val isAssigned = shipment.assignedCourierId == courier.id
                  FilterChip(
                    selected = isAssigned,
                    onClick = { onAssignCourier(courier) },
                    label = { Text(courier.fullName, maxLines = 1) },
                    modifier = Modifier.testTag("inspector_assign_courier_${courier.id}"),
                  )
                }
              }
            }
          }
        }

        // 5. History Timeline
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Historia zdarzeń (${history.size})", style = MaterialTheme.typography.titleMedium)
            if (history.isEmpty()) {
              Text("Brak wpisów w historii.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
              StatusTimeline(history = history)
            }
          }
        }

        // 6. Admin Permanent Delete
        if (actor.hasAdminAccess) {
          OutlinedButton(
            onClick = { confirmDeleteDialog = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.dangerFg),
            border = BorderStroke(1.dp, palette.dangerFg.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("inspector_delete_shipment_button"),
          ) {
            Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Usuń paczkę z systemu (Admin)")
          }
        }

        Spacer(Modifier.height(12.dp))
      }
    }
  }
}

@Composable
private fun PartyBlock(
  badge: String,
  name: String,
  street: String,
  cityLine: String,
  phone: String,
  email: String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(badge, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ZippOrange)
    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Text("$street, $cityLine", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    val contact = listOf(phone.takeIf { it.isNotBlank() }?.let { "tel. $it" }, email.takeIf { it.isNotBlank() }).filterNotNull().joinToString(" · ")
    if (contact.isNotBlank()) {
      Text(contact, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun MetaChip(label: String, value: String) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text("$label:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
  }
}
