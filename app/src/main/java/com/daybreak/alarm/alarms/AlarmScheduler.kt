package com.daybreak.alarm.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.daybreak.alarm.MainActivity
import com.daybreak.alarm.model.AlarmSchedule

object AlarmScheduler {
    const val EXTRA_ALARM_ID = "alarm_id"
    const val EXTRA_SNOOZE = "is_snooze"
    const val ACTION_ALARM = "com.daybreak.alarm.ACTION_RING"
    const val ACTION_SNOOZE_ALARM = "com.daybreak.alarm.ACTION_SNOOZE_RING"

    fun schedule(context: Context, alarm: AlarmSchedule): Boolean {
        val trigger = alarm.nextEpochMillis() ?: run { cancel(context, alarm.id); return false }
        val manager = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) return false
        val showIntent = PendingIntent.getActivity(
            context, requestCode(alarm.id), Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), flags(),
        )
        val pending = PendingIntent.getBroadcast(context, requestCode(alarm.id), alarmIntent(context, alarm.id, false), flags())
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, showIntent), pending)
        return true
    }

    fun scheduleSnooze(context: Context, alarm: AlarmSchedule) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val trigger = System.currentTimeMillis() + alarm.snoozeMinutes * 60_000L
        val intent = alarmIntent(context, alarm.id, true)
        val pending = PendingIntent.getBroadcast(context, requestCode(alarm.id) xor 0x4B1D, intent, flags())
        manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
    }

    fun cancel(context: Context, id: String) {
        val manager = context.getSystemService(AlarmManager::class.java)
        manager.cancel(PendingIntent.getBroadcast(context, requestCode(id), alarmIntent(context, id, false), flags()))
        manager.cancel(PendingIntent.getBroadcast(context, requestCode(id) xor 0x4B1D, alarmIntent(context, id, true), flags()))
    }

    fun cancelAll(context: Context, alarms: List<AlarmSchedule>) = alarms.forEach { cancel(context, it.id) }

    private fun alarmIntent(context: Context, id: String, snooze: Boolean) = Intent(context, AlarmReceiver::class.java).apply {
        action = if (snooze) ACTION_SNOOZE_ALARM else ACTION_ALARM
        putExtra(EXTRA_ALARM_ID, id)
        putExtra(EXTRA_SNOOZE, snooze)
    }

    private fun requestCode(id: String) = id.hashCode() and 0x7fffffff
    private fun flags() = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
}
