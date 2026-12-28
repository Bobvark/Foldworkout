package com.foldworkout.app.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import com.foldworkout.app.FoldWorkoutApp
import com.foldworkout.app.MainActivity
import com.foldworkout.app.data.local.entity.WorkoutAlarmEntity
import com.foldworkout.app.domain.logic.RoastGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

object WorkoutAlarmScheduler {

    const val ACTION_WORKOUT_ALARM = "com.foldworkout.app.action.WORKOUT_ALARM"
    const val EXTRA_ALARM_ID = "extra_alarm_id"

    fun schedule(context: Context, alarm: WorkoutAlarmEntity) {
        if (!alarm.enabled) {
            cancel(context, alarm.id)
            return
        }
        val nextTriggerMs = computeNextTriggerEpochMs(alarm) ?: return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(context, WorkoutAlarmReceiver::class.java).apply {
            action = ACTION_WORKOUT_ALARM
            putExtra(EXTRA_ALARM_ID, alarm.id)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarm.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            alarm.id.toInt() + 10000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        if (canExact) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(nextTriggerMs, showIntent), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTriggerMs, pi)
        }
    }

    fun cancel(context: Context, alarmId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WorkoutAlarmReceiver::class.java).apply {
            action = ACTION_WORKOUT_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    private fun computeNextTriggerEpochMs(alarm: WorkoutAlarmEntity): Long? {
        val allowedDays = alarm.daysCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
            .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }

        val now = ZonedDateTime.now(ZoneId.systemDefault())
        for (offset in 0..7) {
            val candidate = now.plusDays(offset.toLong())
                .withHour(alarm.hour)
                .withMinute(alarm.minute)
                .withSecond(0)
                .withNano(0)
            if (candidate.dayOfWeek.value in allowedDays && candidate.isAfter(now)) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }
}

class WorkoutAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as FoldWorkoutApp
        val db = app.database

        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
                    intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
                ) {
                    db.workoutAlarmDao().getAllEnabled().forEach {
                        WorkoutAlarmScheduler.schedule(context, it)
                    }
                    return@launch
                }

                val alarmId = intent.getLongExtra(WorkoutAlarmScheduler.EXTRA_ALARM_ID, -1L)
                val alarm = if (alarmId > 0) db.workoutAlarmDao().getById(alarmId) else null
                if (alarm != null && alarm.enabled) {
                    WorkoutAlarmScheduler.schedule(context, alarm)
                }

                val today = LocalDate.now().toString()
                val workedToday = db.workoutLogDao().getLogsSince(today)
                    .any { it.date == today && it.circuitLabel != "FitbodSeed" && it.circuitLabel != "MockSeed" }

                if (!workedToday) {
                    val roast = RoastGenerator.randomRoast()
                    showRoastNotification(context, alarm?.label ?: "Workout Alarm", roast)
                    speakRoast(context, roast)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showRoastNotification(context: Context, label: String, roast: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "workout_roast_alarm_channel"
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val channel = NotificationChannel(
            channelId,
            "Workout Roast Alarms",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Wake-up and workout accountability roast alarms"
            enableVibration(true)
            setSound(alarmSound, null)
        }
        nm.createNotificationChannel(channel)

        val openIntent = PendingIntent.getActivity(
            context,
            501,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(label)
            .setContentText(roast)
            .setStyle(NotificationCompat.BigTextStyle().bigText(roast))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(alarmSound)
            .setVibrate(longArrayOf(0, 400, 200, 400, 200, 600))
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_play, "I'm Up — Start Workout", openIntent)
            .setAutoCancel(true)
            .build()

        nm.notify((System.currentTimeMillis() % 10000).toInt() + 3000, notification)
    }

    private fun speakRoast(context: Context, roast: String) {
        val intent = Intent(context.applicationContext, RoastSpeakerService::class.java).apply {
            putExtra(RoastSpeakerService.EXTRA_ROAST_TEXT, roast)
        }
        context.applicationContext.startService(intent)
    }
}

class RoastSpeakerService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val EXTRA_ROAST_TEXT = "extra_roast_text"
    }

    private var tts: TextToSpeech? = null
    private var pendingText: String = ""
    private var ttsReady = false
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        tts = TextToSpeech(this, this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val text = intent?.getStringExtra(EXTRA_ROAST_TEXT).orEmpty()
        if (text.isNotBlank()) {
            pendingText = text
            if (ttsReady) {
                speakNow(text)
            }
        } else {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    abandonFocus()
                    stopSelf()
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    abandonFocus()
                    stopSelf()
                }
            })
            ttsReady = true
            if (pendingText.isNotBlank()) {
                speakNow(pendingText)
            }
        } else {
            stopSelf()
        }
    }

    private fun speakNow(text: String) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .build()
        focusRequest = req
        audioManager.requestAudioFocus(req)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "roast_${System.currentTimeMillis()}")
    }

    private fun abandonFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    override fun onDestroy() {
        abandonFocus()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
