package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.CloudUserProfile
import com.example.data.local.HubEntity
import com.example.data.local.UserEntity
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.ZippOrange

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffPortalTeamSection(
  currentAdmin: UserEntity,
  allUsers: List<UserEntity>,
  cloudUsers: List<CloudUserProfile>,
  hubs: List<HubEntity>,
  onOpenCreateStaff: () -> Unit,
  onUpdateLocalRoles: (
    targetUserId: Long,
    canSort: Boolean,
    canDeliver: Boolean,
    makeAdmin: Boolean,
    isActive: Boolean,
    hubId: Long?,
    resetPassword: Boolean,
  ) -> Unit,
  onUpdateCloudRoles: (
    targetUid: String,
    canSort: Boolean,
    canDeliver: Boolean,
    adminAccess: Boolean,
    accountActive: Boolean,
  ) -> Unit,
) {
  val palette = LocalZippColors.current
  val staffUsers = allUsers.filter { it.hasStaffPortalAccess || it.role != "CUSTOMER" }
  val customerUsers = allUsers.filter { !it.hasStaffPortalAccess && it.role == "CUSTOMER" }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Button(
      onClick = onOpenCreateStaff,
      colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
      modifier = Modifier.fillMaxWidth().height(50.dp).testTag("team_add_staff_button"),
    ) {
      Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text("Utwórz kuriera, sortownię lub Admina")
    }

    Text(
      "Zespół i uprawnienia (${staffUsers.size})",
      style = MaterialTheme.typography.titleMedium,
    )

    staffUsers.forEach { member ->
      val hubCode = hubs.firstOrNull { it.id == member.assignedHubId }?.code
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                member.fullName + if (member.id == currentAdmin.id) " (Ty)" else "",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val loginLabel = listOfNotNull(
                member.username.takeIf { it.isNotBlank() }?.let { "@$it" },
                member.email.takeIf { it.isNotBlank() },
                hubCode?.let { "Oddział $it" },
              ).joinToString(" · ")
              Text(
                loginLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (member.isActive) palette.successBg else palette.dangerBg,
            ) {
              Text(
                if (member.isActive) "Aktywne" else "Zablokowane",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (member.isActive) palette.successFg else palette.dangerFg,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          if (member.mustSetPassword) {
            Text(
              "Oczekuje na ustawienie hasła przy pierwszym logowaniu.",
              style = MaterialTheme.typography.labelSmall,
              color = palette.warningFg,
            )
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FilterChip(
              selected = member.canSort,
              onClick = {
                onUpdateLocalRoles(
                  member.id,
                  !member.canSort,
                  member.canDeliver,
                  member.hasAdminAccess,
                  member.isActive,
                  member.assignedHubId,
                  false,
                )
              },
              label = { Text("Sortownia") },
              modifier = Modifier.testTag("staff_toggle_sort_${member.id}"),
            )
            FilterChip(
              selected = member.canDeliver,
              onClick = {
                onUpdateLocalRoles(
                  member.id,
                  member.canSort,
                  !member.canDeliver,
                  member.hasAdminAccess,
                  member.isActive,
                  member.assignedHubId,
                  false,
                )
              },
              label = { Text("Kurier") },
              modifier = Modifier.testTag("staff_toggle_courier_${member.id}"),
            )
            FilterChip(
              selected = member.hasAdminAccess,
              onClick = {
                onUpdateLocalRoles(
                  member.id,
                  member.canSort,
                  member.canDeliver,
                  !member.hasAdminAccess,
                  member.isActive,
                  member.assignedHubId,
                  false,
                )
              },
              label = { Text("Admin") },
              modifier = Modifier.testTag("staff_toggle_admin_${member.id}"),
            )
            FilterChip(
              selected = member.isActive,
              onClick = {
                onUpdateLocalRoles(
                  member.id,
                  member.canSort,
                  member.canDeliver,
                  member.hasAdminAccess,
                  !member.isActive,
                  member.assignedHubId,
                  false,
                )
              },
              label = { Text(if (member.isActive) "Aktywny" else "Wyłączony") },
              modifier = Modifier.testTag("staff_toggle_active_${member.id}"),
            )
          }

          if (!member.mustSetPassword) {
            OutlinedButton(
              onClick = {
                onUpdateLocalRoles(
                  member.id,
                  member.canSort,
                  member.canDeliver,
                  member.hasAdminAccess,
                  member.isActive,
                  member.assignedHubId,
                  true,
                )
              },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.height(48.dp).testTag("staff_reset_pw_${member.id}"),
            ) {
              Icon(Icons.Outlined.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Wyczyść hasło (ustawi przy logowaniu)", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }

    if (customerUsers.isNotEmpty()) {
      Spacer(Modifier.height(4.dp))
      Text(
        "Zwykłe konta klientów na urządzeniu (${customerUsers.size}) — możesz nadać im rolę",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      customerUsers.forEach { user ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${user.fullName} · ${user.email}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              OutlinedButton(
                onClick = { onUpdateLocalRoles(user.id, true, false, false, true, hubs.firstOrNull()?.id, false) },
                modifier = Modifier.height(48.dp),
              ) { Text("+ Sortownia") }
              OutlinedButton(
                onClick = { onUpdateLocalRoles(user.id, false, true, false, true, hubs.firstOrNull()?.id, false) },
                modifier = Modifier.height(48.dp),
              ) { Text("+ Kurier") }
              OutlinedButton(
                onClick = { onUpdateLocalRoles(user.id, true, true, false, true, hubs.firstOrNull()?.id, false) },
                modifier = Modifier.height(48.dp),
              ) { Text("+ Oba") }
              OutlinedButton(
                onClick = { onUpdateLocalRoles(user.id, true, true, true, true, hubs.firstOrNull()?.id, false) },
                modifier = Modifier.height(48.dp),
              ) { Text("+ Admin") }
            }
          }
        }
      }
    }

    if (cloudUsers.isNotEmpty()) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Outlined.CloudSync, contentDescription = null, tint = ZippOrange)
        Text("Konta Google w chmurze (${cloudUsers.size})", style = MaterialTheme.typography.titleMedium)
      }
      cloudUsers.forEach { cloudUser ->
        val targetUid = cloudUser.id.ifBlank { cloudUser.userId }
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              cloudUser.fullName.ifBlank { cloudUser.email },
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(cloudUser.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              FilterChip(
                selected = cloudUser.canSort,
                onClick = {
                  onUpdateCloudRoles(
                    targetUid,
                    !cloudUser.canSort,
                    cloudUser.canDeliver,
                    cloudUser.adminAccess,
                    cloudUser.accountActive,
                  )
                },
                label = { Text("Sortownia") },
              )
              FilterChip(
                selected = cloudUser.canDeliver,
                onClick = {
                  onUpdateCloudRoles(
                    targetUid,
                    cloudUser.canSort,
                    !cloudUser.canDeliver,
                    cloudUser.adminAccess,
                    cloudUser.accountActive,
                  )
                },
                label = { Text("Kurier") },
              )
              FilterChip(
                selected = cloudUser.adminAccess,
                onClick = {
                  onUpdateCloudRoles(
                    targetUid,
                    cloudUser.canSort,
                    cloudUser.canDeliver,
                    !cloudUser.adminAccess,
                    cloudUser.accountActive,
                  )
                },
                label = { Text("Admin") },
              )
              FilterChip(
                selected = cloudUser.accountActive,
                onClick = {
                  onUpdateCloudRoles(
                    targetUid,
                    cloudUser.canSort,
                    cloudUser.canDeliver,
                    cloudUser.adminAccess,
                    !cloudUser.accountActive,
                  )
                },
                label = { Text(if (cloudUser.accountActive) "Aktywny" else "Wyłączony") },
              )
            }
          }
        }
      }
    }
  }
}
