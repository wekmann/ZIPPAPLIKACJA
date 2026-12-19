package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ZippOrange
import kotlinx.coroutines.delay

/**
 * Hardware-accelerated staggered entrance animation using graphicsLayer (zero relayout jank).
 */
@Composable
fun ZippEntrance(
  delayMs: Int = 0,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val reduced = LocalReducedMotion.current
  var visible by remember { mutableStateOf(reduced) }
  LaunchedEffect(Unit) {
    if (!reduced) {
      if (delayMs > 0) delay(delayMs.toLong())
      visible = true
    }
  }
  val alpha by animateFloatAsState(
    targetValue = if (visible) 1f else 0f,
    animationSpec = tween(durationMillis = if (reduced) 0 else 280, easing = FastOutSlowInEasing),
    label = "entranceAlpha",
  )
  val offsetY by animateFloatAsState(
    targetValue = if (visible) 0f else 28f,
    animationSpec =
      if (reduced) tween(0)
      else spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
    label = "entranceOffsetY",
  )
  Box(
    modifier = modifier.graphicsLayer {
      this.alpha = alpha
      this.translationY = offsetY
    }
  ) {
    content()
  }
}

/**
 * Springy press-scale feedback modifier using graphicsLayer (smooth 60 FPS).
 */
fun Modifier.zippPressClickable(
  enabled: Boolean = true,
  onClick: () -> Unit,
): Modifier = composed {
  val reduced = LocalReducedMotion.current
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed && !reduced) 0.968f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "pressScale",
  )
  this
    .graphicsLayer {
      scaleX = scale
      scaleY = scale
    }
    .clickable(
      interactionSource = interactionSource,
      indication = androidx.compose.material3.ripple(),
      enabled = enabled,
      onClick = onClick,
    )
}

/**
 * Subtle pulsing live indicator dot for active shipment statuses.
 */
@Composable
fun PulsingStatusDot(
  color: Color,
  size: Dp = 8.dp,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  if (reduced) {
    Box(modifier = modifier.size(size).background(color, CircleShape))
    return
  }
  val transition = rememberInfiniteTransition(label = "statusPulse")
  val scale by transition.animateFloat(
    initialValue = 1f,
    targetValue = 1.9f,
    animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart),
    label = "pulseScale",
  )
  val alpha by transition.animateFloat(
    initialValue = 0.55f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
    label = "pulseAlpha",
  )

  Box(modifier = modifier.size(size * 2), contentAlignment = Alignment.Center) {
    Box(
      modifier =
        Modifier
          .size(size)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
          }
          .background(color, CircleShape)
    )
    Box(modifier = Modifier.size(size).background(color, CircleShape))
  }
}

/**
 * Animated Zipp logo mark for onboarding/launch screen with subtle breathing speed ticks.
 */
@Composable
fun AnimatedZippLogo(
  size: Dp = 92.dp,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  val transition = rememberInfiniteTransition(label = "logoMotion")
  val bob by transition.animateFloat(
    initialValue = 0f,
    targetValue = if (reduced) 0f else -6f,
    animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "logoBob",
  )
  val tickShift by transition.animateFloat(
    initialValue = 0f,
    targetValue = if (reduced) 0f else 4f,
    animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "tickShift",
  )

  Canvas(
    modifier =
      modifier
        .size(size)
        .graphicsLayer { translationY = bob }
  ) {
    val s = this.size.minDimension
    val k = s / 96f
    drawRoundRect(
      color = ZippOrange,
      cornerRadius = CornerRadius(24f * k, 24f * k),
    )
    val zPath =
      Path().apply {
        moveTo(28f * k, 31f * k)
        lineTo(68f * k, 31f * k)
        lineTo(28f * k, 65f * k)
        lineTo(68f * k, 65f * k)
      }
    drawPath(
      path = zPath,
      color = Color.White,
      style = Stroke(width = 10f * k, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawLine(
      color = Color.White,
      start = Offset((12f + tickShift) * k, 31f * k),
      end = Offset((17f + tickShift) * k, 31f * k),
      strokeWidth = 6f * k,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = Color.White,
      start = Offset((12f + tickShift) * k, 65f * k),
      end = Offset((17f + tickShift) * k, 65f * k),
      strokeWidth = 6f * k,
      cap = StrokeCap.Round,
    )
  }
}
