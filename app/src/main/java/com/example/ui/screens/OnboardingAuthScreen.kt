package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.auth.EmailOtpClient
import com.example.data.auth.UnavailableEmailOtpClient
import com.example.data.firebase.GoogleAuthHelper
import com.example.ui.components.AnimatedZippLogo
import com.example.ui.components.ZippAnimatedReveal
import com.example.ui.components.ZippEntrance
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters
import com.google.firebase.auth.FirebaseUser

private val AuthDarkBg = Color(0xFF0A0D12)
private val AuthCardBorder = Color(0xFF2B3240)
private val AuthHintColor = Color(0xFF98A2B3)

@Composable
fun OnboardingAuthScreen(
  onAuthSuccess: (FirebaseUser) -> Unit,
  modifier: Modifier = Modifier,
  emailOtpClient: EmailOtpClient = UnavailableEmailOtpClient,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var isAutoChecking by remember { mutableStateOf(true) }
  var isSigningIn by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var sha1Copied by remember { mutableStateOf(false) }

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
          AnimatedZippLogo(size = 76.dp)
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
            color = AuthHintColor,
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
        Button(
          enabled = !isSigningIn,
          onClick = {
            errorText = null
            sha1Copied = false
            isAutoChecking = false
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
              disabledContainerColor = Color.White.copy(alpha = 0.72f),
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
              if (isAutoChecking) "Sprawdzanie sesji..." else "Logowanie przez Google...",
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

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            Icons.Outlined.CloudDone,
            contentDescription = null,
            tint = Color(0xFF6CE9A6),
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Logowanie i rejestracja Google · pełna synchronizacja",
            style = MaterialTheme.typography.bodySmall,
            color = AuthHintColor,
          )
        }

        ZippAnimatedReveal(visible = errorText != null) {
          val msg = errorText.orEmpty()
          val showCopySha1 = msg.contains("SHA-1", ignoreCase = true)
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF3A1615),
            border = BorderStroke(1.dp, Color(0xFF7A271A)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFECDCA),
              )
              if (showCopySha1) {
                OutlinedButton(
                  onClick = {
                    val sha1 = GoogleAuthHelper.currentSigningSha1(context)
                    ZippFormatters.copyToClipboard(context, "Zipp APK SHA-1", sha1)
                    sha1Copied = true
                  },
                  shape = RoundedCornerShape(999.dp),
                  border = BorderStroke(1.dp, Color(0xFFFDA29B)),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFECDCA)),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("onboarding_copy_sha1_button"),
                ) {
                  Text(if (sha1Copied) "Skopiowano SHA-1" else "Kopiuj SHA-1")
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          HorizontalDivider(modifier = Modifier.weight(1f), color = AuthCardBorder)
          Text(
            text = "lub inny e-mail",
            style = MaterialTheme.typography.bodySmall,
            color = AuthHintColor,
          )
          HorizontalDivider(modifier = Modifier.weight(1f), color = AuthCardBorder)
        }

        EmailAuthCard(
          emailOtpClient = emailOtpClient,
          enabled = !isSigningIn,
          onClearExternalError = { errorText = null },
        )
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
