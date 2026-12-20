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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import com.example.ui.components.ZippAnimatedReveal
import com.example.ui.components.ZippLogoMark
import com.example.ui.theme.LocalZippColors
import com.example.ui.theme.ZippOrange
import com.example.util.ZippFormatters
import com.google.firebase.auth.FirebaseUser

@Composable
fun OnboardingAuthScreen(
  onAuthSuccess: (FirebaseUser) -> Unit,
  modifier: Modifier = Modifier,
  emailOtpClient: EmailOtpClient = UnavailableEmailOtpClient,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val palette = LocalZippColors.current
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

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    // Clean solid brand top bar (real courier app style, no dark sci-fi gradient)
    Surface(
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column {
        Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(ZippOrange))
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ZippLogoMark(size = 34.dp)
          Column {
            Text(
              text = "Zipp",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Kurier i automaty paczkowe",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
      }
    }

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .animateContentSize(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Zaloguj się do konta",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Nadawaj paczki, odbieraj przesyłki i sprawdzaj ich status w jednym miejscu.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(2.dp))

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
              shape = RoundedCornerShape(10.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                  contentColor = MaterialTheme.colorScheme.onSurface,
                  disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("onboarding_google_signin_button"),
            ) {
              if (isSigningIn || isAutoChecking) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = ZippOrange,
                  strokeWidth = 2.2.dp,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                  if (isAutoChecking) "Sprawdzanie sesji..." else "Logowanie przez Google...",
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 15.sp,
                )
              } else {
                GoogleGLogo(modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                  "Kontynuuj przez Google",
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 15.sp,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }

            Text(
              text = "Konto Google służy jednocześnie do logowania i szybkiej rejestracji.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ZippAnimatedReveal(visible = errorText != null) {
              val msg = errorText.orEmpty()
              val showCopySha1 = msg.contains("SHA-1", ignoreCase = true)
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = palette.dangerBg,
                border = BorderStroke(1.dp, palette.dangerFg.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.dangerFg,
                  )
                  if (showCopySha1) {
                    OutlinedButton(
                      onClick = {
                        val sha1 = GoogleAuthHelper.currentSigningSha1(context)
                        ZippFormatters.copyToClipboard(context, "Zipp APK SHA-1", sha1)
                        sha1Copied = true
                      },
                      shape = RoundedCornerShape(8.dp),
                      border = BorderStroke(1.dp, palette.dangerFg),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.dangerFg),
                      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("onboarding_copy_sha1_button"),
                    ) {
                      Text(if (sha1Copied) "Skopiowano SHA-1" else "Kopiuj SHA-1")
                    }
                  }
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
          Text(
            text = "lub inny adres e-mail",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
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
