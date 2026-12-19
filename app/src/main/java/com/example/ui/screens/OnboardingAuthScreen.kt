package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.auth.EmailOtpClient
import com.example.data.auth.UnavailableEmailOtpClient
import com.example.data.firebase.GoogleAuthHelper
import com.example.ui.components.AnimatedZippLogo
import com.example.ui.components.ZippEntrance
import com.example.ui.theme.RobotoMono
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AuthDarkBg = Color(0xFF0A0D12)
private val AuthCardBorder = Color(0xFF2B3240)
private val AuthHintColor = Color(0xFF8B93A3)

@Composable
fun OnboardingAuthScreen(
  onAuthSuccess: (FirebaseUser) -> Unit,
  onEmailOtpVerified: (email: String) -> Unit,
  emailOtpClient: EmailOtpClient = UnavailableEmailOtpClient,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var isAutoChecking by remember { mutableStateOf(true) }
  var isSigningIn by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  // Email + 6-digit OTP step state (5-minute code lifetime)
  var step by remember { mutableIntStateOf(0) } // 0 = Main (Google + Email), 1 = 6-digit OTP code
  var emailInput by remember { mutableStateOf("") }
  var otpCode by remember { mutableStateOf("") }
  var otpExpiresAtMs by remember { mutableLongStateOf(0L) }
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var isEmailBusy by remember { mutableStateOf(false) }

  // Silent Google Sign-In attempt on first open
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

  // Countdown tick for the 5-minute OTP code screen
  LaunchedEffect(step, otpExpiresAtMs) {
    if (step == 1 && otpExpiresAtMs > 0L) {
      while (true) {
        nowMs = System.currentTimeMillis()
        if (nowMs >= otpExpiresAtMs) break
        delay(1_000L)
      }
    }
  }

  val remainingSeconds = ((otpExpiresAtMs - nowMs).coerceAtLeast(0L) / 1_000L).toInt()
  val mm = (remainingSeconds / 60).toString().padStart(2, '0')
  val ss = (remainingSeconds % 60).toString().padStart(2, '0')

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
          .padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      ZippEntrance(delayMs = 0) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          AnimatedZippLogo(size = 76.dp)
          Spacer(Modifier.height(14.dp))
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

      Spacer(Modifier.height(34.dp))

      AnimatedContent(
        targetState = step,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
        modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
        label = "authStepTransition",
      ) { currentStep ->
        if (currentStep == 0) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
          ) {
            // Pill-shaped Google Sign-In button matching reference design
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
              modifier = Modifier.fillMaxWidth().height(56.dp).testTag("onboarding_google_signin_button"),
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

            // Subtle "lub" divider matching reference screenshot
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFF2B3240))
              Text(
                text = "lub",
                style = MaterialTheme.typography.bodySmall,
                color = AuthHintColor,
              )
              HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFF2B3240))
            }

            // Own email input matching reference screenshot
            OutlinedTextField(
              value = emailInput,
              onValueChange = {
                emailInput = it
                errorText = null
              },
              placeholder = { Text("Adres e-mail", color = AuthHintColor) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              shape = RoundedCornerShape(12.dp),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedContainerColor = Color(0xFF0E1218),
                  unfocusedContainerColor = Color(0xFF0E1218),
                  focusedTextColor = Color.White,
                  unfocusedTextColor = Color.White,
                  focusedBorderColor = ZippOrange,
                  unfocusedBorderColor = AuthCardBorder,
                  cursorColor = ZippOrange,
                ),
              modifier = Modifier.fillMaxWidth().testTag("onboarding_email_input"),
            )

            if (errorText != null) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF3A1615),
                border = BorderStroke(1.dp, Color(0xFF7A271A)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = errorText!!,
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFFECDCA),
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
              }
            }

            Button(
              enabled = !isEmailBusy && !isSigningIn,
              onClick = {
                val clean = emailInput.trim()
                if (!ZippFormatters.isValidEmail(clean)) {
                  errorText = "Podaj poprawny adres e-mail."
                  return@Button
                }
                errorText = null
                isEmailBusy = true
                scope.launch {
                  emailOtpClient.sendCode(clean)
                    .onSuccess { challenge ->
                      isEmailBusy = false
                      otpExpiresAtMs = challenge.expiresAtMs
                      nowMs = System.currentTimeMillis()
                      otpCode = ""
                      step = 1
                    }
                    .onFailure { err ->
                      isEmailBusy = false
                      errorText = err.message ?: "Nie udało się wysłać kodu."
                    }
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
                Text("Wysyłanie...", fontWeight = FontWeight.Bold)
              } else {
                Text("Dalej", fontWeight = FontWeight.Bold, fontSize = 16.sp)
              }
            }
          }
        } else {
          // Step 2: 6-digit OTP verification code screen (5-minute validity)
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                onClick = {
                  step = 0
                  errorText = null
                },
                modifier = Modifier.testTag("otp_back_button"),
              ) {
                Icon(
                  Icons.AutoMirrored.Outlined.ArrowBack,
                  contentDescription = "Zmień adres e-mail",
                  tint = Color.White,
                )
              }
              Text(
                "Potwierdź adres e-mail",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
              )
            }

            Text(
              "Wpisz 6-cyfrowy kod wysłany na adres:\n${emailInput.trim()}",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFB4BCCB),
              textAlign = TextAlign.Center,
            )

            // 6-digit visual OTP boxes backed by a real numeric BasicTextField
            BasicTextField(
              value = otpCode,
              onValueChange = { raw ->
                val digits = raw.filter(Char::isDigit).take(6)
                otpCode = digits
                errorText = null
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              textStyle = TextStyle(color = Color.Transparent),
              decorationBox = {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                  repeat(6) { idx ->
                    val char = otpCode.getOrNull(idx)?.toString() ?: ""
                    val focused = idx == otpCode.length || (idx == 5 && otpCode.length == 6)
                    Box(
                      modifier =
                        Modifier
                          .weight(1f)
                          .height(58.dp)
                          .background(Color(0xFF0E1218), RoundedCornerShape(12.dp))
                          .border(
                            width = if (focused) 2.dp else 1.dp,
                            color = if (focused) ZippOrange else AuthCardBorder,
                            shape = RoundedCornerShape(12.dp),
                          ),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = char,
                        fontFamily = RobotoMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = Color.White,
                      )
                    }
                  }
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("otp_code_input"),
            )

            Text(
              text =
                if (remainingSeconds > 0) "Kod ważny jeszcze: $mm:$ss"
                else "Kod wygasł — wyślij nowy kod.",
              style = MaterialTheme.typography.labelLarge,
              color = if (remainingSeconds > 0) Color(0xFF98A2B3) else Color(0xFFF97066),
            )

            if (errorText != null) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF3A1615),
                border = BorderStroke(1.dp, Color(0xFF7A271A)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = errorText!!,
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFFECDCA),
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
              }
            }

            Button(
              enabled = !isEmailBusy && otpCode.length == 6 && remainingSeconds > 0,
              onClick = {
                errorText = null
                isEmailBusy = true
                scope.launch {
                  emailOtpClient.verifyCode(emailInput.trim(), otpCode)
                    .onSuccess {
                      isEmailBusy = false
                      onEmailOtpVerified(emailInput.trim())
                    }
                    .onFailure { err ->
                      isEmailBusy = false
                      errorText = err.message ?: "Nieprawidłowy lub wygasły kod."
                    }
                }
              },
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.buttonColors(containerColor = ZippOrange),
              modifier = Modifier.fillMaxWidth().height(54.dp).testTag("otp_verify_button"),
            ) {
              if (isEmailBusy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.4.dp)
              } else {
                Text("Dalej", fontWeight = FontWeight.Bold, fontSize = 16.sp)
              }
            }

            TextButton(
              enabled = !isEmailBusy && remainingSeconds == 0,
              onClick = {
                errorText = null
                isEmailBusy = true
                scope.launch {
                  emailOtpClient.sendCode(emailInput.trim())
                    .onSuccess { challenge ->
                      isEmailBusy = false
                      otpExpiresAtMs = challenge.expiresAtMs
                      nowMs = System.currentTimeMillis()
                      otpCode = ""
                    }
                    .onFailure { err ->
                      isEmailBusy = false
                      errorText = err.message ?: "Nie udało się wysłać nowego kodu."
                    }
                }
              },
              modifier = Modifier.testTag("otp_resend_button"),
            ) {
              Text(
                "Wyślij kod ponownie",
                color = if (remainingSeconds == 0) ZippOrange else AuthHintColor,
              )
            }
          }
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

    // Blue right-bottom segment + crossbar
    drawArc(
      color = Color(0xFF4285F4),
      startAngle = -10f,
      sweepAngle = 55f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Butt),
    )
    // Green bottom segment
    drawArc(
      color = Color(0xFF34A853),
      startAngle = 45f,
      sweepAngle = 100f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Butt),
    )
    // Yellow left segment
    drawArc(
      color = Color(0xFFFBBC05),
      startAngle = 145f,
      sweepAngle = 70f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Butt),
    )
    // Red top segment
    drawArc(
      color = Color(0xFFEA4335),
      startAngle = 215f,
      sweepAngle = 100f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Butt),
    )
    // Horizontal bar of "G"
    drawLine(
      color = Color(0xFF4285F4),
      start = Offset(size.width * 0.5f, size.height * 0.5f),
      end = Offset(size.width - inset * 0.4f, size.height * 0.5f),
      strokeWidth = strokeW * 0.9f,
    )
  }
}
