package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val ZippLightColorScheme = lightColorScheme(
  primary = ZippOrange,
  onPrimary = Color.White,
  primaryContainer = ZippOrangeSoft,
  onPrimaryContainer = ZippOrangeDark,
  secondary = ZippInk,
  onSecondary = Color.White,
  secondaryContainer = ZippCreamDeep,
  onSecondaryContainer = ZippInk,
  tertiary = StatusInfo,
  onTertiary = Color.White,
  background = ZippCream,
  onBackground = ZippInk,
  surface = ZippSurface,
  onSurface = ZippInk,
  surfaceVariant = ZippCreamDeep,
  onSurfaceVariant = ZippMuted,
  outline = ZippBorder,
  outlineVariant = ZippBorder,
  error = StatusDanger,
  onError = Color.White,
  errorContainer = StatusDangerBg,
  onErrorContainer = StatusDanger,
)

private val ZippDarkColorScheme = darkColorScheme(
  primary = ZippOrange,
  onPrimary = Color.White,
  primaryContainer = Color(0xFF3E1C0E),
  onPrimaryContainer = Color(0xFFFFCBB5),
  secondary = ZippDarkText,
  onSecondary = ZippInk,
  secondaryContainer = ZippDarkCard,
  onSecondaryContainer = ZippDarkText,
  tertiary = Color(0xFF7CB4FF),
  onTertiary = ZippInk,
  background = ZippDarkBg,
  onBackground = ZippDarkText,
  surface = ZippDarkSurface,
  onSurface = ZippDarkText,
  surfaceVariant = ZippDarkCard,
  onSurfaceVariant = ZippDarkMuted,
  outline = ZippDarkBorder,
  outlineVariant = ZippDarkBorder,
  error = Color(0xFFF97066),
  onError = ZippInk,
  errorContainer = Color(0xFF3B1513),
  onErrorContainer = Color(0xFFFECDCA),
)

data class ZippSemanticColors(
  val isDark: Boolean,
  val orangeFg: Color,
  val orangeBg: Color,
  val successFg: Color,
  val successBg: Color,
  val warningFg: Color,
  val warningBg: Color,
  val infoFg: Color,
  val infoBg: Color,
  val dangerFg: Color,
  val dangerBg: Color,
)

private val LightSemanticColors = ZippSemanticColors(
  isDark = false,
  orangeFg = ZippOrangeDark,
  orangeBg = ZippOrangeSoft,
  successFg = StatusSuccess,
  successBg = StatusSuccessBg,
  warningFg = StatusWarning,
  warningBg = StatusWarningBg,
  infoFg = StatusInfo,
  infoBg = StatusInfoBg,
  dangerFg = StatusDanger,
  dangerBg = StatusDangerBg,
)

private val DarkSemanticColors = ZippSemanticColors(
  isDark = true,
  orangeFg = ZippOrangeLight,
  orangeBg = ZippOrangeDarkBg,
  successFg = StatusSuccessDark,
  successBg = StatusSuccessDarkBg,
  warningFg = StatusWarningDark,
  warningBg = StatusWarningDarkBg,
  infoFg = StatusInfoDark,
  infoBg = StatusInfoDarkBg,
  dangerFg = StatusDangerDark,
  dangerBg = StatusDangerDarkBg,
)

val LocalZippColors = staticCompositionLocalOf { LightSemanticColors }
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun ZippTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val reducedMotion = remember(context) {
    try {
      val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      )
      scale == 0f
    } catch (_: Exception) {
      false
    }
  }
  val scheme = if (darkTheme) ZippDarkColorScheme else ZippLightColorScheme
  val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors
  CompositionLocalProvider(
    LocalReducedMotion provides reducedMotion,
    LocalZippColors provides semantic,
  ) {
    MaterialTheme(
      colorScheme = scheme,
      typography = ZippTypography,
      shapes = ZippShapes,
      content = content,
    )
  }
}
