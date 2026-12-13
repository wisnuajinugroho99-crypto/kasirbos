package com.example.sync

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

object SyncNotificationHelper {

    private const val LEGACY_CHANNEL_ID = "kasir_ku_sync_alert"
    const val CHANNEL_ID = "kasir_ku_sync_alert_silent"
    private const val CHANNEL_NAME = "Status Sinkronisasi Database"
    const val NOTIFICATION_ID_NETWORK_WARNING = 10042

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null || existing.importance > NotificationManager.IMPORTANCE_LOW || existing.sound != null) {
                if (existing != null) {
                    runCatching { manager.deleteNotificationChannel(CHANNEL_ID) }
                }
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Notifikasi senyap ketika sinkronisasi database cloud tertunda."
                    setSound(null, null)
                    enableVibration(false)
                    enableLights(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNetworkWarningNotification(context: Context, failureCount: Int) {
        val appContext = context.applicationContext
        ensureChannel(appContext)
        if (!hasNotificationPermission(appContext)) return

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val message = "Tidak dapat menyinkronkan ke database ($failureCount× percobaan gagal). Periksa jaringan internet Anda. Aplikasi tetap mencoba sinkron otomatis."
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sync_warning)
            .setContentTitle("Tidak Dapat Sinkronisasi Database")
            .setContentText("Sinkronisasi tertunda, aplikasi terus mencoba ulang...")
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setSound(null)
            .setVibrate(null)
            .setDefaults(0)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        try {
            NotificationManagerCompat.from(appContext)
                .notify(NOTIFICATION_ID_NETWORK_WARNING, notification)
        } catch (_: SecurityException) {
            // Permission revoked at runtime between check and notify
        }
    }

    fun dismissNetworkWarningNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext)
                .cancel(NOTIFICATION_ID_NETWORK_WARNING)
        }
    }
}
