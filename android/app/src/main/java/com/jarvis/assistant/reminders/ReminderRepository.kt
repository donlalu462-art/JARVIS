package com.jarvis.assistant.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jarvis.assistant.model.ReminderItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class ReminderRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("jarvis_reminders_prefs", Context.MODE_PRIVATE)

    fun loadAll(): List<ReminderItem> {
        val raw = prefs.getString(KEY_ITEMS, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ReminderItem(
                            id = obj.getLong("id"),
                            title = obj.getString("title"),
                            timeLabel = obj.optString("timeLabel", "Today"),
                            triggerAtMillis = obj.optLong("triggerAtMillis", System.currentTimeMillis()),
                            isDone = obj.optBoolean("isDone", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addReminder(title: String, timeLabel: String): List<ReminderItem> {
        val id = System.currentTimeMillis()
        val triggerMillis = estimateTriggerMillis(timeLabel)
        val item = ReminderItem(
            id = id,
            title = title.trim(),
            timeLabel = timeLabel.trim().ifBlank { "Today" },
            triggerAtMillis = triggerMillis,
            isDone = false
        )
        val updated = listOf(item) + loadAll()
        saveAll(updated)
        scheduleAlarm(item)
        return updated
    }

    fun toggleDone(id: Long): List<ReminderItem> {
        val updated = loadAll().map {
            if (it.id == id) it.copy(isDone = !it.isDone) else it
        }
        saveAll(updated)
        return updated
    }

    fun deleteReminder(id: Long): List<ReminderItem> {
        val updated = loadAll().filterNot { it.id == id }
        saveAll(updated)
        cancelAlarm(id)
        return updated
    }

    private fun saveAll(items: List<ReminderItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("timeLabel", item.timeLabel)
                    put("triggerAtMillis", item.triggerAtMillis)
                    put("isDone", item.isDone)
                }
            )
        }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply()
    }

    private fun scheduleAlarm(item: ReminderItem) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, item.title)
            putExtra(ReminderReceiver.EXTRA_TIME, item.timeLabel)
            putExtra(ReminderReceiver.EXTRA_ID, item.id)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(context, item.id.toInt(), intent, flags)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtMillis, pendingIntent)
            }
        }
    }

    private fun cancelAlarm(id: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(context, id.toInt(), intent, flags)
        alarmManager.cancel(pendingIntent)
    }

    private fun estimateTriggerMillis(timeLabel: String): Long {
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE).find(timeLabel)
        val cal = Calendar.getInstance()
        if (match == null) {
            cal.add(Calendar.MINUTE, 15)
            return cal.timeInMillis
        }
        var hour = match.groupValues[1].toIntOrNull() ?: 9
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val amPm = match.groupValues[3].lowercase()
        if (amPm == "pm" && hour < 12) hour += 12
        if (amPm == "am" && hour == 12) hour = 0

        cal.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        cal.set(Calendar.MINUTE, minute.coerceIn(0, 59))
        cal.set(Calendar.SECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    companion object {
        private const val KEY_ITEMS = "reminders_json"
    }
}
