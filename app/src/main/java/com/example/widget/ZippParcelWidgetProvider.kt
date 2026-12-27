package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.ShipmentEntity
import com.example.data.model.ShipmentStatus
import com.example.util.ZippFormatters
import com.example.util.ZippNotificationHelper

class ZippParcelWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    for (widgetId in appWidgetIds) {
      updateWidgetInstance(context, appWidgetManager, widgetId)
    }
  }

  companion object {
    private const val PREFS_NAME = "zipp_widget_prefs"
    private const val KEY_ACTIVE_COUNT = "active_count"
    private const val KEY_SPOTLIGHT_TITLE = "spotlight_title"
    private const val KEY_SPOTLIGHT_SUBTITLE = "spotlight_subtitle"
    private const val KEY_SPOTLIGHT_TRACKING = "spotlight_tracking"

    fun updateFromShipments(
      context: Context,
      shipments: List<ShipmentEntity>,
    ) {
      val active =
        shipments.filter {
          it.status != ShipmentStatus.DELIVERED.name && it.status != ShipmentStatus.RETURNED_TO_SENDER.name
        }
      val readyInLocker =
        shipments.firstOrNull {
          it.status == ShipmentStatus.DELIVERED.name &&
            ZippFormatters.isLockerMethod(it.deliveryMethod) &&
            (it.pickupDeadlineAt ?: Long.MAX_VALUE) > System.currentTimeMillis()
        }
      val spotlight = readyInLocker ?: active.firstOrNull() ?: shipments.firstOrNull()

      val title =
        when {
          readyInLocker != null ->
            "Odbierz z automatu ${readyInLocker.destinationCode.ifBlank { readyInLocker.recipientCity }}"
          spotlight != null -> {
            val st = runCatching { ShipmentStatus.valueOf(spotlight.status) }.getOrNull()
            "${ZippFormatters.groupTracking(spotlight.trackingNumber)} · ${st?.labelPl ?: spotlight.status}"
          }
          else -> "Brak aktywnych przesyłek"
        }

      val subtitle =
        when {
          readyInLocker != null -> {
            val pin = readyInLocker.trackingNumber.takeLast(6)
            val deadlineTxt =
              readyInLocker.pickupDeadlineAt?.let { ZippFormatters.formatPickupCountdown(it) } ?: "72 godz."
            "Kod odbioru: $pin · Zostało: $deadlineTxt"
          }
          spotlight != null ->
            "${spotlight.senderCity} → ${spotlight.recipientCity} (${spotlight.currentLocationText})"
          else -> "Dotknij, aby otworzyć Zipp"
        }

      context
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putInt(KEY_ACTIVE_COUNT, active.size)
        .putString(KEY_SPOTLIGHT_TITLE, title)
        .putString(KEY_SPOTLIGHT_SUBTITLE, subtitle)
        .putString(KEY_SPOTLIGHT_TRACKING, spotlight?.trackingNumber.orEmpty())
        .apply()

      refreshAll(context)
    }

    fun refreshAll(context: Context) {
      val mgr = AppWidgetManager.getInstance(context)
      val ids = mgr.getAppWidgetIds(ComponentName(context, ZippParcelWidgetProvider::class.java))
      for (id in ids) {
        updateWidgetInstance(context, mgr, id)
      }
    }

    private fun updateWidgetInstance(
      context: Context,
      mgr: AppWidgetManager,
      widgetId: Int,
    ) {
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val count = prefs.getInt(KEY_ACTIVE_COUNT, 0)
      val title = prefs.getString(KEY_SPOTLIGHT_TITLE, "Brak aktywnych przesyłek").orEmpty()
      val subtitle = prefs.getString(KEY_SPOTLIGHT_SUBTITLE, "Dotknij, aby otworzyć Zipp").orEmpty()
      val tracking = prefs.getString(KEY_SPOTLIGHT_TRACKING, "").orEmpty()

      val launchIntent =
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
          if (tracking.isNotBlank()) {
            putExtra(ZippNotificationHelper.EXTRA_TRACKING_NUMBER, tracking)
          }
        }
      val pendingIntent =
        PendingIntent.getActivity(
          context,
          700_001 + widgetId,
          launchIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      val views = RemoteViews(context.packageName, R.layout.widget_zipp_parcel)
      val badgeText =
        when {
          count == 1 -> "1 aktywna"
          count in 2..4 -> "$count aktywne"
          else -> "$count aktywnych"
        }
      views.setTextViewText(R.id.widget_active_badge, badgeText)
      views.setTextViewText(R.id.widget_title, title)
      views.setTextViewText(R.id.widget_subtitle, subtitle)
      views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

      mgr.updateAppWidget(widgetId, views)
    }
  }
}
