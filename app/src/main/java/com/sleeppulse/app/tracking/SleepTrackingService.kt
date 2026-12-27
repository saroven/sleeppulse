package com.sleeppulse.app.tracking

import android.Manifest
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sleeppulse.app.MainActivity
import com.sleeppulse.app.SleepPulseApp
import com.sleeppulse.app.alarm.AlarmReceiver
import com.sleeppulse.app.alarm.SmartAlarmScheduler
import com.sleeppulse.app.data.SleepRepository
import com.sleeppulse.app.data.local.AudioClipEntity
import com.sleeppulse.app.data.local.SleepEpochEntity
import com.sleeppulse.app.data.local.SleepSessionEntity
import com.sleeppulse.app.domain.SleepStage
import com.sleeppulse.app.domain.TrackingMode
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LiveTrackingState(
    val isTracking: Boolean = false,
    val sessionId: Long = -1L,
    val startTimeMillis: Long = 0L,
    val targetAlarmMillis: Long = 0L,
    val wakeWindowMinutes: Int = 15,
    val trackingMode: TrackingMode = TrackingMode.HYBRID,
    val currentStage: SleepStage = SleepStage.AWAKE,
    val latestMovement: Float = 0f,
    val latestAudioDb: Float = -60f,
    val recentSignals: List<Float> = emptyList(),
    val snoreEvents: Int = 0,
    val clipsRecorded: Int = 0,
    val recordingClipsEnabled: Boolean = false,
    val epochCount: Int = 0,
    val alarmTriggered: Boolean = false,
    val micActive: Boolean = false
)

class SleepTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var repository: SleepRepository
    private var motionAnalyzer: MotionAnalyzer? = null
    private var micAnalyzer: MicrophoneAnalyzer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var trackingJob: Job? = null

    private val classifier = SleepStageClassifier()
    private val evaluator = SmartAlarmEvaluator()
    private val eventDetector = AudioEventDetector()

    private val motionSamples = mutableListOf<Float>()
    private val audioDbSamples = mutableListOf<Float>()
    private val snoreSamples = mutableListOf<Float>()
    private val samplesLock = Any()

    private var activeSessionId: Long = -1L
    private var targetAlarmMillis: Long = 0L
    private var wakeWindowMinutes: Int = 15
    private var trackingMode: TrackingMode = TrackingMode.HYBRID
    private var snoreEventsCount: Int = 0
    private var clipsRecordedCount: Int = 0
    private var recordClipsEnabled: Boolean = true
    private var deepMinutes: Int = 0
    private var lightMinutes: Int = 0
    private var awakeMinutes: Int = 0
    private var goalHours: Float = 8.0f
    private var alarmAlreadyFired: Boolean = false
    private val stageHistory = mutableListOf<SleepStage>()

    override fun onCreate() {
        super.onCreate()
        repository = (application as SleepPulseApp).repository
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val reason = intent.getStringExtra(EXTRA_REASON) ?: "Stopped manually"
                stopAndFinalizeSession(reason, openSummary = false)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val targetMs = intent.getLongExtra(EXTRA_TARGET_ALARM, 0L)
                val windowMin = intent.getIntExtra(EXTRA_WAKE_WINDOW, 30)
                val mode = TrackingMode.fromName(intent.getStringExtra(EXTRA_MODE) ?: TrackingMode.HYBRID.name)
                val tags = intent.getStringExtra(EXTRA_TAGS) ?: ""
                startTracking(targetMs, windowMin, mode, tags)
            }
        }
        return START_STICKY
    }

    private fun startTracking(
        targetMs: Long,
        windowMin: Int,
        mode: TrackingMode,
        preSleepTags: String
    ) {
        if (trackingJob?.isActive == true) return

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val effectiveMode = if (!hasMicPermission && mode != TrackingMode.ACCELEROMETER) {
            TrackingMode.ACCELEROMETER
        } else {
            mode
        }

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (hasMicPermission && effectiveMode != TrackingMode.ACCELEROMETER) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (hasMicPermission && effectiveMode != TrackingMode.ACCELEROMETER) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
        } else {
            0
        }

        val notification = buildNotification(targetMs, windowMin)
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)

        acquireWakeLock()

        classifier.reset()
        eventDetector.reset()
        synchronized(samplesLock) {
            motionSamples.clear()
            audioDbSamples.clear()
            snoreSamples.clear()
        }
        stageHistory.clear()
        snoreEventsCount = 0
        clipsRecordedCount = 0
        deepMinutes = 0
        lightMinutes = 0
        awakeMinutes = 0
        alarmAlreadyFired = false
        targetAlarmMillis = targetMs
        wakeWindowMinutes = windowMin
        trackingMode = effectiveMode

        val now = System.currentTimeMillis()
        trackingJob = serviceScope.launch {
            val userSettings = repository.settings.first()
            goalHours = userSettings.sleepGoalHours
            recordClipsEnabled = userSettings.recordAudioClips
            eventDetector.sensitivity = userSettings.clipSensitivity

            // Auto-clean expired audio clips based on user retention policy
            repository.cleanupOldClips(userSettings.clipRetentionDays)

            // Close any orphaned active session first
            repository.getActiveSession()?.let { orphan ->
                val endMs = maxOf(orphan.startTimeMillis + 60_000L, now)
                repository.updateSession(orphan.copy(endTimeMillis = endMs, wakeReason = "Recovered"))
            }

            activeSessionId = repository.startSession(
                SleepSessionEntity(
                    startTimeMillis = now,
                    targetAlarmMillis = targetMs,
                    wakeWindowMinutes = windowMin,
                    trackingMode = effectiveMode.name,
                    tags = preSleepTags
                )
            )

            SmartAlarmScheduler.scheduleExactAlarm(this@SleepTrackingService, targetMs, activeSessionId)

            val motion = MotionAnalyzer(this@SleepTrackingService) { value ->
                synchronized(samplesLock) { motionSamples.add(value) }
                _liveState.value = _liveState.value.copy(latestMovement = value)
            }
            if (effectiveMode != TrackingMode.MICROPHONE) {
                motion.start()
                motionAnalyzer = motion
            }

            var micStarted = false
            if (effectiveMode != TrackingMode.ACCELEROMETER && hasMicPermission) {
                val mic = MicrophoneAnalyzer(
                    onSample = { db, snore ->
                        synchronized(samplesLock) {
                            audioDbSamples.add(db)
                            snoreSamples.add(snore)
                        }
                        _liveState.value = _liveState.value.copy(latestAudioDb = db)
                    },
                    eventDetector = eventDetector,
                    shouldRecordClips = {
                        // Pause event clip capture while ambient sleep sound is playing to prevent false triggers
                        recordClipsEnabled && !AmbientSoundPlayer.state.value.isPlaying
                    },
                    onClipRecorded = { recorded ->
                        serviceScope.launch(Dispatchers.IO) {
                            saveAudioClip(recorded)
                        }
                    }
                )
                micStarted = mic.start(serviceScope)
                micAnalyzer = mic
            }

            _liveState.value = LiveTrackingState(
                isTracking = true,
                sessionId = activeSessionId,
                startTimeMillis = now,
                targetAlarmMillis = targetMs,
                wakeWindowMinutes = windowMin,
                trackingMode = effectiveMode,
                currentStage = SleepStage.AWAKE,
                micActive = micStarted,
                recordingClipsEnabled = recordClipsEnabled && micStarted
            )

            var secondTick = 0
            while (isActive) {
                delay(1_000L)
                secondTick++

                // Update live sparkline every 2 seconds
                if (secondTick % 2 == 0) {
                    val m = _liveState.value.latestMovement
                    val a = ((_liveState.value.latestAudioDb + 75f) / 55f).coerceIn(0f, 1f)
                    val combined = when (effectiveMode) {
                        TrackingMode.ACCELEROMETER -> m
                        TrackingMode.MICROPHONE -> a
                        TrackingMode.HYBRID -> maxOf(m, a * 0.85f)
                    }
                    val updated = (_liveState.value.recentSignals + combined).takeLast(36)
                    _liveState.value = _liveState.value.copy(recentSignals = updated)
                }

                // Flush a classified epoch every 60 seconds
                if (secondTick % 60 == 0) {
                    flushEpoch()
                }
            }
        }
    }

    private suspend fun flushEpoch() {
        val avgMotion: Float
        val avgAudioDb: Float
        val maxSnore: Float
        synchronized(samplesLock) {
            avgMotion = if (motionSamples.isNotEmpty()) motionSamples.average().toFloat() else 0f
            avgAudioDb = if (audioDbSamples.isNotEmpty()) audioDbSamples.average().toFloat() else -60f
            maxSnore = snoreSamples.maxOrNull() ?: 0f
            motionSamples.clear()
            audioDbSamples.clear()
            snoreSamples.clear()
        }

        val stage = classifier.classifyEpoch(
            SignalSample(
                movementIndex = avgMotion,
                audioEnergyDb = avgAudioDb,
                snoreLikelihood = maxSnore
            ),
            trackingMode
        )

        if (maxSnore >= 0.72f) {
            snoreEventsCount++
        }

        when (stage) {
            SleepStage.DEEP -> deepMinutes++
            SleepStage.LIGHT -> lightMinutes++
            SleepStage.AWAKE -> awakeMinutes++
        }
        stageHistory.add(stage)

        val now = System.currentTimeMillis()
        if (activeSessionId > 0L) {
            repository.addEpoch(
                SleepEpochEntity(
                    sessionId = activeSessionId,
                    timestampMillis = now,
                    movementIndex = avgMotion,
                    audioEnergyDb = avgAudioDb,
                    snoreLikelihood = maxSnore,
                    stage = stage
                )
            )
        }

        _liveState.value = _liveState.value.copy(
            currentStage = stage,
            snoreEvents = snoreEventsCount,
            epochCount = stageHistory.size
        )

        if (!alarmAlreadyFired) {
            val decision = evaluator.shouldTriggerWake(
                nowMillis = now,
                targetAlarmMillis = targetAlarmMillis,
                wakeWindowMinutes = wakeWindowMinutes,
                recentStages = stageHistory
            )
            if (decision.shouldWake) {
                alarmAlreadyFired = true
                _liveState.value = _liveState.value.copy(alarmTriggered = true)
                if (!decision.isLightAlarm) {
                    SmartAlarmScheduler.cancelAlarm(this)
                }
                AlarmReceiver.triggerAlarmUi(
                    context = this,
                    sessionId = activeSessionId,
                    reason = decision.reason,
                    isLightAlarm = decision.isLightAlarm
                )
            }
        }
    }

    private suspend fun saveAudioClip(event: RecordedAudioEvent) {
        val sessionId = activeSessionId
        if (sessionId <= 0L) return
        val clipsDir = File(filesDir, "audio_clips").apply { mkdirs() }
        val fileName = "clip_${sessionId}_${event.timestampMillis}_${event.eventType.name.lowercase()}.wav"
        val file = File(clipsDir, fileName)
        try {
            WavClipWriter.writeWavFile(file, event.samples, 16_000)
            repository.addAudioClip(
                AudioClipEntity(
                    sessionId = sessionId,
                    timestampMillis = event.timestampMillis,
                    durationMillis = event.durationMillis,
                    eventType = event.eventType.name,
                    peakDb = event.peakDb,
                    filePath = file.absolutePath
                )
            )
            clipsRecordedCount++
            if (event.eventType == AudioEventType.SNORE) {
                snoreEventsCount++
            }
            _liveState.value = _liveState.value.copy(
                clipsRecorded = clipsRecordedCount,
                snoreEvents = snoreEventsCount
            )
        } catch (_: Throwable) {
            try { file.delete() } catch (_: Throwable) {}
        }
    }

    private fun stopAndFinalizeSession(reason: String, openSummary: Boolean) {
        trackingJob?.cancel()
        trackingJob = null

        motionAnalyzer?.stop()
        motionAnalyzer = null
        micAnalyzer?.stop()
        micAnalyzer = null

        val sessionId = activeSessionId
        val now = System.currentTimeMillis()

        // Run final persistence on background scope before stopping service
        CoroutineScope(Dispatchers.IO).launch {
            if (sessionId > 0L) {
                val existing = repository.getSessionById(sessionId)
                if (existing != null && existing.endTimeMillis == null) {
                    val totalMin = maxOf(1, ((now - existing.startTimeMillis) / 60_000L).toInt())
                    val deep = if (deepMinutes + lightMinutes + awakeMinutes > 0) deepMinutes else (totalMin * 0.2f).toInt()
                    val awake = if (deepMinutes + lightMinutes + awakeMinutes > 0) awakeMinutes else maxOf(0, totalMin - (totalMin * 0.9f).toInt())
                    val light = if (deepMinutes + lightMinutes + awakeMinutes > 0) lightMinutes else maxOf(0, totalMin - deep - awake)
                    val score = SleepScoreCalculator.calculateScore(deep, light, awake, goalHours)

                    repository.updateSession(
                        existing.copy(
                            endTimeMillis = now,
                            triggeredAtMillis = existing.triggeredAtMillis ?: now,
                            wakeReason = existing.wakeReason.ifBlank { reason },
                            sleepScore = score,
                            deepSleepMinutes = deep,
                            lightSleepMinutes = light,
                            awakeMinutes = awake,
                            snoreEventsCount = snoreEventsCount
                        )
                    )
                }
            }
            SmartAlarmScheduler.cancelAlarm(this@SleepTrackingService)
            _liveState.value = LiveTrackingState()
            if (openSummary && sessionId > 0L) {
                val intent = Intent(this@SleepTrackingService, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_OPEN_SESSION_ID, sessionId)
                }
                startActivity(intent)
            }
        }

        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SleepPulse:TrackingWakeLock")?.apply {
            setReferenceCounted(false)
            acquire(14 * 60 * 60 * 1000L) // max 14h safety timeout
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Throwable) {
        }
        wakeLock = null
    }

    private fun buildNotification(targetMs: Long, windowMin: Int): android.app.Notification {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val startStr = fmt.format(Date(targetMs - windowMin * 60_000L))
        val endStr = fmt.format(Date(targetMs))
        val text = if (windowMin > 0) {
            "Smart alarm window $startStr – $endStr"
        } else {
            "Alarm set for $endStr"
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SleepTrackingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, SleepPulseApp.CHANNEL_TRACKING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("SleepPulse is tracking your sleep")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    override fun onDestroy() {
        trackingJob?.cancel()
        motionAnalyzer?.stop()
        micAnalyzer?.stop()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.sleeppulse.app.TRACKING_START"
        const val ACTION_STOP = "com.sleeppulse.app.TRACKING_STOP"
        const val EXTRA_TARGET_ALARM = "extra_target_alarm"
        const val EXTRA_WAKE_WINDOW = "extra_wake_window"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_TAGS = "extra_tags"
        const val EXTRA_REASON = "extra_reason"
        const val NOTIFICATION_ID = 7001

        private val _liveState = MutableStateFlow(LiveTrackingState())
        val liveState: StateFlow<LiveTrackingState> = _liveState.asStateFlow()

        fun start(
            context: Context,
            targetAlarmMillis: Long,
            wakeWindowMinutes: Int,
            mode: TrackingMode,
            tags: String
        ) {
            val intent = Intent(context, SleepTrackingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TARGET_ALARM, targetAlarmMillis)
                putExtra(EXTRA_WAKE_WINDOW, wakeWindowMinutes)
                putExtra(EXTRA_MODE, mode.name)
                putExtra(EXTRA_TAGS, tags)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context, reason: String = "Ended manually") {
            val intent = Intent(context, SleepTrackingService::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_REASON, reason)
            }
            context.startService(intent)
        }
    }
}
