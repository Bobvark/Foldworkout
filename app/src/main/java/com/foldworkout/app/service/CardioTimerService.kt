package com.foldworkout.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.foldworkout.app.MainActivity
import com.foldworkout.app.domain.model.CardioInterval
import com.foldworkout.app.domain.model.CardioPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.Locale

data class CardioTimerState(
    val isActive: Boolean = false,
    val isRunning: Boolean = false,
    val isCompleted: Boolean = false,
    val machineName: String = "",
    val intervals: List<CardioInterval> = emptyList(),
    val currentIndex: Int = 0,
    val remainingSeconds: Int = 0,
    val totalElapsedSeconds: Int = 0
) {
    val currentInterval: CardioInterval?
        get() = intervals.getOrNull(currentIndex)
    val nextInterval: CardioInterval?
        get() = intervals.getOrNull(currentIndex + 1)
}

object CardioTimerStateHolder {
    private val _state = MutableStateFlow(CardioTimerState())
    val state: StateFlow<CardioTimerState> = _state.asStateFlow()

    fun update(transform: (CardioTimerState) -> CardioTimerState) {
        _state.value = transform(_state.value)
    }

    fun reset() {
        _state.value = CardioTimerState()
    }
}

class CardioTimerService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val CHANNEL_ID = "cardio_timer_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.foldworkout.app.action.CARDIO_START"
        const val ACTION_TOGGLE_PAUSE = "com.foldworkout.app.action.CARDIO_TOGGLE_PAUSE"
        const val ACTION_NEXT = "com.foldworkout.app.action.CARDIO_NEXT"
        const val ACTION_SKIP = "com.foldworkout.app.action.CARDIO_SKIP"

        const val EXTRA_PLAN_JSON = "extra_plan_json"
        const val EXTRA_TTS_ENABLED = "extra_tts_enabled"
        const val EXTRA_BEEPS_ENABLED = "extra_beeps_enabled"

        fun start(context: Context, plan: CardioPlan, ttsEnabled: Boolean, beepsEnabled: Boolean) {
            val intent = Intent(context, CardioTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PLAN_JSON, Json.encodeToString(CardioPlan.serializer(), plan))
                putExtra(EXTRA_TTS_ENABLED, ttsEnabled)
                putExtra(EXTRA_BEEPS_ENABLED, beepsEnabled)
            }
            context.startForegroundService(intent)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, CardioTimerService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsEnabled = true
    private var beepsEnabled = true
    private var toneGenerator: ToneGenerator? = null
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createNotificationChannel()
        tts = TextToSpeech(this, this)
        toneGenerator = runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, 100)
        }.getOrNull()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    abandonAudioFocus()
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    abandonAudioFocus()
                }
            })
            ttsReady = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val jsonStr = intent.getStringExtra(EXTRA_PLAN_JSON)
                ttsEnabled = intent.getBooleanExtra(EXTRA_TTS_ENABLED, true)
                beepsEnabled = intent.getBooleanExtra(EXTRA_BEEPS_ENABLED, true)
                if (jsonStr != null) {
                    val plan = Json.decodeFromString(CardioPlan.serializer(), jsonStr)
                    startWorkout(plan)
                }
            }
            ACTION_TOGGLE_PAUSE -> togglePause()
            ACTION_NEXT -> advanceInterval(manual = true)
            ACTION_SKIP -> skipAndStop()
        }
        return START_NOT_STICKY
    }

    private fun startWorkout(plan: CardioPlan) {
        val first = plan.intervals.firstOrNull()
        if (first == null) {
            stopSelf()
            return
        }
        CardioTimerStateHolder.update {
            CardioTimerState(
                isActive = true,
                isRunning = true,
                isCompleted = false,
                machineName = plan.machineName,
                intervals = plan.intervals,
                currentIndex = 0,
                remainingSeconds = first.durationSeconds,
                totalElapsedSeconds = 0
            )
        }
        acquireWakeLock()
        startForeground(NOTIFICATION_ID, buildNotification(CardioTimerStateHolder.state.value))
        announceIntervalStart(first)
        startTicker()
    }

    private fun togglePause() {
        val current = CardioTimerStateHolder.state.value
        if (!current.isActive || current.isCompleted) return
        val nextRunning = !current.isRunning
        CardioTimerStateHolder.update { it.copy(isRunning = nextRunning) }
        if (nextRunning) {
            acquireWakeLock()
            startTicker()
        } else {
            timerJob?.cancel()
            releaseWakeLock()
        }
        updateNotification()
    }

    private fun startTicker() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (true) {
                delay(1000L)
                val state = CardioTimerStateHolder.state.value
                if (!state.isRunning || !state.isActive || state.isCompleted) break

                val nextRemaining = state.remainingSeconds - 1
                val nextElapsed = state.totalElapsedSeconds + 1

                if (nextRemaining in 1..3) {
                    playCountdownBeep()
                    if (nextRemaining == 3) {
                        val nextName = state.nextInterval?.phase?.badgeText ?: "Finish"
                        speak("$nextName in 3, 2, 1")
                    }
                }

                if (nextRemaining <= 0) {
                    advanceInterval(manual = false)
                } else {
                    CardioTimerStateHolder.update {
                        it.copy(
                            remainingSeconds = nextRemaining,
                            totalElapsedSeconds = nextElapsed
                        )
                    }
                    updateNotification()
                }
            }
        }
    }

    private fun advanceInterval(manual: Boolean) {
        val state = CardioTimerStateHolder.state.value
        val nextIndex = state.currentIndex + 1
        if (nextIndex >= state.intervals.size) {
            timerJob?.cancel()
            releaseWakeLock()
            playTransitionBeep()
            speak("Cardio finisher complete. Great job!")
            CardioTimerStateHolder.update {
                it.copy(
                    isRunning = false,
                    isCompleted = true,
                    remainingSeconds = 0
                )
            }
            updateNotification()
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
            return
        }

        val nextInterval = state.intervals[nextIndex]
        CardioTimerStateHolder.update {
            it.copy(
                currentIndex = nextIndex,
                remainingSeconds = nextInterval.durationSeconds,
                totalElapsedSeconds = if (manual) it.totalElapsedSeconds else it.totalElapsedSeconds + 1
            )
        }
        playTransitionBeep()
        announceIntervalStart(nextInterval)
        updateNotification()
    }

    private fun skipAndStop() {
        timerJob?.cancel()
        releaseWakeLock()
        CardioTimerStateHolder.update {
            it.copy(
                isActive = false,
                isRunning = false,
                isCompleted = true
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun announceIntervalStart(interval: CardioInterval) {
        val cues = listOfNotNull(
            interval.speedCue.takeIf { it.isNotBlank() },
            interval.inclineCue.takeIf { it.isNotBlank() }?.let { "incline $it" },
            interval.resistanceCue.takeIf { it.isNotBlank() }?.let { "resistance $it" }
        ).joinToString(", ")
        val text = if (cues.isNotBlank()) {
            "Switch to ${interval.label}. $cues"
        } else {
            "Switch to ${interval.label}"
        }
        speak(text)
    }

    private fun speak(text: String) {
        if (!ttsEnabled || !ttsReady) return
        requestAudioFocusDuck()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cardio_${System.currentTimeMillis()}")
    }

    private fun playCountdownBeep() {
        if (!beepsEnabled) return
        toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
    }

    private fun playTransitionBeep() {
        if (!beepsEnabled) return
        toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 250)
    }

    private fun requestAudioFocusDuck() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .build()
        focusRequest = req
        audioManager.requestAudioFocus(req)
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FoldWorkout::CardioTimerWakeLock").apply {
            acquire(60 * 60 * 1000L) // 1 hour max safety cap
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        wakeLock = null
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(CardioTimerStateHolder.state.value))
        PhoneWearSyncManager.pushCardioTick(this, CardioTimerStateHolder.state.value)
    }

    private fun buildNotification(state: CardioTimerState): Notification {
        val interval = state.currentInterval
        val mins = state.remainingSeconds / 60
        val secs = state.remainingSeconds % 60
        val timeText = String.format(Locale.US, "%02d:%02d", mins, secs)

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CardioTimerService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, CardioTimerService::class.java).apply { action = ACTION_NEXT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val skipIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, CardioTimerService::class.java).apply { action = ACTION_SKIP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (interval != null) {
            "${interval.phase.badgeText} • $timeText"
        } else {
            state.machineName
        }
        val subtitle = interval?.let {
            listOfNotNull(
                it.label,
                it.speedCue.takeIf { s -> s.isNotBlank() },
                it.inclineCue.takeIf { s -> s.isNotBlank() }?.let { inc -> "Inc $inc" },
                it.resistanceCue.takeIf { s -> s.isNotBlank() }?.let { res -> "Res $res" }
            ).joinToString(" • ")
        } ?: state.machineName

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText(state.machineName)
            .setContentIntent(openIntent)
            .setOngoing(state.isRunning)
            .setOnlyAlertOnce(true)
            .addAction(
                if (state.isRunning) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (state.isRunning) "Pause" else "Resume",
                toggleIntent
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Skip", skipIntent)
            .setStyle(MediaStyle().setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Cardio Interval Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent cardio interval timer and audio cues"
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        timerJob?.cancel()
        releaseWakeLock()
        abandonAudioFocus()
        tts?.stop()
        tts?.shutdown()
        toneGenerator?.release()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
