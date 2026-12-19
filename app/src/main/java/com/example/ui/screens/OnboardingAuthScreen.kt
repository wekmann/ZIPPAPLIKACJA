package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.firebase.GoogleAuthHelper
import com.example.ui.components.AnimatedZippLogo
import com.example.ui.components.ZippEntrance
import com.example.ui.theme.ZippCream
import com.example.ui.theme.ZippInk
import com.example.ui.theme.ZippOrange
import com.example.ui.theme.ZippOrangeSoft
import com.google.firebase.auth.FirebaseUser

@Composable
fun OnboardingAuthScreen(
  onAuthSuccess: (FirebaseUser) -> Unit,
  onStaffLogin: (login: String, password: String, onDone: (String?) -> Unit) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var authTab by remember { mutableIntStateOf(0) } // 0 = Klient (Google), 1 = Pracownik / Admin
  var isAutoChecking by remember { mutableStateOf(true) }
  var isSigningIn by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  var staffLogin by remember { mutableStateOf("") }
  var staffPassword by remember { mutableStateOf("") }
  var isStaffBusy by remember { mutableStateOf(false) }
  var staffError by remember { mutableStateOf<String?>(null) }

  // Automatic silent Google sign-in attempt on first entry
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
            colors = listOf(ZippInk, Color(0xFF1A2234), ZippCream),
            startY = 0f,
            endY = 1200f,
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      ZippEntrance(delayMs = 0) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          AnimatedZippLogo(size = 86.dp)
          Spacer(Modifier.height(14.dp))
          Text(
            text = "Zipp",
            style = MaterialTheme.typography.displayLarge,
            fontSize = 42.sp,
            color = Color.White,
          )
          Text(
            text = "Przesyłki z prędkością miasta",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.8f),
          )
        }
      }

      Spacer(Modifier.height(22.dp))

      ZippEntrance(delayMs = 120) {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 500.dp),
          shape = RoundedCornerShape(26.dp),
          color = Color.White,
          shadowElevation = 10.dp,
          border = BorderStroke(1.dp, Color(0xFFE3DFD5)),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Image(
              painter = painterResource(R.drawable.zipp_hero_logistics),
              contentDescription = stringResource(R.string.cd_hero_banner),
              modifier = Modifier.fillMaxWidth().height(138.dp).clip(RoundedCornerShape(16.dp)),
              contentScale = ContentScale.Crop,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = authTab == 0,
                onClick = {
                  authTab = 0
                  staffError = null
                },
                label = { Text("Klient (Google)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.weight(1f).testTag("auth_tab_customer"),
              )
              FilterChip(
                selected = authTab == 1,
                onClick = {
                  authTab = 1
                  errorText = null
                },
                label = { Text("Pracownik / Admin", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.weight(1f).testTag("auth_tab_staff"),
              )
            }

            if (authTab == 0) {
              Text(
                text = "Szybkie konto przy pierwszym wejściu",
                style = MaterialTheme.typography.headlineMedium,
                color = ZippInk,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "Zaloguj się jednym kliknięciem przez Google — Twoje konto i profil w Zipp zostaną utworzone automatycznie.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF4A5565),
                textAlign = TextAlign.Center,
              )

              Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FeatureBullet(Icons.Outlined.QrCode2, "Etykiety PDF lub cyfrowy kod na paczkę (Zipp naklei etykietę)")
                FeatureBullet(Icons.Outlined.LocalShipping, "Śledzenie przesyłek oraz 72 godz. na odbiór z automatu")
                FeatureBullet(Icons.Outlined.CloudSync, "Synchronizacja konta i przesyłek w chmurze")
              }

              if (errorText != null) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color(0xFFFEF3F2),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB42318),
                    modifier = Modifier.padding(10.dp),
                  )
                }
              }

              Button(
                enabled = !isSigningIn,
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
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ZippOrange),
                modifier = Modifier.fillMaxWidth().height(56.dp).testTag("onboarding_google_signin_button"),
              ) {
                if (isSigningIn || isAutoChecking) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                  )
                  Spacer(Modifier.width(10.dp))
                  Text(
                    if (isAutoChecking) "Sprawdzanie konta Google..." else "Logowanie...",
                    fontWeight = FontWeight.Bold,
                  )
                } else {
                  Icon(Icons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                  Spacer(Modifier.width(10.dp))
                  Text("Kontynuuj z Google", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = Color(0xFF067647), modifier = Modifier.size(15.dp))
                Text(
                  "Bezpieczne logowanie Google · bez zapamiętywania haseł",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF667085),
                )
              }
              Text(
                "Chcesz logować się też innym mailem (kod OTP)? Wymaga to włączenia dostawcy Email Link / serwera SMTP w konsoli Firebase.",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF98A2B3),
                textAlign = TextAlign.Center,
              )
            } else {
              Text(
                text = "Panel pracowników i administratorów",
                style = MaterialTheme.typography.headlineMedium,
                color = ZippInk,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "Logowanie nazwą użytkownika i hasłem prowadzi wyłącznie do panelu sortowni, kuriera lub administratora.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF4A5565),
                textAlign = TextAlign.Center,
              )

              OutlinedTextField(
                value = staffLogin,
                onValueChange = { staffLogin = it },
                label = { Text("Nazwa użytkownika lub e-mail") },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("staff_login_input"),
              )
              OutlinedTextField(
                value = staffPassword,
                onValueChange = { staffPassword = it },
                label = { Text("Hasło") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("staff_password_input"),
              )

              if (staffError != null) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color(0xFFFEF3F2),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = staffError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB42318),
                    modifier = Modifier.padding(10.dp),
                  )
                }
              }

              Button(
                enabled = !isStaffBusy,
                onClick = {
                  staffError = null
                  isStaffBusy = true
                  onStaffLogin(staffLogin.trim(), staffPassword) { err ->
                    isStaffBusy = false
                    if (err != null) staffError = err
                  }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ZippInk),
                modifier = Modifier.fillMaxWidth().height(56.dp).testTag("staff_login_button"),
              ) {
                if (isStaffBusy) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                  )
                  Spacer(Modifier.width(10.dp))
                  Text("Weryfikacja...", fontWeight = FontWeight.Bold)
                } else {
                  Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(20.dp))
                  Spacer(Modifier.width(8.dp))
                  Text("Zaloguj do panelu", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
              }

              Text(
                "Konta pracowników sortowni, kurierów i administratorów tworzy Administrator w Panelu Admina.",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF667085),
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FeatureBullet(icon: ImageVector, text: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier = Modifier.size(32.dp).background(ZippOrangeSoft, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, tint = ZippOrange, modifier = Modifier.size(18.dp))
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = ZippInk, modifier = Modifier.weight(1f))
  }
}
