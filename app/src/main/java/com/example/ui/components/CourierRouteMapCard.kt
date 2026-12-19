package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ZippCreamDeep
import com.example.ui.theme.ZippInk
import com.example.ui.theme.ZippOrange
import com.example.util.OptimizedStop
import com.example.util.RoutePlan

@Composable
fun CourierRouteMapCard(
  plan: RoutePlan,
  gpsStatusLabel: String,
  onRequestGps: () -> Unit,
  onNavigateStop: (OptimizedStop) -> Unit,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Mapa zoptymalizowanej trasy", style = MaterialTheme.typography.titleMedium)
          Text(
            "$gpsStatusLabel · ${plan.stops.size} przystanki · ${plan.totalDistanceKm} km · ok. ${plan.totalEtaMinutes} min",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        OutlinedButton(
          onClick = onRequestGps,
          modifier = Modifier.testTag("courier_refresh_gps_button"),
        ) {
          Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
        }
      }

      val labelLayouts =
        androidx.compose.runtime.remember(plan.stops, textMeasurer) {
          plan.stops.map { stop ->
            textMeasurer.measure(
              text = "${stop.order}",
              style = TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            )
          }
        }

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(220.dp)
            .background(ZippCreamDeep, RoundedCornerShape(14.dp)),
      ) {
        Canvas(modifier = Modifier.matchParentSize()) {
          val w = size.width
          val h = size.height
          val pad = 42f

          val gridColor = Color.Black.copy(alpha = 0.06f)
          for (i in 1..4) {
            drawLine(gridColor, Offset(0f, h * i / 5f), Offset(w, h * i / 5f), 1.5f)
            drawLine(gridColor, Offset(w * i / 5f, 0f), Offset(w * i / 5f, h), 1.5f)
          }

          val lats = listOf(plan.startLat) + plan.stops.map { it.shipment.recipientLat }
          val lngs = listOf(plan.startLng) + plan.stops.map { it.shipment.recipientLng }
          val minLat = (lats.minOrNull() ?: 50.0) - 0.008
          val maxLat = (lats.maxOrNull() ?: 50.1) + 0.008
          val minLng = (lngs.minOrNull() ?: 19.9) - 0.01
          val maxLng = (lngs.maxOrNull() ?: 20.0) + 0.01
          val spanLat = (maxLat - minLat).coerceAtLeast(0.01)
          val spanLng = (maxLng - minLng).coerceAtLeast(0.01)

          fun toScreen(lat: Double, lng: Double): Offset {
            val nx = ((lng - minLng) / spanLng).toFloat()
            val ny = 1f - ((lat - minLat) / spanLat).toFloat()
            return Offset(pad + nx * (w - pad * 2), pad + ny * (h - pad * 2))
          }

          val startPt = toScreen(plan.startLat, plan.startLng)
          val stopPts = plan.stops.map { toScreen(it.shipment.recipientLat, it.shipment.recipientLng) }

          if (stopPts.isNotEmpty()) {
            val path = Path().apply {
              moveTo(startPt.x, startPt.y)
              stopPts.forEach { lineTo(it.x, it.y) }
            }
            drawPath(
              path = path,
              color = ZippOrange,
              style = Stroke(
                width = 6f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f)),
              ),
            )
          }

          plan.stops.forEachIndexed { i, _ ->
            val pt = stopPts[i]
            drawCircle(color = ZippInk, radius = 19f, center = pt)
            drawCircle(color = Color.White, radius = 15f, center = pt)
            drawCircle(color = ZippOrange, radius = 13f, center = pt)
            val txt = labelLayouts[i]
            drawText(
              txt,
              topLeft = Offset(pt.x - txt.size.width / 2f, pt.y - txt.size.height / 2f),
            )
          }

          // Courier start / GPS pin
          drawCircle(color = ZippInk.copy(alpha = 0.2f), radius = 26f, center = startPt)
          drawCircle(color = ZippInk, radius = 13f, center = startPt)
          drawCircle(color = Color.White, radius = 5f, center = startPt)
        }

        // Legend chip
        Surface(
          modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
          shape = RoundedCornerShape(999.dp),
          color = Color.White.copy(alpha = 0.92f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(Modifier.size(8.dp).background(ZippInk, CircleShape))
            Text("Start / GPS", style = MaterialTheme.typography.labelSmall, color = ZippInk)
            Box(Modifier.size(8.dp).background(ZippOrange, CircleShape))
            Text("Kolejność przystanków", style = MaterialTheme.typography.labelSmall, color = ZippInk)
          }
        }
      }

      if (plan.stops.isNotEmpty()) {
        val next = plan.stops.first()
        Button(
          onClick = { onNavigateStop(next) },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("courier_start_navigation_button"),
        ) {
          Icon(Icons.Outlined.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
          Text(
            "  Nawiguj do #1: ${next.shipment.recipientStreet} (${next.distanceFromPrevKm} km)",
            maxLines = 1,
          )
        }
      }
    }
  }
}
