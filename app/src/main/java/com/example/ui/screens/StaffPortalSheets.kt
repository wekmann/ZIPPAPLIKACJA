package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HubEntity
import com.example.data.local.UserEntity
import com.example.ui.components.AnimatedZippLogo
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.ZippOrange

@Composable
fun StaffAuthGateScreen(
  portalAdminClaimed: Boolean,
  pendingPasswordSetupUser: UserEntity?,
  busy: Boolean,
  authError: String?,
  onBootstrapAdmin: (fullName: String, login: String, password: String, confirm: String) -> Unit,
  onStaffLogin: (login: String, password: String) -> Unit,
  onCompleteFirstPassword: (password: String, confirm: String) -> Unit,
  onCancelPendingSetup: () -> Unit,
  onClearError: () -> Unit,
  onBack: () -> Unit,
) {
  val palette = LocalZippColors.current
  var showLoginInsteadOfSetup by remember(portalAdminClaimed) { mutableStateOf(portalAdminClaimed) }

  // First-time Admin fields
  var adminName by remember { mutableStateOf("Administrator Zipp") }
  var adminLogin by remember { mutableStateOf("admin") }
  var adminPass by remember { mutableStateOf("") }
  var adminPassConfirm by remember { mutableStateOf("") }
  var adminPassVisible by remember { mutableStateOf(false) }

  // Standard staff login fields
  var staffLogin by remember { mutableStateOf("") }
  var staffPassword by remember { mutableStateOf("") }
  var staffPassVisible by remember { mutableStateOf(false) }

  // Employee first password setup
  var newEmpPass by remember { mutableStateOf("") }
  var newEmpPassConfirm by remember { mutableStateOf("") }
  var newEmpVisible by remember { mutableStateOf(false) }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(
              MaterialTheme.colorScheme.background,
              MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            )
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 540.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("staff_auth_back_button"),
        ) {
          Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Wróć do aplikacji")
        }
        Spacer(Modifier.width(6.dp))
        Text("Strefa Pracownika i Admina", style = MaterialTheme.typography.titleLarge)
      }

      Spacer(Modifier.height(18.dp))

      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 500.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 3.dp,
      ) {
        Column(
          modifier = Modifier.padding(22.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            AnimatedZippLogo(size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  when {
                    pendingPasswordSetupUser != null -> "Ustaw swoje pierwsze hasło"
                    !portalAdminClaimed && !showLoginInsteadOfSetup -> "Pierwsze logowanie Administratora"
                    else -> "Logowanie personelu Zipp"
                  },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  when {
                    pendingPasswordSetupUser != null ->
                      "Konto ${pendingPasswordSetupUser.fullName} ma puste hasło początkowe."
                    !portalAdminClaimed && !showLoginInsteadOfSetup ->
                      "Admin ma obecnie puste hasło — ustaw własne hasło główne, aby aktywować panel."
                    else ->
                      "Zaloguj się jako Administrator, Kurier lub Pracownik sortowni."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          AnimatedVisibility(visible = !authError.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = palette.dangerBg,
              border = BorderStroke(1.dp, palette.dangerFg.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = authError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = palette.dangerFg,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          when {
            pendingPasswordSetupUser != null -> {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.orangeBg,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(Icons.Outlined.LockReset, contentDescription = null, tint = ZippOrange)
                  Column {
                    Text(pendingPasswordSetupUser.fullName, fontWeight = FontWeight.Bold)
                    Text(
                      "@${pendingPasswordSetupUser.username.ifBlank { pendingPasswordSetupUser.email }}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
              OutlinedTextField(
                value = newEmpPass,
                onValueChange = { newEmpPass = it; onClearError() },
                label = { Text("Nowe hasło (min. 6 znaków)") },
                singleLine = true,
                visualTransformation = if (newEmpVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                  IconButton(onClick = { newEmpVisible = !newEmpVisible }) {
                    Icon(
                      if (newEmpVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                      contentDescription = "Pokaż lub ukryj hasło",
                    )
                  }
                },
                modifier = Modifier.fillMaxWidth().testTag("staff_first_password_input"),
              )
              OutlinedTextField(
                value = newEmpPassConfirm,
                onValueChange = { newEmpPassConfirm = it; onClearError() },
                label = { Text("Powtórz hasło") },
                singleLine = true,
                visualTransformation = if (newEmpVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().testTag("staff_first_password_confirm"),
              )
              Button(
                enabled = !busy,
                onClick = { onCompleteFirstPassword(newEmpPass, newEmpPassConfirm) },
                colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("staff_first_password_submit"),
              ) {
                if (busy) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                  Spacer(Modifier.width(8.dp))
                }
                Text("Zapisz hasło i wejdź do panelu")
              }
              TextButton(
                onClick = onCancelPendingSetup,
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text("Wróć do logowania")
              }
            }

            !portalAdminClaimed && !showLoginInsteadOfSetup -> {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.orangeBg,
                border = BorderStroke(1.dp, ZippOrange.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = ZippOrange)
                  Text(
                    "Pierwsze uruchomienie: brak ustawionego hasła Admina. Po zapisaniu hasło stanie się wymagane dla każdego kolejnego wejścia.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }

              OutlinedTextField(
                value = adminName,
                onValueChange = { adminName = it; onClearError() },
                label = { Text("Nazwa Administratora") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_setup_name"),
              )
              OutlinedTextField(
                value = adminLogin,
                onValueChange = { adminLogin = it; onClearError() },
                label = { Text("Login Administratora") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_setup_login"),
              )
              OutlinedTextField(
                value = adminPass,
                onValueChange = { adminPass = it; onClearError() },
                label = { Text("Ustaw hasło Admina (min. 6 znaków)") },
                singleLine = true,
                visualTransformation = if (adminPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                  IconButton(onClick = { adminPassVisible = !adminPassVisible }) {
                    Icon(
                      if (adminPassVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                      contentDescription = "Pokaż lub ukryj hasło",
                    )
                  }
                },
                modifier = Modifier.fillMaxWidth().testTag("admin_setup_password"),
              )
              OutlinedTextField(
                value = adminPassConfirm,
                onValueChange = { adminPassConfirm = it; onClearError() },
                label = { Text("Potwierdź hasło Admina") },
                singleLine = true,
                visualTransformation = if (adminPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().testTag("admin_setup_password_confirm"),
              )
              Button(
                enabled = !busy,
                onClick = { onBootstrapAdmin(adminName, adminLogin, adminPass, adminPassConfirm) },
                colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("admin_setup_submit"),
              ) {
                if (busy) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                  Spacer(Modifier.width(8.dp))
                }
                Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ustaw hasło i otwórz panel Admina", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              TextButton(
                onClick = { showLoginInsteadOfSetup = true; onClearError() },
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text("Mam już konto pracownika — zaloguj się")
              }
            }

            else -> {
              OutlinedTextField(
                value = staffLogin,
                onValueChange = { staffLogin = it; onClearError() },
                label = { Text("Login lub e-mail pracownika / Admina") },
                placeholder = { Text("np. admin lub jan.kowalski") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("staff_login_input"),
              )
              OutlinedTextField(
                value = staffPassword,
                onValueChange = { staffPassword = it; onClearError() },
                label = { Text("Hasło (puste, jeśli ustawiasz pierwszy raz)") },
                singleLine = true,
                visualTransformation = if (staffPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                  IconButton(onClick = { staffPassVisible = !staffPassVisible }) {
                    Icon(
                      if (staffPassVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                      contentDescription = "Pokaż lub ukryj hasło",
                    )
                  }
                },
                modifier = Modifier.fillMaxWidth().testTag("staff_password_input"),
              )
              Button(
                enabled = !busy,
                onClick = { onStaffLogin(staffLogin, staffPassword) },
                colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("staff_login_submit"),
              ) {
                if (busy) {
                  CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                  Spacer(Modifier.width(8.dp))
                }
                Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Zaloguj do Strefy Pracownika", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              if (!portalAdminClaimed) {
                OutlinedButton(
                  onClick = { showLoginInsteadOfSetup = false; onClearError() },
                  modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                  Text("Pierwsze uruchomienie Admina (ustaw hasło)")
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateStaffAccountDialog(
  hubs: List<HubEntity>,
  busy: Boolean,
  onDismiss: () -> Unit,
  onCreate: (
    fullName: String,
    username: String,
    email: String,
    phone: String,
    initialPassword: String,
    canSort: Boolean,
    canDeliver: Boolean,
    makeAdmin: Boolean,
    hubId: Long?,
  ) -> Unit,
) {
  var fullName by remember { mutableStateOf("") }
  var username by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var leavePasswordBlank by remember { mutableStateOf(true) }
  var initialPassword by remember { mutableStateOf("") }
  var canSort by remember { mutableStateOf(true) }
  var canDeliver by remember { mutableStateOf(false) }
  var makeAdmin by remember { mutableStateOf(false) }
  var selectedHubId by remember { mutableStateOf<Long?>(hubs.firstOrNull()?.id) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Nowe konto pracownika / Admina") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it },
          label = { Text("Imię i nazwisko *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("create_staff_name"),
        )
        OutlinedTextField(
          value = username,
          onValueChange = { username = it },
          label = { Text("Login pracownika (np. m.nowak)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("create_staff_username"),
        )
        OutlinedTextField(
          value = email,
          onValueChange = { email = it },
          label = { Text("E-mail służbowy (opcjonalnie)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Telefon (opcjonalnie)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          modifier = Modifier.fillMaxWidth(),
        )

        Text("Uprawnienia konta (możesz łączyć role):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        RoleCheckRow("Pracownik sortowni", "Przyjmowanie, sortowanie, nadawanie statusów w oddziale", canSort) { canSort = it }
        RoleCheckRow("Kurier", "Doręczenia, wydania do doręczenia, kolejka offline", canDeliver) { canDeliver = it }
        RoleCheckRow("Administrator", "Pełny dostęp do bazy, usuwanie paczek, nadawanie ról i adminów", makeAdmin) { makeAdmin = it }

        if (hubs.isNotEmpty()) {
          Text("Przypisany oddział / sortownia:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            hubs.forEach { hub ->
              FilterChip(
                selected = selectedHubId == hub.id,
                onClick = { selectedHubId = if (selectedHubId == hub.id) null else hub.id },
                label = { Text("${hub.code} · ${hub.city}", maxLines = 1) },
              )
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Checkbox(checked = leavePasswordBlank, onCheckedChange = { leavePasswordBlank = it })
          Column(modifier = Modifier.weight(1f)) {
            Text("Puste hasło na start", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text("Pracownik ustawi własne hasło przy pierwszym logowaniu.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
        if (!leavePasswordBlank) {
          OutlinedTextField(
            value = initialPassword,
            onValueChange = { initialPassword = it },
            label = { Text("Hasło początkowe (min. 6 znaków)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    },
    confirmButton = {
      Button(
        enabled = !busy && fullName.isNotBlank() && (canSort || canDeliver || makeAdmin),
        colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
        onClick = {
          onCreate(
            fullName,
            username,
            email,
            phone,
            if (leavePasswordBlank) "" else initialPassword,
            canSort,
            canDeliver,
            makeAdmin,
            selectedHubId,
          )
        },
        modifier = Modifier.testTag("create_staff_confirm"),
      ) {
        Text("Utwórz konto")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Anuluj") }
    },
  )
}

@Composable
private fun RoleCheckRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Checkbox(checked = checked, onCheckedChange = onCheckedChange)
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

@Composable
fun CreateHubDialog(
  onDismiss: () -> Unit,
  onCreate: (code: String, name: String, city: String, address: String, regionCode: String) -> Unit,
) {
  var code by remember { mutableStateOf("") }
  var name by remember { mutableStateOf("") }
  var city by remember { mutableStateOf("") }
  var address by remember { mutableStateOf("") }
  var regionCode by remember { mutableStateOf("PL1") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Nowy oddział / sortownia Zipp") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Kod oddziału (np. WRO-01)") }, singleLine = true)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nazwa oddziału") }, singleLine = true)
        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Miasto") }, singleLine = true)
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Adres") }, singleLine = true)
        OutlinedTextField(value = regionCode, onValueChange = { regionCode = it }, label = { Text("Region (np. PL4)") }, singleLine = true)
      }
    },
    confirmButton = {
      Button(
        enabled = code.isNotBlank() && name.isNotBlank() && city.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
        onClick = { onCreate(code, name, city, address, regionCode) },
      ) {
        Text("Dodaj oddział")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Anuluj") }
    },
  )
}
