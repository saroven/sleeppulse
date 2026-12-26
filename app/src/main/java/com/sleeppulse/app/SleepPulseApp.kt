package com.sleeppulse.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.sleeppulse.app.data.SleepRepository
import com.sleeppulse.app.data.local.SleepDatabase
import com.sleeppulse.app.data.preferences.UserSettingsDataStore

class SleepPulseApp : Application() {

    lateinit var repository: SleepRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = SleepDatabase.getInstance(this)
        val settingsStore = UserSettingsDataStore(this)
        repository = SleepRepository(db.sleepDao(), settingsStore)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return

        val trackingChannel = NotificationChannel(
            CHANNEL_TRACKING,
            getString(R.string.tracking_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.tracking_channel_desc)
            setShowBadge(false)
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            getString(R.string.alarm_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.alarm_channel_desc)
            setSound(null, null) // Sound managed directly with gentle fade-in
            enableVibration(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannel(trackingChannel)
        nm.createNotificationChannel(alarmChannel)
    }

    companion object {
        const val CHANNEL_TRACKING = "sleep_tracking_channel"
        const val CHANNEL_ALARM = "smart_alarm_channel"
    }
}
