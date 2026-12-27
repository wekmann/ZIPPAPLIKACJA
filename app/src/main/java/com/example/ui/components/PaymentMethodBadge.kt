package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentMethod
import com.example.ui.theme.PayCardMasterOrange
import com.example.ui.theme.PayCardMasterRed
import com.example.ui.theme.PayCardVisaBlue
import com.example.ui.theme.PayP24Red
import com.example.ui.theme.PayPalBlue
import com.example.ui.theme.PayPalDarkBlue
import com.example.ui.theme.PayPoGreen
import com.example.ui.theme.PayPscBlue
import com.example.ui.theme.PayRevolutInk
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.ZippInk

/**
 * Lightweight Compose-drawn payment brand marks (zero bitmap memory overhead).
 */
@Composable
fun PaymentMethodBadge(
  method: PaymentMethod,
  modifier: Modifier = Modifier,
) {
  when (method) {
    PaymentMethod.BLIK ->
      Surface(
        modifier = modifier.width(44.dp).height(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0A0A0A),
        border = BorderStroke(1.dp, Color(0xFF2D3440)),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            "blik",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp,
          )
        }
      }

    PaymentMethod.GOOGLE_PAY ->
      Surface(
        modifier = modifier.width(44.dp).height(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFD0D5DD)),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.padding(horizontal = 4.dp),
        ) {
          GoogleMiniG(modifier = Modifier.size(12.dp))
          Text(
            "Pay",
            color = Color(0xFF3C4043),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 2.dp),
          )
        }
      }

    PaymentMethod.PAYPAL ->
      Surface(
        modifier = modifier.width(44.dp).height(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF4F8FF),
        border = BorderStroke(1.dp, PayPalBlue.copy(alpha = 0.35f)),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Text("P", color = PayPalDarkBlue, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontSize = 13.sp)
          Text("P", color = PayPalBlue, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontSize = 13.sp)
        }
      }

    PaymentMethod.CARD ->
      Surface(
        modifier = modifier.width(44.dp).height(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFD0D5DD)),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Canvas(modifier = Modifier.width(26.dp).height(16.dp)) {
            val r = size.height / 2f - 1f
            drawCircle(color = PayCardMasterRed, radius = r, center = Offset(size.width * 0.38f, size.height / 2f))
            drawCircle(color = PayCardMasterOrange.copy(alpha = 0.9f), radius = r, center = Offset(size.width * 0.62f, size.height / 2f))
          }
          Text(
            "VISA",
            color = PayCardVisaBlue,
            fontSize = 6.5.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp),
          )
        }
      }

    PaymentMethod.REVOLUT_PAY ->
      Surface(
        modifier = modifier.width(44.dp).height(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = ZippInk,
        border = BorderStroke(1.dp, PayRevolutInk.copy(alpha = 0.5f)),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text("R", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
        }
      }

    PaymentMethod.TRANSFER_P24 ->
      Surface(
        modifier = modifier.width(44.dp).height(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = PayP24Red,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(Icons.Outlined.AccountBalance, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
          Text("24", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 2.dp))
        }
      }

    PaymentMethod.PAYPO ->
      Surface(
        modifier = modifier.width(44.dp).height(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = PayPoGreen,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text("PayPo", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
        }
      }

    PaymentMethod.PSC ->
      Surface(
        modifier = modifier.width(44.dp).height(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = PayPscBlue,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text("PSC", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        }
      }

    PaymentMethod.CASH_COD ->
      Surface(
        modifier = modifier.width(44.dp).height(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = StatusSuccess,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.Outlined.Payments, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
      }
  }
}

@Composable
private fun GoogleMiniG(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val stroke = size.minDimension * 0.22f
    val arcSize = Size(size.width - stroke, size.height - stroke)
    val topLeft = Offset(stroke / 2f, stroke / 2f)
    drawArc(Color(0xFF4285F4), -35f, 80f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
    drawArc(Color(0xFF34A853), 45f, 95f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
    drawArc(Color(0xFFFBBC05), 140f, 80f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
    drawArc(Color(0xFFEA4335), 220f, 105f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
    drawLine(
      color = Color(0xFF4285F4),
      start = Offset(size.width * 0.52f, size.height * 0.5f),
      end = Offset(size.width - stroke * 0.2f, size.height * 0.5f),
      strokeWidth = stroke,
      cap = StrokeCap.Butt,
    )
  }
}
