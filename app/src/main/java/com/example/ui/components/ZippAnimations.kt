package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
 * Single-Animatable staggered GPU entrance (zero relayout, minimal latency).
 */
@Composable
fun ZippEntrance(
  delayMs: Int = 0,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val reduced = LocalReducedMotion.current
  val cappedDelay = delayMs.coerceIn(0, 60)
  val progress = remember { Animatable(if (reduced) 1f else 0f) }

  LaunchedEffect(reduced) {
    if (reduced) {
      progress.snapTo(1f)
    } else if (progress.value < 1f) {
      if (cappedDelay > 0) delay(cappedDelay.toLong())
      progress.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
      )
    }
  }

  Box(
    modifier = modifier.graphicsLayer {
      val p = progress.value
      alpha = p.coerceIn(0f, 1f)
      translationY = (1f - p) * 18f
      val s = 0.985f + 0.015f * p
      scaleX = s
      scaleY = s
    }
  ) {
    content()
  }
}

/**
 * Smooth vertical expand/collapse reveal for validation alerts and dynamic panels.
 */
@Composable
fun ZippAnimatedReveal(
  visible: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val reduced = LocalReducedMotion.current
  AnimatedVisibility(
    visible = visible,
    modifier = modifier,
    enter =
      if (reduced) fadeIn(tween(0))
      else fadeIn(tween(170)) + expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)),
    exit =
      if (reduced) fadeOut(tween(0))
      else fadeOut(tween(120)) + shrinkVertically(tween(150)),
  ) {
    content()
  }
}

/**
 * Subtle GPU shimmer highlight bar for active/in-transit spotlight elements.
 */
@Composable
fun ZippShimmerBar(
  color: Color = ZippOrange,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  if (reduced) {
    Box(modifier = modifier.fillMaxWidth().height(3.dp).background(color.copy(alpha = 0.7f)))
    return
  }
  val transition = rememberInfiniteTransition(label = "shimmerBar")
  val shift by transition.animateFloat(
    initialValue = -0.4f,
    targetValue = 1.4f,
    animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Restart),
    label = "shimmerShift",
  )
  Canvas(modifier = modifier.fillMaxWidth().height(3.dp)) {
    val w = size.width
    val startX = (shift - 0.35f) * w
    val endX = (shift + 0.35f) * w
    drawRect(
      brush = Brush.horizontalGradient(
        colors = listOf(
          color.copy(alpha = 0.16f),
          color.copy(alpha = 0.92f),
          color.copy(alpha = 0.16f),
        ),
        startX = startX,
        endX = endX,
      )
    )
  }
}

/**
 * Springy press-scale feedback modifier using graphicsLayer (120 FPS, zero relayout).
 */
fun Modifier.zippPressClickable(
  enabled: Boolean = true,
  pressedScale: Float = 0.968f,
  onClick: () -> Unit,
): Modifier = composed {
  val reduced = LocalReducedMotion.current
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed && !reduced) pressedScale else 1f,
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
 * Live indicator dot; set [animate] = false inside dense scrolling lists to save CPU/RAM.
 */
@Composable
fun PulsingStatusDot(
  color: Color,
  size: Dp = 8.dp,
  animate: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  if (reduced || !animate) {
    Box(modifier = modifier.size(size).background(color, CircleShape))
    return
  }
  val transition = rememberInfiniteTransition(label = "statusPulse")
  val scale by transition.animateFloat(
    initialValue = 1f,
    targetValue = 1.95f,
    animationSpec = infiniteRepeatable(tween(1150, easing = FastOutSlowInEasing), RepeatMode.Restart),
    label = "pulseScale",
  )
  val alpha by transition.animateFloat(
    initialValue = 0.52f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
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
 * Animated Zipp logo mark with cached Path so onDraw allocates zero objects per frame.
 */
@Composable
fun AnimatedZippLogo(
  size: Dp = 92.dp,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  val zPath = remember { Path() }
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
    zPath.reset()
    zPath.moveTo(28f * k, 31f * k)
    zPath.lineTo(68f * k, 31f * k)
    zPath.lineTo(28f * k, 65f * k)
    zPath.lineTo(68f * k, 65f * k)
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
