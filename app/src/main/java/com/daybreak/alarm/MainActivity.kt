package com.daybreak.alarm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.daybreak.alarm.data.AlarmRepository
import com.daybreak.alarm.ui.DaybreakScreen
import com.daybreak.alarm.ui.DaybreakTheme

class MainActivity : ComponentActivity() {
    private lateinit var repository: AlarmRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = DaybreakApplication.repository(this)
        setContent { DaybreakTheme { DaybreakScreen(repository, this) } }
    }
}
