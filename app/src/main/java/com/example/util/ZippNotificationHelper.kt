package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object ZippNotificationHelper {
  const val CHANNEL_ID = "zipp_shipment_alerts_v2"
  const val EXTRA_TRACKING_NUMBER = "zipp_extra_tracking_number"

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
        val channel =
          NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_shipment_updates_name),
            NotificationManager.IMPORTANCE_HIGH,
          ).apply {
            description = context.getString(R.string.channel_shipment_updates_desc)
            enableVibration(true)
            setShowBadge(true)
          }
        mgr.createNotificationChannel(channel)
      }
    }
  }

  fun areNotificationsEnabled(context: Context): Boolean {
    val runtimeGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }
    return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
  }

  fun openNotificationSettings(context: Context) {
    val intent =
      Intent().apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          action = Settings.ACTION_APP_NOTIFICATION_SETTINGS
          putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
          action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
          data = android.net.Uri.fromParts("package", context.packageName, null)
        }
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    runCatching { context.startActivity(intent) }
  }

  fun showShipmentAlert(
    context: Context,
    title: String,
    body: String,
    notificationId: Int,
    trackingNumber: String = "",
  ): Boolean {
    ensureChannel(context)
    if (!areNotificationsEnabled(context)) return false
    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (trackingNumber.isNotBlank()) {
          putExtra(EXTRA_TRACKING_NUMBER, trackingNumber)
        }
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        notificationId,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    return try {
      val notification =
        NotificationCompat.Builder(context, CHANNEL_ID)
          .setSmallIcon(R.drawable.ic_stat_zipp)
          .setContentTitle(title)
          .setContentText(body)
          .setStyle(NotificationCompat.BigTextStyle().bigText(body))
          .setColor(0xFFFF5B1F.toInt())
          .setAutoCancel(true)
          .setContentIntent(pendingIntent)
          .setPriority(NotificationCompat.PRIORITY_HIGH)
          .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
          .build()
      NotificationManagerCompat.from(context).notify(notificationId, notification)
      true
    } catch (_: SecurityException) {
      false
    }
  }

  fun sendCheckNotification(context: Context): Boolean =
    showShipmentAlert(
      context = context,
      title = "Powiadomienia Zipp działają",
      body = "Będziesz otrzymywać alerty o zmianach statusów i odbiorze z automatu (72h).",
      notificationId = 900_001,
    )
}
