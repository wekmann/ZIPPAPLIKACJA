package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ZippOrange
import kotlinx.coroutines.delay

/**
 * Branded courier launch splash shown while session initializes (replaces blank screen).
 */
@Composable
fun ZippLaunchSplash(modifier: Modifier = Modifier) {
  val reduced = LocalReducedMotion.current
  val entrance = remember { Animatable(if (reduced) 1f else 0f) }
  LaunchedEffect(reduced) {
    if (reduced) {
      entrance.snapTo(1f)
    } else {
      entrance.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
      )
    }
  }

  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
      modifier = Modifier.graphicsLayer {
        val p = entrance.value
        alpha = p.coerceIn(0f, 1f)
        scaleX = 0.88f + 0.12f * p
        scaleY = 0.88f + 0.12f * p
        translationY = (1f - p) * 20f
      },
    ) {
      AnimatedZippLogo(size = 84.dp)
      Text(
        text = "Zipp",
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
        color = MaterialTheme.colorScheme.onBackground,
      )
      ZippSlidingProgressTrack(
        color = ZippOrange,
        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
        modifier = Modifier.width(124.dp).height(4.dp),
      )
    }
  }
}

/**
 * Crisp horizontal indeterminate courier loading track (pure GPU Canvas, zero allocations).
 */
@Composable
fun ZippSlidingProgressTrack(
  color: Color = ZippOrange,
  trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
  modifier: Modifier = Modifier.fillMaxWidth().height(4.dp),
) {
  val reduced = LocalReducedMotion.current
  val pos =
    if (reduced) {
      0.5f
    } else {
      val transition = rememberInfiniteTransition(label = "slidingTrack")
      val animated by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "slidingTrackPos",
      )
      animated
    }

  Canvas(modifier = modifier.clip(RoundedCornerShape(999.dp))) {
    val w = size.width
    val h = size.height
    drawRoundRect(color = trackColor, cornerRadius = CornerRadius(h / 2f, h / 2f))
    val segW = if (reduced) w * 0.45f else w * 0.36f
    val startX = if (reduced) (w - segW) / 2f else pos * w
    drawRoundRect(
      color = color,
      topLeft = Offset(startX, 0f),
      size = Size(segW, h),
      cornerRadius = CornerRadius(h / 2f, h / 2f),
    )
  }
}

/**
 * Single-Animatable staggered GPU entrance (zero relayout, 120 FPS fluid deceleration).
 */
@Composable
fun ZippEntrance(
  delayMs: Int = 0,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val reduced = LocalReducedMotion.current
  val cappedDelay = delayMs.coerceIn(0, 220)
  val progress = remember { Animatable(if (reduced) 1f else 0f) }

  LaunchedEffect(reduced) {
    if (reduced) {
      progress.snapTo(1f)
    } else if (progress.value < 1f) {
      if (cappedDelay > 0) delay(cappedDelay.toLong())
      progress.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
      )
    }
  }

  Box(
    modifier = modifier.graphicsLayer {
      val p = progress.value
      alpha = p.coerceIn(0f, 1f)
      translationY = (1f - p) * 24f
      val s = 0.978f + 0.022f * p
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
      else fadeIn(tween(190)) + expandVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)),
    exit =
      if (reduced) fadeOut(tween(0))
      else fadeOut(tween(130)) + shrinkVertically(tween(160)),
  ) {
    content()
  }
}

/**
 * Neutral courier-grade rolling digit counter for live parcel statistics and totals.
 */
@Composable
fun ZippAnimatedCounter(
  count: Int,
  color: Color,
  fontSize: TextUnit,
  fontFamily: FontFamily? = null,
  fontWeight: FontWeight = FontWeight.Bold,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  AnimatedContent(
    targetState = count,
    transitionSpec = {
      if (reduced) {
        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
      } else {
        val dir = if (targetState >= initialState) 1 else -1
        (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { dir * it / 2 } + fadeIn(tween(180))) togetherWith
          (slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { -dir * it / 2 } + fadeOut(tween(140)))
      }
    },
    label = "animatedCounter",
    modifier = modifier,
  ) { target ->
    Text(
      text = "$target",
      fontFamily = fontFamily,
      fontWeight = fontWeight,
      fontSize = fontSize,
      color = color,
      maxLines = 1,
    )
  }
}

