package com.daybreak.alarm.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.daybreak.alarm.DaybreakApplication
import com.daybreak.alarm.data.AlarmStore
import com.daybreak.alarm.model.AlarmSchedule
import com.daybreak.alarm.ringing.AlarmAudioService

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: return
        val snooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE, false)
        val alarm = AlarmStore.read(context).firstOrNull { it.id == id } ?: return
        if (!alarm.enabled && !snooze) return

        if (!snooze) {
            if (alarm.days.isEmpty()) DaybreakApplication.repository(context).setEnabled(id, false)
            else AlarmScheduler.schedule(context, alarm)
        }
        val service = Intent(context, AlarmAudioService::class.java).putExtra(AlarmScheduler.EXTRA_ALARM_ID, id)
        context.startForegroundService(service)
    }
}

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: return
        val alarm = AlarmStore.read(context).firstOrNull { it.id == id }
        when (intent.action) {
            ACTION_STOP -> {
                context.stopService(Intent(context, AlarmAudioService::class.java))
                if (alarm != null && alarm.days.isEmpty()) DaybreakApplication.repository(context).setEnabled(id, false)
            }
            ACTION_SNOOZE -> {
                if (alarm != null) AlarmScheduler.scheduleSnooze(context, alarm)
                context.stopService(Intent(context, AlarmAudioService::class.java))
            }
        }
    }

    companion object {
        const val ACTION_STOP = "com.daybreak.alarm.ACTION_STOP"
        const val ACTION_SNOOZE = "com.daybreak.alarm.ACTION_SNOOZE"
    }
}

class RestoreAlarmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in RESTORE_ACTIONS) return
        val alarms = AlarmStore.read(context)
        alarms.filter { it.enabled }.forEach { AlarmScheduler.schedule(context, it) }
    }

    private companion object {
        val RESTORE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
