package com.daybreak.alarm

import android.app.Application
import android.content.Context
import com.daybreak.alarm.alarms.AlarmScheduler
import com.daybreak.alarm.data.AlarmRepository
import com.daybreak.alarm.data.AlarmStore
import com.daybreak.alarm.ringing.AlarmAudioService

class DaybreakApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AlarmAudioService.createChannel(this)
        repository(this)
        AlarmStore.read(this).filter { it.enabled }.forEach { AlarmScheduler.schedule(this, it) }
    }

    companion object {
        fun repository(context: Context) = AlarmRepository.get(context)
    }
}