/**
 * Subtle neutral loading skeleton block for parcel cards during initial database sync.
 */
@Composable
fun ZippSkeletonBlock(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 6.dp,
) {
  val reduced = LocalReducedMotion.current
  val baseColor = MaterialTheme.colorScheme.surfaceVariant
  val highlightColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
  if (reduced) {
    Box(modifier = modifier.clip(RoundedCornerShape(cornerRadius)).background(baseColor))
    return
  }
  val transition = rememberInfiniteTransition(label = "skeletonSweep")
  val shift by transition.animateFloat(
    initialValue = -0.6f,
    targetValue = 1.6f,
    animationSpec = infiniteRepeatable(tween(1250, easing = FastOutSlowInEasing), RepeatMode.Restart),
    label = "skeletonShift",
  )
  Canvas(modifier = modifier.clip(RoundedCornerShape(cornerRadius))) {
    val w = size.width
    val brush = Brush.horizontalGradient(
      colors = listOf(baseColor, highlightColor, baseColor),
      startX = (shift - 0.45f) * w,
      endX = (shift + 0.45f) * w,
    )
    drawRect(brush = brush)
  }
}

/**
 * Authentic courier parcel skeleton placeholder shown while loading initial parcels.
 */
@Composable
fun ZippParcelSkeletonCard(modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 14.dp, end = 14.dp, bottom = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ZippSkeletonBlock(modifier = Modifier.width(5.dp).height(66.dp), cornerRadius = 999.dp)
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          ZippSkeletonBlock(modifier = Modifier.width(128.dp).height(12.dp), cornerRadius = 999.dp)
          ZippSkeletonBlock(modifier = Modifier.width(78.dp).height(22.dp), cornerRadius = 999.dp)
        }
        ZippSkeletonBlock(modifier = Modifier.fillMaxWidth(0.62f).height(16.dp), cornerRadius = 999.dp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          repeat(4) {
            ZippSkeletonBlock(modifier = Modifier.weight(1f).height(5.dp), cornerRadius = 999.dp)
          }
        }
      }
    }
  }
}

/**
 * Animated checkmark stroke draw-in for shipment confirmation banners.
 */
@Composable
fun ZippAnimatedCheckmark(
  color: Color,
  size: Dp = 32.dp,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  val progress = remember { Animatable(if (reduced) 1f else 0f) }
  val fullPath = remember { Path() }
  val drawPath = remember { Path() }
  val measure = remember { PathMeasure() }

  LaunchedEffect(reduced) {
    if (reduced) progress.snapTo(1f)
    else progress.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
  }

  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension
    val strokeW = s * 0.11f
    val circleSweep = (progress.value / 0.55f).coerceIn(0f, 1f) * 360f
    drawArc(
      color = color,
      startAngle = -90f,
      sweepAngle = circleSweep,
      useCenter = false,
      topLeft = Offset(strokeW / 2f, strokeW / 2f),
      size = Size(s - strokeW, s - strokeW),
      style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )

    val checkProgress = ((progress.value - 0.42f) / 0.58f).coerceIn(0f, 1f)
    if (checkProgress > 0f) {
      fullPath.reset()
      fullPath.moveTo(s * 0.28f, s * 0.52f)
      fullPath.lineTo(s * 0.44f, s * 0.68f)
      fullPath.lineTo(s * 0.74f, s * 0.36f)
      measure.setPath(fullPath, false)
      drawPath.reset()
      measure.getSegment(0f, measure.length * checkProgress, drawPath, true)
      drawPath(
        path = drawPath,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
    }
  }
}

/**
 * Subtle GPU highlight bar for active/in-transit spotlight elements.
 */
@Composable
fun ZippShimmerBar(
  color: Color = ZippOrange,
  modifier: Modifier = Modifier,
) {
  ZippSlidingProgressTrack(color = color, trackColor = color.copy(alpha = 0.16f), modifier = modifier.height(3.dp))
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
    targetValue = if (reduced) 0f else -5f,
    animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "logoBob",
  )
  val tickShift by transition.animateFloat(
    initialValue = 0f,
    targetValue = if (reduced) 0f else 4f,
    animationSpec = infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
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
      cornerRadius = CornerRadius(30f * k, 30f * k),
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
