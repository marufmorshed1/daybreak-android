package com.daybreak.alarm.data

import android.content.Context
import com.daybreak.alarm.model.AlarmSchedule
import org.json.JSONArray
import org.json.JSONObject

object AlarmStore {
    private const val PREFS = "daybreak_private"
    private const val KEY_ALARMS = "alarm_data"
    private const val KEY_OWNER = "local_owner_uid"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun read(context: Context): List<AlarmSchedule> {
        val raw = prefs(context).getString(KEY_ALARMS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.toAlarm() }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun write(context: Context, alarms: List<AlarmSchedule>) {
        val array = JSONArray()
        alarms.forEach { alarm -> array.put(alarm.toJson()) }
        prefs(context).edit().putString(KEY_ALARMS, array.toString()).apply()
    }

    fun ownerUid(context: Context): String? = prefs(context).getString(KEY_OWNER, null)

    fun setOwnerUid(context: Context, uid: String?) {
        prefs(context).edit().putString(KEY_OWNER, uid).apply()
    }

    private fun AlarmSchedule.toJson() = JSONObject().apply {
        put("id", id); put("hour", hour); put("minute", minute); put("label", label)
        put("days", JSONArray(days)); put("enabled", enabled); put("tone", tone)
        put("snoozeMinutes", snoozeMinutes); put("vibrate", vibrate)
        put("gentleRise", gentleRise); put("updatedAt", updatedAt)
    }

    private fun JSONObject.toAlarm(): AlarmSchedule? = runCatching {
        val daysJson = optJSONArray("days") ?: JSONArray()
        val days = (0 until daysJson.length()).map { daysJson.optInt(it) }.filter { it in 1..7 }.distinct()
        AlarmSchedule(
            id = getString("id"), hour = getInt("hour"), minute = getInt("minute"),
            label = optString("label", "Alarm").take(64), days = days,
            enabled = optBoolean("enabled", true), tone = optString("tone", "Dawn"),
            snoozeMinutes = optInt("snoozeMinutes", 9).coerceIn(5, 15),
            vibrate = optBoolean("vibrate", true), gentleRise = optBoolean("gentleRise", true),
            updatedAt = optLong("updatedAt", 0L),
        ).takeIf { it.hour in 0..23 && it.minute in 0..59 }
    }.getOrNull()
}
