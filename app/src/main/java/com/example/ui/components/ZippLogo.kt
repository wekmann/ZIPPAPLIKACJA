package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.ZippInk
import com.example.ui.theme.ZippOrange

enum class ZippLogoVariant {
  PRIMARY,
  INVERTED,
  MONO,
}

@Composable
fun ZippLogoMark(
  modifier: Modifier = Modifier,
  size: Dp = 36.dp,
  variant: ZippLogoVariant = ZippLogoVariant.PRIMARY,
) {
  val bg =
    when (variant) {
      ZippLogoVariant.PRIMARY -> ZippOrange
      ZippLogoVariant.INVERTED -> ZippInk
      ZippLogoVariant.MONO -> Color(0xFF111111)
    }
  val fg =
    when (variant) {
      ZippLogoVariant.PRIMARY -> Color.White
      ZippLogoVariant.INVERTED -> ZippOrange
      ZippLogoVariant.MONO -> Color.White
    }

  Canvas(
    modifier = modifier.size(size).semantics { contentDescription = "Logo Zipp" }
  ) {
    val s = this.size.minDimension
    val k = s / 96f
    drawRoundRect(
      color = bg,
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
      color = fg,
      style = Stroke(width = 10f * k, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawLine(
      color = fg,
      start = Offset(14f * k, 31f * k),
      end = Offset(17f * k, 31f * k),
      strokeWidth = 6f * k,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = fg,
      start = Offset(14f * k, 65f * k),
      end = Offset(17f * k, 65f * k),
      strokeWidth = 6f * k,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
fun ZippWordmark(
  modifier: Modifier = Modifier,
  markSize: Dp = 32.dp,
  textSize: TextUnit = 24.sp,
  variant: ZippLogoVariant = ZippLogoVariant.PRIMARY,
  wordColor: Color = MaterialTheme.colorScheme.onBackground,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ZippLogoMark(size = markSize, variant = variant)
    Text(
      text = "Zipp",
      fontFamily = SpaceGrotesk,
      fontWeight = FontWeight.Bold,
      fontSize = textSize,
      letterSpacing = (-1.1).sp,
      color = wordColor,
      maxLines = 1,
    )
  }
}
