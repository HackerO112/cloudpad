package com.cloudpad.controller.hid

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.cloudpad.controller.MainActivity
import com.cloudpad.controller.R

/**
 * Keeps the Bluetooth HID session alive only while the controller is actively
 * registered/connected. Stops immediately when the user disconnects or closes.
 */
class HidForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val hostName = intent?.getStringExtra(EXTRA_HOST_NAME)
        ensureChannel()
        val notification = buildNotification(hostName)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.hid_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.hid_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(hostName: String?): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (!hostName.isNullOrBlank()) {
            "Connected to $hostName — Tap to open controller"
        } else {
            "Bluetooth HID gamepad ready for pairing"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingOpen)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                PendingIntent.getService(
                    this,
                    1,
                    Intent(this, HidForegroundService::class.java).apply { action = ACTION_STOP },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    companion object {
        private const val CHANNEL_ID = "cloudpad_hid_session"
        private const val NOTIFICATION_ID = 4102
        private const val EXTRA_HOST_NAME = "extra_host_name"
        private const val ACTION_STOP = "com.cloudpad.controller.ACTION_STOP_HID_SERVICE"

        fun startOrUpdate(context: Context, hostName: String?) {
            val intent = Intent(context, HidForegroundService::class.java).apply {
                putExtra(EXTRA_HOST_NAME, hostName)
            }
            try {
                context.startForegroundService(intent)
            } catch (_: SecurityException) {
                // Foreground service start requires granted runtime BT permission on Android 14+.
            } catch (_: IllegalStateException) {
                // App moved to background before FGS start.
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, HidForegroundService::class.java))
            } catch (_: Exception) {
                // Safe no-op if already stopped.
            }
        }
    }
}
