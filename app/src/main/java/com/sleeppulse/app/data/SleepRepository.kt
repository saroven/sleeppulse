package com.sleeppulse.app.data

import com.sleeppulse.app.data.local.AudioClipEntity
import com.sleeppulse.app.data.local.SleepDao
import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.data.preferences.UserSettings
import com.sleeppulse.app.data.preferences.UserSettingsDataStore
import com.sleeppulse.app.domain.AmbientSound
import com.sleeppulse.app.domain.SleepStage
import com.sleeppulse.app.domain.TrackingMode
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class SleepRepository(
    private val dao: SleepDao,
    private val settingsStore: UserSettingsDataStore
) {
    val settings: Flow<UserSettings> = settingsStore.settings
    val activeSession: Flow<SleepSessionEntity?> = dao.observeActiveSession()
    val completedSessions: Flow<List<SleepSessionEntity>> = dao.observeCompletedSessions()

    fun observeSession(sessionId: Long): Flow<SleepSessionEntity?> =
        dao.observeSessionById(sessionId)

    fun observeEpochs(sessionId: Long): Flow<List<SleepEpochEntity>> =
        dao.observeEpochsForSession(sessionId)

    fun observeClips(sessionId: Long): Flow<List<AudioClipEntity>> =
        dao.observeClipsForSession(sessionId)

    suspend fun getAllClips(): List<AudioClipEntity> = dao.getAllClips()

    suspend fun getActiveSession(): SleepSessionEntity? = dao.getActiveSession()

    suspend fun getSessionById(sessionId: Long): SleepSessionEntity? = dao.getSessionById(sessionId)

    suspend fun getCompletedSessions(): List<SleepSessionEntity> = dao.getCompletedSessions()

    suspend fun getEpochsForSession(sessionId: Long): List<SleepEpochEntity> =
        dao.getEpochsForSession(sessionId)

    suspend fun getAllEpochs(): List<SleepEpochEntity> = dao.getAllEpochs()

    suspend fun startSession(session: SleepSessionEntity): Long = dao.insertSession(session)

    suspend fun updateSession(session: SleepSessionEntity) = dao.updateSession(session)

    suspend fun addEpoch(epoch: SleepEpochEntity): Long = dao.insertEpoch(epoch)

    suspend fun addAudioClip(clip: AudioClipEntity): Long = dao.insertAudioClip(clip)

    suspend fun updateReflection(sessionId: Long, mood: Int?, tags: String, notes: String) {
        dao.updateReflection(sessionId, mood, tags, notes)
    }

    suspend fun deleteClip(clip: AudioClipEntity) {
        try { File(clip.filePath).delete() } catch (_: Throwable) {}
        dao.deleteClip(clip.id)
    }

    suspend fun cleanupOldClips(retentionDays: Int) {
        val cutoff = System.currentTimeMillis() - retentionDays.toLong() * 86_400_000L
        dao.getClipsOlderThan(cutoff).forEach { clip ->
            try { File(clip.filePath).delete() } catch (_: Throwable) {}
        }
        dao.deleteClipsOlderThan(cutoff)
    }

    suspend fun deleteSession(sessionId: Long) {
        dao.getClipsForSession(sessionId).forEach { clip ->
            try { File(clip.filePath).delete() } catch (_: Throwable) {}
        }
        dao.deleteSession(sessionId)
    }

    suspend fun clearAllSessions() {
        dao.getAllClips().forEach { clip ->
            try { File(clip.filePath).delete() } catch (_: Throwable) {}
        }
        dao.clearAllSessions()
    }

    suspend fun updateAlarmTime(hour: Int, minute: Int) = settingsStore.updateAlarmTime(hour, minute)
    suspend fun updateWakeWindow(minutes: Int) = settingsStore.updateWakeWindow(minutes)
    suspend fun updateTrackingMode(mode: TrackingMode) = settingsStore.updateTrackingMode(mode)
    suspend fun updateSleepGoal(hours: Float) = settingsStore.updateSleepGoal(hours)
    suspend fun updateSnoozeMinutes(minutes: Int) = settingsStore.updateSnoozeMinutes(minutes)
    suspend fun updateFadeInSeconds(seconds: Int) = settingsStore.updateFadeInSeconds(seconds)
    suspend fun updateVibrateOnAlarm(enabled: Boolean) = settingsStore.updateVibrateOnAlarm(enabled)
    suspend fun updateAlarmToneUri(uri: String?) = settingsStore.updateAlarmToneUri(uri)
    suspend fun updateAmbientSettings(sound: AmbientSound, fadeMinutes: Int, volume: Float) =
        settingsStore.updateAmbientSettings(sound, fadeMinutes, volume)
    suspend fun updateRecordAudioClips(enabled: Boolean) = settingsStore.updateRecordAudioClips(enabled)
    suspend fun updateClipSensitivity(level: Int) = settingsStore.updateClipSensitivity(level)
    suspend fun updateClipRetentionDays(days: Int) = settingsStore.updateClipRetentionDays(days)
    suspend fun updateOnboardingCompleted(completed: Boolean) = settingsStore.updateOnboardingCompleted(completed)
    suspend fun updateLightAlarmRampMinutes(minutes: Int) = settingsStore.updateLightAlarmRampMinutes(minutes)

    /**
     * Generates 7 realistic sample nights on explicit user request so charts, mood/tag insights,
     * and CSV/JSON exports can be previewed immediately before sleeping overnight.
     */
    suspend fun seedSampleWeek() {
        val random = Random(42)
        val specs = listOf(
            SampleSpec(daysAgo = 7, startHour = 23, durationMin = 435, score = 79, mood = 4, tags = "Exercise,Reading", note = "Fell asleep quickly after evening walk.", snores = 4),
            SampleSpec(daysAgo = 6, startHour = 0, durationMin = 380, score = 64, mood = 2, tags = "Caffeine,Screen Time", note = "Late coffee kept me restless.", snores = 9),
            SampleSpec(daysAgo = 5, startHour = 23, durationMin = 470, score = 88, mood = 5, tags = "Meditation,Cold Room", note = "Deepest sleep of the week!", snores = 2),
            SampleSpec(daysAgo = 4, startHour = 23, durationMin = 415, score = 74, mood = 3, tags = "Late Meal,Stress", note = "Woke briefly around 3am.", snores = 7),
            SampleSpec(daysAgo = 3, startHour = 22, durationMin = 490, score = 91, mood = 5, tags = "Exercise,Meditation,Cold Room", note = "Smart alarm woke me right before 7.", snores = 1),
            SampleSpec(daysAgo = 2, startHour = 0, durationMin = 395, score = 68, mood = 3, tags = "Screen Time,Late Meal", note = "Scrolled phone too long.", snores = 6),
            SampleSpec(daysAgo = 1, startHour = 23, durationMin = 460, score = 85, mood = 4, tags = "Reading,Cold Room", note = "Felt refreshed waking up.", snores = 3)
        )

        specs.forEach { spec ->
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -spec.daysAgo)
                set(Calendar.HOUR_OF_DAY, spec.startHour)
                set(Calendar.MINUTE, if (spec.startHour == 23) 15 else 10)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startMs = cal.timeInMillis
            val endMs = startMs + spec.durationMin * 60_000L
            val targetAlarmMs = endMs + (12 * 60_000L)

            val epochs = mutableListOf<SleepEpochEntity>()
            var deep = 0
            var light = 0
            var awake = 0

            val stepMinutes = 5
            val totalSteps = spec.durationMin / stepMinutes
            for (i in 0 until totalSteps) {
                val ts = startMs + i * stepMinutes * 60_000L
                val phase = sin((i.toDouble() / 18.0) * PI)
                val noise = (random.nextDouble() - 0.5) * 0.35
                val valWave = phase + noise
                val stage = when {
                    i < 3 || i >= totalSteps - 2 -> SleepStage.AWAKE
                    valWave > 0.45 && i < (totalSteps * 0.72) -> SleepStage.DEEP
                    valWave < -0.68 -> SleepStage.AWAKE
                    else -> SleepStage.LIGHT
                }
                when (stage) {
                    SleepStage.DEEP -> deep += stepMinutes
                    SleepStage.LIGHT -> light += stepMinutes
                    SleepStage.AWAKE -> awake += stepMinutes
                }
                val movement = when (stage) {
                    SleepStage.DEEP -> 0.04f + random.nextFloat() * 0.08f
                    SleepStage.LIGHT -> 0.18f + random.nextFloat() * 0.25f
                    SleepStage.AWAKE -> 0.55f + random.nextFloat() * 0.4f
                }
                val audioDb = when (stage) {
                    SleepStage.DEEP -> -52f + random.nextFloat() * 6f
                    SleepStage.LIGHT -> -45f + random.nextFloat() * 10f
                    SleepStage.AWAKE -> -34f + random.nextFloat() * 14f
                }
                epochs.add(
                    SleepEpochEntity(
                        sessionId = 0L,
                        timestampMillis = ts,
                        movementIndex = movement,
                        audioEnergyDb = audioDb,
                        snoreLikelihood = if (stage == SleepStage.DEEP && random.nextFloat() < 0.08f) 0.75f else 0.1f,
                        stage = stage
                    )
                )
            }

            val sessionId = dao.insertSession(
                SleepSessionEntity(
                    startTimeMillis = startMs,
                    endTimeMillis = endMs,
                    targetAlarmMillis = targetAlarmMs,
                    wakeWindowMinutes = 30,
                    triggeredAtMillis = endMs,
                    wakeReason = "Smart wake in light sleep (12m early)",
                    trackingMode = TrackingMode.HYBRID.name,
                    sleepScore = spec.score,
                    deepSleepMinutes = deep,
                    lightSleepMinutes = light,
                    awakeMinutes = awake,
                    snoreEventsCount = spec.snores,
                    moodRating = spec.mood,
                    tags = spec.tags,
                    notes = spec.note
                )
            )
            dao.insertEpochs(epochs.map { it.copy(sessionId = sessionId) })
        }
    }

    private data class SampleSpec(
        val daysAgo: Int,
        val startHour: Int,
        val durationMin: Int,
        val score: Int,
        val mood: Int,
        val tags: String,
        val note: String,
        val snores: Int
    )
}
