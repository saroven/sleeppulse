package com.sleeppulse.app.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.sleeppulse.app.SleepPulseApp
import com.sleeppulse.app.ui.alarm.AlarmActivity

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val sessionId = intent?.getLongExtra(EXTRA_SESSION_ID, -1L) ?: -1L
        val reason = intent?.getStringExtra(EXTRA_WAKE_REASON) ?: "Scheduled alarm time"
        val isLightAlarm = intent?.getBooleanExtra(EXTRA_IS_LIGHT_ALARM, false) ?: false
        triggerAlarmUi(context, sessionId, reason, isLightAlarm)
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.sleeppulse.app.ACTION_TRIGGER_ALARM"
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_WAKE_REASON = "extra_wake_reason"
        const val EXTRA_IS_LIGHT_ALARM = "extra_is_light_alarm"
        const val NOTIFICATION_ID = 9001

        fun triggerAlarmUi(
            context: Context,
            sessionId: Long,
            reason: String,
            isLightAlarm: Boolean = false
        ) {
            val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_SESSION_ID, sessionId)
                putExtra(EXTRA_WAKE_REASON, reason)
                putExtra(EXTRA_IS_LIGHT_ALARM, isLightAlarm)
            }
            val fullScreenPending = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (isLightAlarm) "Gentle Light Alarm • SleepPulse" else "Good Morning • SleepPulse"
            val notification = NotificationCompat.Builder(context, SleepPulseApp.CHANNEL_ALARM)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(reason)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setOngoing(true)
                .setAutoCancel(false)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setFullScreenIntent(fullScreenPending, true)
                .setContentIntent(fullScreenPending)
                .build()

            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.notify(NOTIFICATION_ID, notification)

            try {
                context.startActivity(fullScreenIntent)
            } catch (_: Throwable) {
                // Full-screen intent notification covers background launch restrictions
            }
        }
    }
}
