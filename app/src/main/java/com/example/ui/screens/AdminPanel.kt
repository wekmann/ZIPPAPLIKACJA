package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AuditLogEntity
import com.example.data.local.HubEntity
import com.example.data.local.ShipmentEntity
import com.example.data.local.UserEntity
import com.example.data.model.ShipmentStatus
import com.example.data.model.UserRole
import com.example.ui.components.ShipmentStatusBadge
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters

@Composable
fun AdminPanel(
  users: List<UserEntity>,
  shipments: List<ShipmentEntity>,
  hubs: List<HubEntity>,
  auditLogs: List<AuditLogEntity>,
  onCreateEmployee: (String, String, String, String, String, UserRole, Long?) -> Unit,
  onUpdateUserPermissions: (Long, UserRole, Boolean, Long?) -> Unit,
  onCreateHub: (String, String, String, String, String) -> Unit,
  onDeleteShipment: (String) -> Unit,
  onOpenTracking: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var tab by remember { mutableIntStateOf(0) } // 0=Przegląd, 1=Użytkownicy, 2=Oddziały, 3=Audyt
  var parcelSearch by remember { mutableStateOf("") }
  var pendingDelete by remember { mutableStateOf<ShipmentEntity?>(null) }

  // Create employee form
  var empName by remember { mutableStateOf("") }
  var empUsername by remember { mutableStateOf("") }
  var empEmail by remember { mutableStateOf("") }
  var empPhone by remember { mutableStateOf("") }
  var empPassword by remember { mutableStateOf("") }
  var empRole by remember { mutableStateOf(UserRole.COURIER) }
  var empHubId by remember(hubs) { mutableStateOf(hubs.firstOrNull()?.id) }

  // Create hub form
  var hubCode by remember { mutableStateOf("") }
  var hubName by remember { mutableStateOf("") }
  var hubCity by remember { mutableStateOf("") }
  var hubAddress by remember { mutableStateOf("") }
  var hubRegion by remember { mutableStateOf("") }

  val filteredShipments = remember(shipments, parcelSearch) {
    val q = parcelSearch.trim().lowercase()
    if (q.isEmpty()) shipments
    else shipments.filter {
      it.trackingNumber.contains(q, ignoreCase = true) ||
        it.recipientName.contains(q, ignoreCase = true) ||
        it.recipientCity.contains(q, ignoreCase = true) ||
        it.senderCity.contains(q, ignoreCase = true)
    }
  }

  pendingDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDelete = null },
      title = { Text("Usunąć przesyłkę?") },
      text = {
        Text(
          "Przesyłka ${ZippFormatters.groupTracking(target.trackingNumber)} (${target.senderCity} → ${target.recipientCity}) zostanie trwale usunięta wraz z historią statusów.",
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteShipment(target.trackingNumber)
            pendingDelete = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
          modifier = Modifier.testTag("admin_confirm_delete_shipment"),
        ) {
          Text("Usuń")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDelete = null }) {
          Text("Anuluj")
        }
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      LazyRow(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        itemsIndexed(listOf("Przegląd", "Role (${users.size})", "Oddziały", "Audyt")) { idx, label ->
          FilterChip(
            selected = tab == idx,
            onClick = { tab = idx },
            label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
            modifier = Modifier.testTag("admin_tab_$idx"),
          )
        }
      }
    }

    when (tab) {
      0 -> {
        item {
          Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            KpiBox("Przesyłki", "${shipments.size}", Modifier.weight(1f))
            KpiBox("Użytkownicy", "${users.size}", Modifier.weight(1f))
            KpiBox("Oddziały", "${hubs.size}", Modifier.weight(1f))
          }
        }
        item {
          Column(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Wszystkie przesyłki w systemie (${filteredShipments.size})", style = MaterialTheme.typography.titleMedium)
            if (shipments.isNotEmpty()) {
              OutlinedTextField(
                value = parcelSearch,
                onValueChange = { parcelSearch = it },
                label = { Text("Szukaj paczki (numer, miasto, odbiorca)") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_parcel_search"),
              )
            }
            if (filteredShipments.isEmpty()) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  if (shipments.isEmpty()) "Brak przesyłek w systemie."
                  else "Brak przesyłek pasujących do wyszukiwania.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(20.dp),
                )
              }
            } else {
              filteredShipments.forEach { s ->
                val st = runCatching { ShipmentStatus.valueOf(s.status) }.getOrDefault(ShipmentStatus.CREATED)
                Surface(
                  onClick = { onOpenTracking(s.trackingNumber) },
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                      Text(
                        ZippFormatters.groupTracking(s.trackingNumber),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        "${s.senderCity} → ${s.recipientCity} · ${ZippFormatters.formatPln(s.pricePln)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      ShipmentStatusBadge(st)
                    }
                    IconButton(
                      onClick = { pendingDelete = s },
                      modifier = Modifier.testTag("admin_delete_shipment_${s.trackingNumber}"),
                    ) {
                      Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Usuń przesyłkę",
                        tint = StatusDanger,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      1 -> {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text("Dodaj pracownika, kuriera lub administratora", style = MaterialTheme.typography.titleLarge)
              OutlinedTextField(empName, { empName = it }, label = { Text("Imię i nazwisko") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("admin_emp_name"))
              OutlinedTextField(empUsername, { empUsername = it }, label = { Text("Nazwa użytkownika (login)") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("admin_emp_username"))
              OutlinedTextField(empEmail, { empEmail = it }, label = { Text("E-mail służbowy (opcjonalnie przy loginie)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("admin_emp_email"))
              OutlinedTextField(empPhone, { empPhone = it }, label = { Text("Telefon") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("admin_emp_phone"))
              OutlinedTextField(empPassword, { empPassword = it }, label = { Text("Hasło początkowe (min. 8 znaków)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("admin_emp_password"))
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(UserRole.entries) { r ->
                  FilterChip(selected = empRole == r, onClick = { empRole = r }, label = { Text(r.labelPl) })
                }
              }
              Button(
                onClick = {
                  onCreateEmployee(empName, empUsername, empEmail, empPhone, empPassword, empRole, empHubId)
                  empName = ""; empUsername = ""; empEmail = ""; empPhone = ""; empPassword = ""
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_create_user_button"),
              ) {
                Text("Utwórz konto")
              }
            }
          }
        }

        items(users, key = { it.id }) { u ->
          val currentRole = runCatching { UserRole.valueOf(u.role) }.getOrDefault(UserRole.CUSTOMER)
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(u.fullName, style = MaterialTheme.typography.titleMedium)
                  val userMeta = buildString {
                    if (u.username.isNotBlank()) append("@${u.username} · ")
                    append(u.email)
                    append(" · ${currentRole.labelPl}")
                  }
                  Text(userMeta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                  checked = u.isActive,
                  onCheckedChange = { onUpdateUserPermissions(u.id, currentRole, it, u.assignedHubId) },
                )
              }
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(UserRole.entries) { r ->
                  FilterChip(
                    selected = currentRole == r,
                    onClick = { onUpdateUserPermissions(u.id, r, u.isActive, u.assignedHubId) },
                    label = { Text(r.shortPl) },
                  )
                }
              }
            }
          }
        }
      }

      2 -> {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text("Dodaj oddział / sortownię", style = MaterialTheme.typography.titleLarge)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(hubCode, { hubCode = it }, label = { Text("Kod (np. LOD-01)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(hubRegion, { hubRegion = it }, label = { Text("Rejon (R90)") }, singleLine = true, modifier = Modifier.weight(0.6f))
              }
              OutlinedTextField(hubName, { hubName = it }, label = { Text("Nazwa oddziału") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(hubCity, { hubCity = it }, label = { Text("Miasto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(hubAddress, { hubAddress = it }, label = { Text("Adres") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              Button(
                onClick = {
                  onCreateHub(hubCode, hubName, hubCity, hubAddress, hubRegion)
                  hubCode = ""; hubName = ""; hubCity = ""; hubAddress = ""; hubRegion = ""
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_create_hub_button"),
              ) {
                Text("Zapisz oddział")
              }
            }
          }
        }
        items(hubs, key = { it.id }) { h ->
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${h.code} · ${h.name}", style = MaterialTheme.typography.titleMedium)
                Text("${h.address} (${h.regionCode})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text(h.city, style = MaterialTheme.typography.labelLarge, color = ZippOrange)
            }
          }
        }
      }

      else -> {
        items(auditLogs, key = { it.id }) { log ->
          Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(log.action, style = MaterialTheme.typography.labelLarge, color = ZippOrange)
                Text(ZippFormatters.formatDateTime(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text("${log.actorName} (${log.actorRole}) → ${log.targetRef}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
              Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun KpiBox(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(value, style = MaterialTheme.typography.headlineMedium, color = ZippOrange)
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
