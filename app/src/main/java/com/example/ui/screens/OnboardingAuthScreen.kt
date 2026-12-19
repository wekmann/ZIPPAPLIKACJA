package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.firebase.GoogleAuthHelper
import com.example.data.local.SessionPreferences
import com.example.data.local.ZippDatabase
import com.example.data.model.UserRole
import com.example.data.repository.ZippRepository
import com.example.ui.components.AnimatedZippLogo
import com.example.ui.components.ZippAnimatedReveal
import com.example.ui.components.ZippEntrance
import com.example.ui.theme.ZippOrange
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

private val AuthDarkBg = Color(0xFF0A0D12)
private val AuthCardBorder = Color(0xFF2B3240)
private val AuthHintColor = Color(0xFF8B93A3)

@Composable
fun OnboardingAuthScreen(
  onAuthSuccess: (FirebaseUser) -> Unit,
  onEmailAuthenticated: (email: String) -> Unit,
  onOpenStaffPortal: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val repository =
    remember(context) {
      ZippRepository(
        context = context.applicationContext,
        db = ZippDatabase.getInstance(context.applicationContext),
        sessionPrefs = SessionPreferences(context.applicationContext),
      )
    }

  var isAutoChecking by remember { mutableStateOf(true) }
  var isSigningIn by remember { mutableStateOf(false) }
  var isEmailBusy by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  // Non-Google Email auth mode: false = Zaloguj się, true = Załóż konto
  var isRegisterMode by remember { mutableStateOf(false) }
  var fullNameInput by remember { mutableStateOf("") }
  var emailInput by remember { mutableStateOf("") }
  var passwordInput by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    GoogleAuthHelper.attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      scope = scope,
      onAuthSuccess = { user ->
        isAutoChecking = false
        onAuthSuccess(user)
      },
      onUnauthenticated = {
        isAutoChecking = false
      },
    )
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(Color(0xFF141821), AuthDarkBg, Color(0xFF06080B))
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      ZippEntrance(delayMs = 0) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          AnimatedZippLogo(size = 74.dp)
          Spacer(Modifier.height(12.dp))
          Text(
            text = "Zipp",
            style = MaterialTheme.typography.displayLarge,
            fontSize = 38.sp,
            color = Color.White,
          )
          Text(
            text = "Przesyłki z prędkością miasta",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF98A2B3),
          )
        }
      }

      Spacer(Modifier.height(28.dp))

      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Primary Google Sign-In pill
        Button(
          enabled = !isSigningIn && !isEmailBusy,
          onClick = {
            errorText = null
            isSigningIn = true
            GoogleAuthHelper.onGoogleSignInClicked(
              context = context,
              credentialManager = credentialManager,
              scope = scope,
              onAuthSuccess = { user ->
                isSigningIn = false
                onAuthSuccess(user)
              },
              onAuthError = { msg ->
                isSigningIn = false
                errorText = msg
              },
              onAuthCancelled = {
                isSigningIn = false
              },
            )
          },
          shape = RoundedCornerShape(999.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = Color.White,
              contentColor = Color(0xFF1F2329),
              disabledContainerColor = Color.White.copy(alpha = 0.7f),
            ),
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("onboarding_google_signin_button"),
        ) {
          if (isSigningIn || isAutoChecking) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = ZippOrange,
              strokeWidth = 2.4.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(
              if (isAutoChecking) "Sprawdzanie konta..." else "Logowanie...",
              fontWeight = FontWeight.SemiBold,
              fontSize = 15.sp,
            )
          } else {
            GoogleGLogo(modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(
              "Kontynuuj za pomocą Google",
              fontWeight = FontWeight.SemiBold,
              fontSize = 16.sp,
              color = Color(0xFF1F2329),
            )
          }
        }

        // Divider "lub"
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFF2B3240))
          Text(
            text = "lub inny e-mail",
            style = MaterialTheme.typography.bodySmall,
            color = AuthHintColor,
          )
          HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFF2B3240))
        }

        // Segmented toggle: Zaloguj się / Załóż konto
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xFF0E1218),
          border = BorderStroke(1.dp, AuthCardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(false to "Zaloguj się", true to "Załóż konto").forEach { (reg, label) ->
              val active = isRegisterMode == reg
              val pillBg by animateColorAsState(
                targetValue = if (active) ZippOrange else Color.Transparent,
                animationSpec = tween(170),
                label = "authModeBg",
              )
              Box(
                modifier =
                  Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(pillBg)
                    .clickable {
                      isRegisterMode = reg
                      errorText = null
                    }
                    .testTag(if (reg) "onboarding_mode_register" else "onboarding_mode_login"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = if (active) Color.White else AuthHintColor,
                )
              }
            }
          }
        }

        val textFieldColors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color(0xFF0E1218),
            unfocusedContainerColor = Color(0xFF0E1218),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = ZippOrange,
            unfocusedBorderColor = AuthCardBorder,
            cursorColor = ZippOrange,
          )

        ZippAnimatedReveal(visible = isRegisterMode) {
          OutlinedTextField(
            value = fullNameInput,
            onValueChange = {
              fullNameInput = it
              errorText = null
            },
            placeholder = { Text("Imię i nazwisko", color = AuthHintColor) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input"),
          )
        }

        OutlinedTextField(
          value = emailInput,
          onValueChange = {
            emailInput = it
            errorText = null
          },
          placeholder = { Text("Adres e-mail (np. wp.pl, onet.pl, o2.pl)", color = AuthHintColor) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          shape = RoundedCornerShape(12.dp),
          colors = textFieldColors,
          modifier = Modifier.fillMaxWidth().testTag("onboarding_email_input"),
        )

        OutlinedTextField(
          value = passwordInput,
          onValueChange = {
            passwordInput = it
            errorText = null
          },
          placeholder = {
            Text(
              if (isRegisterMode) "Hasło (min. 8 znaków)" else "Hasło",
              color = AuthHintColor,
            )
          },
          singleLine = true,
          visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
              Icon(
                if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (passwordVisible) "Ukryj hasło" else "Pokaż hasło",
                tint = AuthHintColor,
              )
            }
          },
          shape = RoundedCornerShape(12.dp),
          colors = textFieldColors,
          modifier = Modifier.fillMaxWidth().testTag("onboarding_password_input"),
        )

        ZippAnimatedReveal(visible = errorText != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF3A1615),
            border = BorderStroke(1.dp, Color(0xFF7A271A)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errorText.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFFECDCA),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
          }
        }

        Button(
          enabled = !isEmailBusy && !isSigningIn,
          onClick = {
            errorText = null
            isEmailBusy = true
            scope.launch {
              val res =
                if (isRegisterMode) {
                  repository.registerUser(
                    fullName = fullNameInput,
                    email = emailInput,
                    phone = "",
                    password = passwordInput,
                    requestedRole = UserRole.CUSTOMER,
                  )
                } else {
                  repository.loginWithEmailPassword(
                    emailInput = emailInput,
                    password = passwordInput,
                  )
                }
              isEmailBusy = false
              res
                .onSuccess { user -> onEmailAuthenticated(user.email) }
                .onFailure { err -> errorText = err.message ?: "Błąd autoryzacji e-mail." }
            }
          },
          shape = RoundedCornerShape(999.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = ZippOrange,
              contentColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("onboarding_email_next_button"),
        ) {
          if (isEmailBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = Color.White,
              strokeWidth = 2.4.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(if (isRegisterMode) "Tworzenie konta..." else "Logowanie...", fontWeight = FontWeight.Bold)
          } else {
            Text(
              if (isRegisterMode) "Załóż konto i przejdź dalej" else "Zaloguj się e-mailem",
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
            )
          }
        }

        Text(
          text = "Konto e-mail działa lokalnie na tym urządzeniu. Do synchronizacji paczek między telefonami zaloguj się przez Google.",
          style = MaterialTheme.typography.bodySmall,
          color = AuthHintColor,
          textAlign = TextAlign.Center,
        )

        OutlinedButton(
          onClick = onOpenStaffPortal,
          shape = RoundedCornerShape(999.dp),
          border = BorderStroke(1.dp, AuthCardBorder),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("onboarding_staff_portal_button"),
        ) {
          Icon(
            Icons.Outlined.AdminPanelSettings,
            contentDescription = null,
            tint = ZippOrange,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text("Panel Pracownika / Admina", fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}

@Composable
private fun GoogleGLogo(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val strokeW = size.minDimension * 0.2f
    val inset = strokeW / 2f
    val arcSize = Size(size.width - strokeW, size.height - strokeW)
    val topLeft = Offset(inset, inset)

    drawArc(
      color = Color(0xFF4285F4),
      startAngle = -10f,
      sweepAngle = 55f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Butt),
    )
    drawArc(
      color = Color(0xFF34A853),
      startAngle = 45f,
      sweepAngle = 100f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Butt),
    )
    drawArc(
      color = Color(0xFFFBBC05),
      startAngle = 145f,
      sweepAngle = 70f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Butt),
    )
    drawArc(
      color = Color(0xFFEA4335),
      startAngle = 215f,
      sweepAngle = 100f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Butt),
    )
    drawLine(
      color = Color(0xFF4285F4),
      start = Offset(size.width * 0.5f, size.height * 0.5f),
      end = Offset(size.width - inset * 0.4f, size.height * 0.5f),
      strokeWidth = strokeW * 0.9f,
    )
  }
}
