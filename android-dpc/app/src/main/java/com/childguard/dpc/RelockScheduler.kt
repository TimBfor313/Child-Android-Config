package com.childguard.dpc

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import java.text.DateFormat
import java.util.Date

/**
 * Schedules automatic re-lock alarms and displays a persistent status notification
 * with a one-tap "Lock Now" button during temporary Parent Unlock sessions.
 */
object RelockScheduler {
    const val ACTION_AUTO_RELOCK = "com.childguard.dpc.ACTION_AUTO_RELOCK"
    const val ACTION_LOCK_NOW = "com.childguard.dpc.ACTION_LOCK_NOW"

    private const val CHANNEL_ID = "childguard_unlock_session"
    private const val NOTIFICATION_ID = 1001
    private const val REQUEST_CODE_ALARM = 2001
    private const val REQUEST_CODE_LOCK_NOW = 2002
    private const val REQUEST_CODE_OPEN_APP = 2003

    fun scheduleAutoRelock(context: Context, expiresAtMs: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RelockReceiver::class.java).apply {
            action = ACTION_AUTO_RELOCK
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, expiresAtMs, pendingIntent)
        showUnlockNotification(context, expiresAtMs)
    }

    fun cancelAutoRelock(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RelockReceiver::class.java).apply {
            action = ACTION_AUTO_RELOCK
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIFICATION_ID)
    }

    private fun showUnlockNotification(context: Context, expiresAtMs: Long) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_unlock_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_unlock_desc)
        }
        nm.createNotificationChannel(channel)

        val lockNowIntent = Intent(context, RelockReceiver::class.java).apply {
            action = ACTION_LOCK_NOW
        }
        val lockNowPending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_LOCK_NOW,
            lockNowIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = Intent(context, MainActivity::class.java)
        val openAppPending = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeText = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(expiresAtMs))

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_lock)
            .setContentTitle("ChildGuard: Downloads Unlocked")
            .setContentText("Auto-relocking at $timeText. Tap 'Lock Now' when done.")
            .setOngoing(true)
            .setContentIntent(openAppPending)
            .addAction(0, "Lock Now", lockNowPending)
            .build()

        runCatching { nm.notify(NOTIFICATION_ID, notification) }
    }
}
