package com.daybreak.alarm.ringing

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.daybreak.alarm.R
import com.daybreak.alarm.alarms.AlarmActionReceiver
import com.daybreak.alarm.alarms.AlarmScheduler
import com.daybreak.alarm.data.AlarmStore
import com.daybreak.alarm.model.AlarmSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlarmAudioService : Service() {
    private var ringtone: Ringtone? = null
    private var volumeJob: Job? = null
    private var vibrator: Vibrator? = null

    override fun onCreate() {
        super.onCreate()
        createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID)
        val alarm = id?.let { AlarmStore.read(this).firstOrNull { item -> item.id == it } }
        val launchIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, id)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val content = PendingIntent.getActivity(this, 7101, launchIntent, pendingFlags())
        val notification = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_daybreak)
            .setContentTitle(alarm?.label?.ifBlank { "Daybreak alarm" } ?: "Daybreak alarm")
            .setContentText("Your alarm is ringing")
            .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC)
            .setPriority(Notification.PRIORITY_MAX).setOngoing(true).setAutoCancel(false)
            .setFullScreenIntent(content, true).setContentIntent(content)
            .addAction(R.drawable.ic_daybreak, "Stop", actionPending(id, AlarmActionReceiver.ACTION_STOP, 7102))
            .addAction(R.drawable.ic_daybreak, "Snooze", actionPending(id, AlarmActionReceiver.ACTION_SNOOZE, 7103))
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else startForeground(NOTIFICATION_ID, notification)
        startRinging(alarm)
        return START_NOT_STICKY
    }

    private fun actionPending(id: String?, action: String, request: Int): PendingIntent {
        val intent = Intent(this, AlarmActionReceiver::class.java).apply {
            this.action = action
            if (id != null) putExtra(AlarmScheduler.EXTRA_ALARM_ID, id)
        }
        return PendingIntent.getBroadcast(this, request, intent, pendingFlags())
    }

    private fun startRinging(alarm: AlarmSchedule?) {
        stopAudio()
        val type = when (alarm?.tone) {
            "Soft chime" -> RingtoneManager.TYPE_NOTIFICATION
            "Birdsong" -> RingtoneManager.TYPE_RINGTONE
            else -> RingtoneManager.TYPE_ALARM
        }
        val uri = RingtoneManager.getDefaultUri(type) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
            audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && alarm?.gentleRise == true) volume = 0.15f
            play()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            vibrator = getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            val legacyVibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            vibrator = legacyVibrator
        }
        if (alarm?.vibrate != false) {
            val pattern = longArrayOf(0, 650, 300, 650, 700)
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && alarm?.gentleRise == true) {
            volumeJob = CoroutineScope(Dispatchers.Main).launch {
                for (step in 1..8) { delay(2_000); ringtone?.volume = 0.15f + step * 0.10625f }
            }
        }
    }

    private fun stopAudio() {
        volumeJob?.cancel(); volumeJob = null
        ringtone?.stop(); ringtone = null
        vibrator?.cancel(); vibrator = null
    }

    override fun onDestroy() { stopAudio(); stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "active_alarm"
        private const val NOTIFICATION_ID = 8201
        private fun pendingFlags() = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(CHANNEL, "Ringing alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Shows an alarm when it is ringing"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }
}
