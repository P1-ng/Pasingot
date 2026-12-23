package com.pasingot.app.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.pasingot.app.MainActivity
import com.pasingot.app.R

/**
 * Keeps an outdoor session's timer and voice going while the phone is in a pocket with the screen
 * off, and lets GPS keep measuring if the user allowed it. It runs only during a session and shows
 * a notification the whole time.
 */
class OutdoorService : Service() {
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Outdoor session", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(getColor(R.color.brand_heat))
            .setContentTitle("${intent?.getStringExtra(TITLE) ?: "Outdoor session"} in progress")
            .setContentText("Tap to pause, skip or finish.")
            .setContentIntent(open)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
        ServiceCompat.startForeground(
            this, NOTIFICATION, notification,
            when {
                Build.VERSION.SDK_INT < 29 -> 0
                else -> (if (intent?.getBooleanExtra(GPS, false) == true) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0) or
                    (if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
            },
        )
        if (wake == null) {
            wake = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pasingot:outdoor")
                .apply { acquire(LONGEST_MS) }
        }
        return START_NOT_STICKY
    }

    /** Swiping the app away ends the session, so nothing should keep running. */
    override fun onTaskRemoved(rootIntent: Intent?) = stopSelf()

    override fun onDestroy() {
        wake?.let { if (it.isHeld) it.release() }
        wake = null
    }

    companion object {
        private const val CHANNEL = "outdoor"
        private const val NOTIFICATION = 2
        private const val TITLE = "title"
        private const val GPS = "gps"
        private const val LONGEST_MS = 4 * 60 * 60 * 1000L

        fun start(context: Context, title: String, gps: Boolean) =
            ContextCompat.startForegroundService(
                context, Intent(context, OutdoorService::class.java).putExtra(TITLE, title).putExtra(GPS, gps),
            )

        fun stop(context: Context) {
            context.stopService(Intent(context, OutdoorService::class.java))
        }
    }
}
