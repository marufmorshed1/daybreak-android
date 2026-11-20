package com.daybreak.alarm.ringing

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.alarms.AlarmActionReceiver
import com.daybreak.alarm.alarms.AlarmScheduler
import com.daybreak.alarm.data.AlarmStore
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AlarmRingingActivity : ComponentActivity() {
    private var alarmId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true); setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        setContent { RingingScreen(alarmId?.let { id -> AlarmStore.read(this).firstOrNull { it.id == id }?.label } ?: "Snoozed alarm", ::stopAlarm, ::snoozeAlarm) }
    }

    private fun stopAlarm() {
        sendAction(AlarmActionReceiver.ACTION_STOP)
        finishAndRemoveTask()
    }

    private fun snoozeAlarm() {
        sendAction(AlarmActionReceiver.ACTION_SNOOZE)
        finishAndRemoveTask()
    }

    private fun sendAction(action: String) {
        val intent = android.content.Intent(this, AlarmActionReceiver::class.java).apply {
            this.action = action
            alarmId?.let { putExtra(AlarmScheduler.EXTRA_ALARM_ID, it) }
        }
        sendBroadcast(intent)
    }
}

@Composable
private fun RingingScreen(label: String, onStop: () -> Unit, onSnooze: () -> Unit) {
    val time by produceState(LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm"))) {
        while (true) { value = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm")); delay(1_000) }
    }
    Surface(color = Color(0xFF34483D), modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(72.dp).background(Color(0x22FFFFFF), CircleShape), contentAlignment = Alignment.Center) {
                Text("☼", color = Color(0xFFE9CB94), fontSize = 34.sp)
            }
            Spacer(Modifier.height(24.dp))
            Text("DAYBREAK", color = Color(0xFFD2DCCD), fontSize = 11.sp, letterSpacing = 3.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            Text(time, color = Color(0xFFF8F6EE), fontSize = 94.sp, fontFamily = FontFamily.Serif, letterSpacing = (-4).sp)
            Spacer(Modifier.height(10.dp))
            Text(label.ifBlank { "Wake up" }, color = Color.White, fontSize = 26.sp, fontFamily = FontFamily.Serif)
            Spacer(Modifier.height(8.dp))
            Text("A new day is waiting.", color = Color(0xFFC5D2C4), fontSize = 14.sp)
            Spacer(Modifier.height(42.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onStop, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF4F1E7), contentColor = Color(0xFF34483D))) {
                    Text("Stop alarm", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                }
                TextButton(onClick = onSnooze) { Text("Snooze", color = Color(0xFFF8F6EE)) }
            }
        }
    }
}
