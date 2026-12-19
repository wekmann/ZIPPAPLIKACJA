package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.local.ShipmentEntity
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class OptimizedStop(
  val order: Int,
  val shipment: ShipmentEntity,
  val distanceFromPrevKm: Double,
  val cumulativeKm: Double,
  val etaMinutes: Int,
)

data class RoutePlan(
  val startLat: Double,
  val startLng: Double,
  val stops: List<OptimizedStop>,
  val totalDistanceKm: Double,
  val totalEtaMinutes: Int,
)

object RouteOptimizer {
  fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return r * c
  }

  /**
   * Nearest-neighbor heuristic starting from courier GPS position (or hub fallback).
   */
  fun optimizeRoute(
    startLat: Double,
    startLng: Double,
    shipments: List<ShipmentEntity>,
  ): RoutePlan {
    if (shipments.isEmpty()) {
      return RoutePlan(startLat, startLng, emptyList(), 0.0, 0)
    }
    val remaining = shipments.toMutableList()
    val ordered = mutableListOf<OptimizedStop>()
    var currLat = startLat
    var currLng = startLng
    var totalKm = 0.0
    var etaMin = 0

    while (remaining.isNotEmpty()) {
      var bestIdx = 0
      var bestDist = Double.MAX_VALUE
      for (i in remaining.indices) {
        val s = remaining[i]
        val d = haversineKm(currLat, currLng, s.recipientLat, s.recipientLng)
        if (d < bestDist) {
          bestDist = d
          bestIdx = i
        }
      }
      val next = remaining.removeAt(bestIdx)
      totalKm += bestDist
      // Avg urban delivery speed ~28 km/h + 4 min stop handling
      etaMin += ((bestDist / 28.0) * 60.0).roundToInt().coerceAtLeast(3) + 4
      ordered.add(
        OptimizedStop(
          order = ordered.size + 1,
          shipment = next,
          distanceFromPrevKm = (bestDist * 10.0).roundToInt() / 10.0,
          cumulativeKm = (totalKm * 10.0).roundToInt() / 10.0,
          etaMinutes = etaMin,
        )
      )
      currLat = next.recipientLat
      currLng = next.recipientLng
    }

    return RoutePlan(
      startLat = startLat,
      startLng = startLng,
      stops = ordered,
      totalDistanceKm = (totalKm * 10.0).roundToInt() / 10.0,
      totalEtaMinutes = etaMin,
    )
  }

  fun openExternalNavigation(context: Context, lat: Double, lng: Double, label: String): Boolean {
    return try {
      val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
      val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
      true
    } catch (_: Exception) {
      false
    }
  }
}
