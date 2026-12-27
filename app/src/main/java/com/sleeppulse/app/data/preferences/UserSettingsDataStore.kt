package com.sleeppulse.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sleeppulse.app.domain.AmbientSound
import com.sleeppulse.app.domain.TrackingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sleeppulse_settings")

data class UserSettings(
    val alarmHour: Int = 7,
    val alarmMinute: Int = 0,
    val wakeWindowMinutes: Int = 15,
    val trackingMode: TrackingMode = TrackingMode.HYBRID,
    val sleepGoalHours: Float = 8.0f,
    val snoozeMinutes: Int = 9,
    val fadeInSeconds: Int = 60,
    val vibrateOnAlarm: Boolean = true,
    val alarmToneUri: String? = null,
    val defaultAmbientSound: AmbientSound = AmbientSound.RAIN,
    val ambientFadeTimerMinutes: Int = 30,
    val ambientVolume: Float = 0.55f,
    val recordAudioClips: Boolean = true,
    val clipSensitivity: Int = 1, // 0 = Low, 1 = Medium, 2 = High
    val clipRetentionDays: Int = 14,
    val onboardingCompleted: Boolean = false,
    val lightAlarmRampMinutes: Int = 5
)

class UserSettingsDataStore(private val context: Context) {

    private object Keys {
        val ALARM_HOUR = intPreferencesKey("alarm_hour")
        val ALARM_MINUTE = intPreferencesKey("alarm_minute")
        val WAKE_WINDOW_MINUTES = intPreferencesKey("wake_window_minutes")
        val TRACKING_MODE = stringPreferencesKey("tracking_mode")
        val SLEEP_GOAL_HOURS = floatPreferencesKey("sleep_goal_hours")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")
        val FADE_IN_SECONDS = intPreferencesKey("fade_in_seconds")
        val VIBRATE_ON_ALARM = booleanPreferencesKey("vibrate_on_alarm")
        val ALARM_TONE_URI = stringPreferencesKey("alarm_tone_uri")
        val DEFAULT_AMBIENT_SOUND = stringPreferencesKey("default_ambient_sound")
        val AMBIENT_FADE_MINUTES = intPreferencesKey("ambient_fade_minutes")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val RECORD_AUDIO_CLIPS = booleanPreferencesKey("record_audio_clips")
        val CLIP_SENSITIVITY = intPreferencesKey("clip_sensitivity")
        val CLIP_RETENTION_DAYS = intPreferencesKey("clip_retention_days")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LIGHT_ALARM_RAMP_MINUTES = intPreferencesKey("light_alarm_ramp_minutes")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            alarmHour = prefs[Keys.ALARM_HOUR] ?: 7,
            alarmMinute = prefs[Keys.ALARM_MINUTE] ?: 0,
            wakeWindowMinutes = prefs[Keys.WAKE_WINDOW_MINUTES] ?: 15,
            trackingMode = TrackingMode.fromName(prefs[Keys.TRACKING_MODE] ?: TrackingMode.HYBRID.name),
            sleepGoalHours = prefs[Keys.SLEEP_GOAL_HOURS] ?: 8.0f,
            snoozeMinutes = prefs[Keys.SNOOZE_MINUTES] ?: 9,
            fadeInSeconds = prefs[Keys.FADE_IN_SECONDS] ?: 60,
            vibrateOnAlarm = prefs[Keys.VIBRATE_ON_ALARM] ?: true,
            alarmToneUri = prefs[Keys.ALARM_TONE_URI],
            defaultAmbientSound = AmbientSound.fromName(prefs[Keys.DEFAULT_AMBIENT_SOUND] ?: AmbientSound.RAIN.name),
            ambientFadeTimerMinutes = prefs[Keys.AMBIENT_FADE_MINUTES] ?: 30,
            ambientVolume = prefs[Keys.AMBIENT_VOLUME] ?: 0.55f,
            recordAudioClips = prefs[Keys.RECORD_AUDIO_CLIPS] ?: true,
            clipSensitivity = prefs[Keys.CLIP_SENSITIVITY] ?: 1,
            clipRetentionDays = prefs[Keys.CLIP_RETENTION_DAYS] ?: 14,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            lightAlarmRampMinutes = prefs[Keys.LIGHT_ALARM_RAMP_MINUTES] ?: 5
        )
    }

    suspend fun updateAlarmTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.ALARM_HOUR] = hour.coerceIn(0, 23)
            it[Keys.ALARM_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun updateWakeWindow(minutes: Int) {
        context.dataStore.edit { it[Keys.WAKE_WINDOW_MINUTES] = minutes.coerceIn(0, 60) }
    }

    suspend fun updateTrackingMode(mode: TrackingMode) {
        context.dataStore.edit { it[Keys.TRACKING_MODE] = mode.name }
    }

    suspend fun updateSleepGoal(hours: Float) {
        context.dataStore.edit { it[Keys.SLEEP_GOAL_HOURS] = hours.coerceIn(4f, 12f) }
    }

    suspend fun updateSnoozeMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.SNOOZE_MINUTES] = minutes.coerceIn(1, 30) }
    }

    suspend fun updateFadeInSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.FADE_IN_SECONDS] = seconds.coerceIn(0, 180) }
    }

    suspend fun updateVibrateOnAlarm(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATE_ON_ALARM] = enabled }
    }

    suspend fun updateAlarmToneUri(uri: String?) {
        context.dataStore.edit {
            if (uri == null) it.remove(Keys.ALARM_TONE_URI) else it[Keys.ALARM_TONE_URI] = uri
        }
    }

    suspend fun updateAmbientSettings(sound: AmbientSound, fadeMinutes: Int, volume: Float) {
        context.dataStore.edit {
            it[Keys.DEFAULT_AMBIENT_SOUND] = sound.name
            it[Keys.AMBIENT_FADE_MINUTES] = fadeMinutes.coerceIn(0, 120)
            it[Keys.AMBIENT_VOLUME] = volume.coerceIn(0.05f, 1.0f)
        }
    }

    suspend fun updateRecordAudioClips(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RECORD_AUDIO_CLIPS] = enabled }
    }

    suspend fun updateClipSensitivity(level: Int) {
        context.dataStore.edit { it[Keys.CLIP_SENSITIVITY] = level.coerceIn(0, 2) }
    }

    suspend fun updateClipRetentionDays(days: Int) {
        context.dataStore.edit { it[Keys.CLIP_RETENTION_DAYS] = days.coerceIn(1, 90) }
    }

    suspend fun updateOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun updateLightAlarmRampMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.LIGHT_ALARM_RAMP_MINUTES] = minutes.coerceIn(1, 15) }
    }
}
