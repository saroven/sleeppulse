package com.sleeppulse.app.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sleeppulse.app.SleepPulseApp
import com.sleeppulse.app.alarm.SmartAlarmScheduler
import com.sleeppulse.app.data.export.ExportShareHelper
import com.sleeppulse.app.data.export.SleepDataExporter
import com.sleeppulse.app.data.local.AudioClipEntity
import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.data.preferences.UserSettings
import com.sleeppulse.app.domain.AmbientSound
import com.sleeppulse.app.domain.LifestyleTags
import com.sleeppulse.app.domain.TrackingMode
import com.sleeppulse.app.tracking.AmbientPlaybackState
import com.sleeppulse.app.tracking.AmbientSoundPlayer
import com.sleeppulse.app.tracking.AudioClipPlayer
import com.sleeppulse.app.tracking.ClipPlaybackState
import com.sleeppulse.app.tracking.LiveTrackingState
import com.sleeppulse.app.tracking.SleepTrackingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SleepViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as SleepPulseApp).repository

    val settingsOrNull: StateFlow<UserSettings?> = repository.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null
    )

    val settings: StateFlow<UserSettings> = repository.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UserSettings()
    )

    val completedSessions: StateFlow<List<SleepSessionEntity>> = repository.completedSessions.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    private val _clipCountsBySession = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val clipCountsBySession: StateFlow<Map<Long, Int>> = _clipCountsBySession.asStateFlow()

    val activeSession: StateFlow<SleepSessionEntity?> = repository.activeSession.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null
    )

    val liveTrackingState: StateFlow<LiveTrackingState> = SleepTrackingService.liveState
    val ambientState: StateFlow<AmbientPlaybackState> = AmbientSoundPlayer.state
    val clipPlaybackState: StateFlow<ClipPlaybackState> = AudioClipPlayer.state

    private val _preSleepTags = MutableStateFlow<Set<String>>(emptySet())
    val preSleepTags: StateFlow<Set<String>> = _preSleepTags.asStateFlow()

    fun refreshClipCounts() = viewModelScope.launch(Dispatchers.IO) {
        val counts = repository.getAllClips().groupingBy { it.sessionId }.eachCount()
        _clipCountsBySession.value = counts
    }

    fun completeOnboarding() = viewModelScope.launch {
        repository.updateOnboardingCompleted(true)
    }

    fun togglePreSleepTag(tag: String) {
        val current = _preSleepTags.value
        _preSleepTags.value = if (tag in current) current - tag else current + tag
    }

    fun observeSession(sessionId: Long): Flow<SleepSessionEntity?> = repository.observeSession(sessionId)
    fun observeEpochs(sessionId: Long): Flow<List<SleepEpochEntity>> = repository.observeEpochs(sessionId)
    fun observeClips(sessionId: Long): Flow<List<AudioClipEntity>> = repository.observeClips(sessionId)

    fun togglePlayClip(clip: AudioClipEntity) {
        AudioClipPlayer.toggle(clip.id, clip.filePath)
    }

    fun stopClipPlayback() {
        AudioClipPlayer.stop()
    }

    fun deleteClip(clip: AudioClipEntity) = viewModelScope.launch {
        if (AudioClipPlayer.state.value.clipId == clip.id) {
            AudioClipPlayer.stop()
        }
        repository.deleteClip(clip)
        refreshClipCounts()
    }

    fun shareClip(context: Context, clip: AudioClipEntity) {
        ExportShareHelper.shareAudioClip(context, clip.filePath, clip.eventType)
    }

    fun updateRecordAudioClips(enabled: Boolean) = viewModelScope.launch {
        repository.updateRecordAudioClips(enabled)
    }

    fun updateClipSensitivity(level: Int) = viewModelScope.launch {
        repository.updateClipSensitivity(level)
    }

    fun updateClipRetentionDays(days: Int) = viewModelScope.launch {
        repository.updateClipRetentionDays(days)
    }

    fun updateLightAlarmRampMinutes(minutes: Int) = viewModelScope.launch {
        repository.updateLightAlarmRampMinutes(minutes)
    }

    fun startSleepTracking(context: Context) {
        val s = settings.value
        val targetMs = SmartAlarmScheduler.nextAlarmMillis(s.alarmHour, s.alarmMinute)
        val tags = LifestyleTags.serialize(_preSleepTags.value)
        SleepTrackingService.start(
            context = context,
            targetAlarmMillis = targetMs,
            wakeWindowMinutes = s.wakeWindowMinutes,
            mode = s.trackingMode,
            tags = tags
        )
        // Automatically start configured ambient sound if user picked one
        if (s.defaultAmbientSound != AmbientSound.OFF && !ambientState.value.isPlaying) {
            AmbientSoundPlayer.play(
                sound = s.defaultAmbientSound,
                volume = s.ambientVolume,
                fadeTimerMinutes = s.ambientFadeTimerMinutes
            )
        }
    }

    fun stopSleepTracking(context: Context) {
        AmbientSoundPlayer.stop()
        SleepTrackingService.stop(context, "Ended manually")
    }

    fun toggleAmbientSound(sound: AmbientSound, fadeMinutes: Int = settings.value.ambientFadeTimerMinutes, volume: Float = settings.value.ambientVolume) {
        if (ambientState.value.isPlaying && ambientState.value.sound == sound) {
            AmbientSoundPlayer.stop()
        } else {
            AmbientSoundPlayer.play(sound, volume, fadeMinutes)
            viewModelScope.launch { repository.updateAmbientSettings(sound, fadeMinutes, volume) }
        }
    }

    fun stopAmbientSound() {
        AmbientSoundPlayer.stop()
    }

    fun setAmbientVolume(volume: Float) {
        AmbientSoundPlayer.setVolume(volume)
        val s = settings.value
        viewModelScope.launch { repository.updateAmbientSettings(s.defaultAmbientSound, s.ambientFadeTimerMinutes, volume) }
    }

    fun setAmbientFadeTimer(minutes: Int) {
        val s = settings.value
        viewModelScope.launch { repository.updateAmbientSettings(s.defaultAmbientSound, minutes, s.ambientVolume) }
        if (ambientState.value.isPlaying) {
            AmbientSoundPlayer.play(ambientState.value.sound, ambientState.value.volume, minutes)
        }
    }

    fun updateAlarmTime(hour: Int, minute: Int) = viewModelScope.launch {
        repository.updateAlarmTime(hour, minute)
    }

    fun updateWakeWindow(minutes: Int) = viewModelScope.launch {
        repository.updateWakeWindow(minutes)
    }

    fun updateTrackingMode(mode: TrackingMode) = viewModelScope.launch {
        repository.updateTrackingMode(mode)
    }

    fun updateSleepGoal(hours: Float) = viewModelScope.launch {
        repository.updateSleepGoal(hours)
    }

    fun updateSnoozeMinutes(minutes: Int) = viewModelScope.launch {
        repository.updateSnoozeMinutes(minutes)
    }

    fun updateFadeInSeconds(seconds: Int) = viewModelScope.launch {
        repository.updateFadeInSeconds(seconds)
    }

    fun updateVibrateOnAlarm(enabled: Boolean) = viewModelScope.launch {
        repository.updateVibrateOnAlarm(enabled)
    }

    fun updateAlarmToneUri(uri: String?) = viewModelScope.launch {
        repository.updateAlarmToneUri(uri)
    }

    fun saveReflection(sessionId: Long, mood: Int?, tags: Set<String>, notes: String) = viewModelScope.launch {
        repository.updateReflection(sessionId, mood, LifestyleTags.serialize(tags), notes)
    }

    fun deleteSession(sessionId: Long) = viewModelScope.launch {
        repository.deleteSession(sessionId)
    }

    fun clearAllData() = viewModelScope.launch {
        repository.clearAllSessions()
    }

    fun seedSampleWeek() = viewModelScope.launch {
        repository.seedSampleWeek()
    }

    suspend fun buildCsvExport(): String = withContext(Dispatchers.IO) {
        val sessions = repository.getCompletedSessions()
        SleepDataExporter.toCsv(sessions)
    }

    suspend fun buildJsonExport(): String = withContext(Dispatchers.IO) {
        val sessions = repository.getCompletedSessions()
        val allEpochs = repository.getAllEpochs().groupBy { it.sessionId }
        SleepDataExporter.toJson(sessions, allEpochs)
    }

    fun shareCsv(context: Context) = viewModelScope.launch {
        val csv = buildCsvExport()
        ExportShareHelper.shareExport(
            context = context,
            content = csv,
            fileName = ExportShareHelper.suggestedFileName("csv"),
            mimeType = "text/csv"
        )
    }

    fun shareJson(context: Context) = viewModelScope.launch {
        val json = buildJsonExport()
        ExportShareHelper.shareExport(
            context = context,
            content = json,
            fileName = ExportShareHelper.suggestedFileName("json"),
            mimeType = "application/json"
        )
    }
}
