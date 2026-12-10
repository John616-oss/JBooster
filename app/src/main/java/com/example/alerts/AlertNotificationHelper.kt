package com.example.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object AlertNotificationHelper {
  const val CHANNEL_ID = "pulseclean_alerts"
  private const val NOTIF_ID_LOW_BATTERY = 1001
  private const val NOTIF_ID_HIGH_STORAGE = 1002
  private const val NOTIF_ID_TEST = 1003

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val name = context.getString(R.string.channel_alerts_name)
      val descriptionText = context.getString(R.string.channel_alerts_desc)
      val channel = NotificationChannel(
        CHANNEL_ID,
        name,
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = descriptionText
      }
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      manager?.createNotificationChannel(channel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
  }

  fun showLowBatteryAlert(context: Context, currentPercent: Int, threshold: Int): Boolean {
    return postNotification(
      context = context,
      notificationId = NOTIF_ID_LOW_BATTERY,
      title = "Low Battery ($currentPercent%)",
      body = "Battery dropped to $currentPercent% (below your $threshold% alert threshold). Tap to open Battery Saver tools.",
    )
  }

  fun showHighStorageAlert(context: Context, usedPercent: Int, threshold: Int): Boolean {
    return postNotification(
      context = context,
      notificationId = NOTIF_ID_HIGH_STORAGE,
      title = "Storage Running Full ($usedPercent%)",
      body = "Internal storage is $usedPercent% full (above your $threshold% threshold). Tap to sweep caches and free space.",
    )
  }

  fun showTestAlert(context: Context, batteryPercent: Int, storageUsedPercent: Int): Boolean {
    return postNotification(
      context = context,
      notificationId = NOTIF_ID_TEST,
      title = "PulseClean Alerts Active",
      body = "Current telemetry: Battery $batteryPercent% · Storage $storageUsedPercent% used.",
    )
  }

  private fun postNotification(
    context: Context,
    notificationId: Int,
    title: String,
    body: String,
  ): Boolean {
    if (!hasNotificationPermission(context)) return false
    ensureChannel(context)

    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      notificationId,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setContentIntent(pendingIntent)
      .setAutoCancel(true)
      .build()

    return try {
      NotificationManagerCompat.from(context).notify(notificationId, notification)
      true
    } catch (_: SecurityException) {
      false
    }
  }
}
