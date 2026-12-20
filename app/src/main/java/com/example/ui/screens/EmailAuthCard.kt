package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.EmailOtpClient
import com.example.ui.components.ZippAnimatedReveal
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters
import kotlinx.coroutines.launch

private val EmailCardBg = Color(0xFF10151F)
private val EmailFieldBg = Color(0xFF0A0D12)
private val EmailCardBorder = Color(0xFF2B3240)
private val EmailHintColor = Color(0xFF98A2B3)

private const val MIN_PASSWORD_LENGTH = 8

enum class EmailAuthMode {
  LOGIN,
  REGISTER,
}

enum class EmailRegisterStep {
  ENTER_EMAIL,
  VERIFY_CODE,
  SET_PASSWORD,
}

@Composable
fun EmailAuthCard(
  emailOtpClient: EmailOtpClient,
  enabled: Boolean,
  onClearExternalError: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()

  var mode by remember { mutableStateOf(EmailAuthMode.LOGIN) }
  var regStep by remember { mutableStateOf(EmailRegisterStep.ENTER_EMAIL) }

  var emailInput by remember { mutableStateOf("") }
  var loginPassword by remember { mutableStateOf("") }
  var loginPasswordVisible by remember { mutableStateOf(false) }

  var otpCodeInput by remember { mutableStateOf("") }
  var regPassword by remember { mutableStateOf("") }
  var regPasswordConfirm by remember { mutableStateOf("") }
  var regPasswordVisible by remember { mutableStateOf(false) }
  var regConfirmVisible by remember { mutableStateOf(false) }

  var isBusy by remember { mutableStateOf(false) }
  var noticeText by remember { mutableStateOf<String?>(null) }
  var isSuccessNotice by remember { mutableStateOf(false) }

  fun clearNotice() {
    noticeText = null
    isSuccessNotice = false
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = EmailCardBg,
    border = BorderStroke(1.dp, EmailCardBorder),
    modifier =
      modifier
        .fillMaxWidth()
        .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Segmented Login / Register switcher
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(EmailFieldBg)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        ModeSegmentButton(
          label = "Zaloguj się",
          selected = mode == EmailAuthMode.LOGIN,
          enabled = enabled && !isBusy,
          onClick = {
            mode = EmailAuthMode.LOGIN
            clearNotice()
            onClearExternalError()
          },
          modifier = Modifier.weight(1f).testTag("email_auth_mode_login"),
        )
        ModeSegmentButton(
          label = "Rejestracja",
          selected = mode == EmailAuthMode.REGISTER,
          enabled = enabled && !isBusy,
          onClick = {
            mode = EmailAuthMode.REGISTER
            clearNotice()
            onClearExternalError()
          },
          modifier = Modifier.weight(1f).testTag("email_auth_mode_register"),
        )
      }

      if (mode == EmailAuthMode.LOGIN) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Outlined.Lock,
            contentDescription = null,
            tint = ZippOrange,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Logowanie adresem e-mail i hasłem",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
          )
        }

        OutlinedTextField(
          value = emailInput,
          onValueChange = {
            emailInput = it
            clearNotice()
          },
          placeholder = { Text("Adres e-mail", color = EmailHintColor) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          shape = RoundedCornerShape(12.dp),
          colors = authTextFieldColors(),
          modifier = Modifier.fillMaxWidth().testTag("onboarding_login_email_input"),
        )

        OutlinedTextField(
          value = loginPassword,
          onValueChange = {
            loginPassword = it
            clearNotice()
          },
          placeholder = { Text("Hasło", color = EmailHintColor) },
          singleLine = true,
          visualTransformation =
            if (loginPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(onClick = { loginPasswordVisible = !loginPasswordVisible }) {
              Icon(
                imageVector =
                  if (loginPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (loginPasswordVisible) "Ukryj hasło" else "Pokaż hasło",
                tint = EmailHintColor,
              )
            }
          },
          shape = RoundedCornerShape(12.dp),
          colors = authTextFieldColors(),
          modifier = Modifier.fillMaxWidth().testTag("onboarding_login_password_input"),
        )

        Button(
          enabled = enabled && !isBusy,
          onClick = {
            val clean = emailInput.trim().lowercase()
            if (!ZippFormatters.isValidEmail(clean)) {
              noticeText = "Podaj poprawny adres e-mail."
              isSuccessNotice = false
              return@Button
            }
            if (loginPassword.isBlank()) {
              noticeText = "Wpisz swoje hasło."
              isSuccessNotice = false
              return@Button
            }
            isBusy = true
            clearNotice()
            onClearExternalError()
            scope.launch {
              emailOtpClient
                .signInWithEmailPassword(clean, loginPassword)
                .onFailure { err ->
                  noticeText = err.message ?: "Logowanie e-mailem nie jest jeszcze aktywne."
                  isSuccessNotice = false
                }
              isBusy = false
            }
          },
          shape = RoundedCornerShape(999.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = ZippOrange,
              contentColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("onboarding_email_login_button"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              color = Color.White,
              strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text("Logowanie...", fontWeight = FontWeight.SemiBold)
          } else {
            Text("Zaloguj się e-mailem", fontWeight = FontWeight.SemiBold)
          }
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          TextButton(
            onClick = {
              mode = EmailAuthMode.REGISTER
              clearNotice()
            },
            modifier = Modifier.testTag("onboarding_switch_to_register"),
          ) {
            Text(
              text = "Nie masz konta? Zarejestruj się",
              style = MaterialTheme.typography.bodySmall,
              color = ZippOrange,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Outlined.MarkEmailRead,
            contentDescription = null,
            tint = ZippOrange,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Nowe konto e-mail",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
          )
        }

        RegistrationStepper(currentStep = regStep)

        when (regStep) {
          EmailRegisterStep.ENTER_EMAIL -> {
            Text(
              text = "Po wpisaniu adresu wyślemy kod 6-cyfrowy, a po jego potwierdzeniu ustawisz i potwierdzisz swoje hasło.",
              style = MaterialTheme.typography.bodySmall,
              color = EmailHintColor,
            )
            OutlinedTextField(
              value = emailInput,
              onValueChange = {
                emailInput = it
                clearNotice()
              },
              placeholder = { Text("Adres e-mail (np. wp.pl, onet.pl, o2.pl)", color = EmailHintColor) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              shape = RoundedCornerShape(12.dp),
              colors = authTextFieldColors(),
              modifier = Modifier.fillMaxWidth().testTag("onboarding_email_otp_input"),
            )
            OutlinedButton(
              enabled = enabled && !isBusy,
              onClick = {
                val clean = emailInput.trim().lowercase()
                if (!ZippFormatters.isValidEmail(clean)) {
                  noticeText = "Podaj poprawny adres e-mail."
                  isSuccessNotice = false
                  return@OutlinedButton
                }
                isBusy = true
                clearNotice()
                onClearExternalError()
                scope.launch {
                  emailOtpClient
                    .sendCode(clean)
                    .onSuccess {
                      emailInput = clean
                      otpCodeInput = ""
                      regStep = EmailRegisterStep.VERIFY_CODE
                      noticeText = "Kod 6-cyfrowy został wysłany na $clean."
                      isSuccessNotice = true
                    }
                    .onFailure { err ->
                      noticeText =
                        err.message ?: "Wysyłanie kodów na e-mail nie jest jeszcze skonfigurowane."
                      isSuccessNotice = false
                    }
                  isBusy = false
                }
              },
              shape = RoundedCornerShape(999.dp),
              border = BorderStroke(1.dp, EmailCardBorder),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("onboarding_send_otp_button"),
            ) {
              Text(if (isBusy) "Wysyłanie..." else "Wyślij kod weryfikacyjny")
            }
          }

          EmailRegisterStep.VERIFY_CODE -> {
            Text(
              text = "Wpisz 6-cyfrowy kod wysłany na ${emailInput.trim().lowercase()}.",
              style = MaterialTheme.typography.bodySmall,
              color = EmailHintColor,
            )
            OutlinedTextField(
              value = otpCodeInput,
              onValueChange = { raw ->
                otpCodeInput = raw.filter { it.isDigit() }.take(6)
                clearNotice()
              },
              placeholder = { Text("Kod 6-cyfrowy", color = EmailHintColor) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              shape = RoundedCornerShape(12.dp),
              colors = authTextFieldColors(),
              modifier = Modifier.fillMaxWidth().testTag("onboarding_otp_code_input"),
            )
            Button(
              enabled = enabled && !isBusy,
              onClick = {
                val cleanCode = otpCodeInput.trim()
                if (cleanCode.length != 6) {
                  noticeText = "Kod weryfikacyjny musi mieć dokładnie 6 cyfr."
                  isSuccessNotice = false
                  return@Button
                }
                isBusy = true
                clearNotice()
                scope.launch {
                  emailOtpClient
                    .verifyCode(emailInput.trim().lowercase(), cleanCode)
                    .onSuccess {
                      regPassword = ""
                      regPasswordConfirm = ""
                      regStep = EmailRegisterStep.SET_PASSWORD
                      noticeText = "E-mail potwierdzony. Teraz wymyśl i potwierdź hasło."
                      isSuccessNotice = true
                    }
                    .onFailure { err ->
                      noticeText = err.message ?: "Niepoprawny lub wygasły kod."
                      isSuccessNotice = false
                    }
                  isBusy = false
                }
              },
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("onboarding_verify_otp_button"),
            ) {
              Text(if (isBusy) "Sprawdzanie..." else "Potwierdź kod")
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
              TextButton(
                onClick = {
                  regStep = EmailRegisterStep.ENTER_EMAIL
                  otpCodeInput = ""
                  clearNotice()
                },
                modifier = Modifier.testTag("onboarding_change_email_button"),
              ) {
                Text("Zmień adres e-mail", color = EmailHintColor, style = MaterialTheme.typography.bodySmall)
              }
            }
          }

          EmailRegisterStep.SET_PASSWORD -> {
            Text(
              text = "Ustaw hasło do konta ${emailInput.trim().lowercase()} (minimum $MIN_PASSWORD_LENGTH znaków).",
              style = MaterialTheme.typography.bodySmall,
              color = EmailHintColor,
            )
            OutlinedTextField(
              value = regPassword,
              onValueChange = {
                regPassword = it
                clearNotice()
              },
              placeholder = { Text("Wymyśl hasło", color = EmailHintColor) },
              singleLine = true,
              visualTransformation =
                if (regPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              trailingIcon = {
                IconButton(onClick = { regPasswordVisible = !regPasswordVisible }) {
                  Icon(
                    imageVector =
                      if (regPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (regPasswordVisible) "Ukryj hasło" else "Pokaż hasło",
                    tint = EmailHintColor,
                  )
                }
              },
              shape = RoundedCornerShape(12.dp),
              colors = authTextFieldColors(),
              modifier = Modifier.fillMaxWidth().testTag("onboarding_reg_password_input"),
            )
            OutlinedTextField(
              value = regPasswordConfirm,
              onValueChange = {
                regPasswordConfirm = it
                clearNotice()
              },
              placeholder = { Text("Potwierdź hasło", color = EmailHintColor) },
              singleLine = true,
              visualTransformation =
                if (regConfirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              trailingIcon = {
                IconButton(onClick = { regConfirmVisible = !regConfirmVisible }) {
                  Icon(
                    imageVector =
                      if (regConfirmVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription =
                      if (regConfirmVisible) "Ukryj potwierdzenie hasła" else "Pokaż potwierdzenie hasła",
                    tint = EmailHintColor,
                  )
                }
              },
              isError = regPasswordConfirm.isNotEmpty() && regPasswordConfirm != regPassword,
              supportingText =
                if (regPasswordConfirm.isNotEmpty() && regPasswordConfirm != regPassword) {
                  { Text("Hasła nie są identyczne.", color = Color(0xFFFECDCA)) }
                } else {
                  null
                },
              shape = RoundedCornerShape(12.dp),
              colors = authTextFieldColors(),
              modifier = Modifier.fillMaxWidth().testTag("onboarding_reg_password_confirm_input"),
            )
            Button(
              enabled = enabled && !isBusy,
              onClick = {
                if (regPassword.length < MIN_PASSWORD_LENGTH) {
                  noticeText = "Hasło musi mieć co najmniej $MIN_PASSWORD_LENGTH znaków."
                  isSuccessNotice = false
                  return@Button
                }
                if (regPassword != regPasswordConfirm) {
                  noticeText = "Hasło i jego potwierdzenie muszą być identyczne."
                  isSuccessNotice = false
                  return@Button
                }
                isBusy = true
                clearNotice()
                scope.launch {
                  emailOtpClient
                    .completeRegistration(
                      email = emailInput.trim().lowercase(),
                      code = otpCodeInput.trim(),
                      password = regPassword,
                    )
                    .onSuccess {
                      mode = EmailAuthMode.LOGIN
                      regStep = EmailRegisterStep.ENTER_EMAIL
                      loginPassword = ""
                      otpCodeInput = ""
                      regPassword = ""
                      regPasswordConfirm = ""
                      noticeText = "Konto utworzone. Możesz się teraz zalogować."
                      isSuccessNotice = true
                    }
                    .onFailure { err ->
                      noticeText = err.message ?: "Nie udało się utworzyć konta."
                      isSuccessNotice = false
                    }
                  isBusy = false
                }
              },
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.buttonColors(containerColor = ZippOrange, contentColor = Color.White),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("onboarding_complete_reg_button"),
            ) {
              Text(if (isBusy) "Tworzenie konta..." else "Utwórz konto")
            }
          }
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          TextButton(
            onClick = {
              mode = EmailAuthMode.LOGIN
              clearNotice()
            },
            modifier = Modifier.testTag("onboarding_switch_to_login"),
          ) {
            Text(
              text = "Masz już konto? Zaloguj się",
              style = MaterialTheme.typography.bodySmall,
              color = ZippOrange,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      ZippAnimatedReveal(visible = noticeText != null) {
        val bg = if (isSuccessNotice) Color(0xFF0E2B1E) else Color(0xFF2D210B)
        val border = if (isSuccessNotice) Color(0xFF1F7A4D) else Color(0xFF93370D)
        val textCol = if (isSuccessNotice) Color(0xFFA6F4C5) else Color(0xFFFDE68A)
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = bg,
          border = BorderStroke(1.dp, border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = noticeText.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = textCol,
            textAlign = TextAlign.Start,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ModeSegmentButton(
  label: String,
  selected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .height(48.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(if (selected) ZippOrange else Color.Transparent)
        .clickable(enabled = enabled, onClick = onClick),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) Color.White else EmailHintColor,
      maxLines = 1,
    )
  }
}

@Composable
private fun RegistrationStepper(currentStep: EmailRegisterStep) {
  val steps =
    listOf(
      EmailRegisterStep.ENTER_EMAIL to "1. E-mail",
      EmailRegisterStep.VERIFY_CODE to "2. Kod",
      EmailRegisterStep.SET_PASSWORD to "3. Hasło",
    )
  val currentIdx = steps.indexOfFirst { it.first == currentStep }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    steps.forEachIndexed { idx, (_, title) ->
      val active = idx == currentIdx
      val done = idx < currentIdx
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Box(
          modifier =
            Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(
                when {
                  active -> ZippOrange
                  done -> Color(0xFF6CE9A6)
                  else -> EmailCardBorder
                }
              )
        )
        Spacer(Modifier.width(5.dp))
        Text(
          text = title,
          fontSize = 11.sp,
          fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
          color =
            when {
              active -> Color.White
              done -> Color(0xFF6CE9A6)
              else -> EmailHintColor
            },
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun authTextFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedContainerColor = EmailFieldBg,
    unfocusedContainerColor = EmailFieldBg,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = ZippOrange,
    unfocusedBorderColor = EmailCardBorder,
    errorBorderColor = Color(0xFFF04438),
    cursorColor = ZippOrange,
  )
