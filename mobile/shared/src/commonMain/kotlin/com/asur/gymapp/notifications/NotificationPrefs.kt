package com.asur.gymapp.notifications

import com.asur.gymapp.core.supabase

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * One row of public.notification_prefs (migration 0008). A user without a row
 * gets these defaults, the same ones the table and the backend use.
 * Times are Postgres `time` values, "HH:MM:SS", in IST like the rest of the app.
 */
@Serializable
data class NotificationPrefs(
    val user_id: String = "",
    val workout_reminder: Boolean = true,
    val workout_reminder_time: String = "20:00:00",
    val meal_reminder: Boolean = true,
    val meal_reminder_time: String = "21:00:00",
    val streaks: Boolean = true,
    val personal_records: Boolean = true,
    val weekly_recap: Boolean = true,
    val friend_activity: Boolean = true,
    val friend_highlights: Boolean = true,
    val group_joins: Boolean = true,
    val leaderboard: Boolean = true,
    val quiet_hours: Boolean = true,
    val quiet_start: String = "22:30:00",
    val quiet_end: String = "07:00:00",
)

suspend fun fetchNotificationPrefs(): NotificationPrefs {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return NotificationPrefs()
    return supabase.postgrest.from("notification_prefs")
        .select { filter { eq("user_id", userId) } }
        .decodeList<NotificationPrefs>()
        .firstOrNull()
        ?: NotificationPrefs(user_id = userId)
}

suspend fun saveNotificationPrefs(prefs: NotificationPrefs) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    supabase.postgrest.from("notification_prefs").upsert(prefsJson(prefs, userId)) {
        onConflict = "user_id"
    }
}

/**
 * Every column spelled out. Encoding the data class would leave out fields
 * still at their default, and an upsert that leaves a column out keeps the
 * old value: switching Streaks back on would never reach the server.
 */
internal fun prefsJson(p: NotificationPrefs, userId: String): JsonObject = buildJsonObject {
    put("user_id", userId)
    put("workout_reminder", p.workout_reminder)
    put("workout_reminder_time", p.workout_reminder_time)
    put("meal_reminder", p.meal_reminder)
    put("meal_reminder_time", p.meal_reminder_time)
    put("streaks", p.streaks)
    put("personal_records", p.personal_records)
    put("weekly_recap", p.weekly_recap)
    put("friend_activity", p.friend_activity)
    put("friend_highlights", p.friend_highlights)
    put("group_joins", p.group_joins)
    put("leaderboard", p.leaderboard)
    put("quiet_hours", p.quiet_hours)
    put("quiet_start", p.quiet_start)
    put("quiet_end", p.quiet_end)
}

/** "20:00:00" or "20:00" -> hour and minute. Anything unreadable gives [fallback]. */
fun parseTimeOfDay(value: String, fallback: Pair<Int, Int> = 20 to 0): Pair<Int, Int> {
    val parts = value.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull()
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return if (h != null && h in 0..23 && m in 0..59) h to m else fallback
}

/** Hour and minute -> "20:00:00", the form Postgres `time` stores. */
fun timeOfDayString(hour: Int, minute: Int): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}:00"

/** "20:00:00" -> "8:00 PM". */
fun formatTimeOfDay(value: String): String {
    val (h, m) = parseTimeOfDay(value)
    return formatClock(h, m)
}

/** 20, 5 -> "8:05 PM". */
fun formatClock(hour: Int, minute: Int): String {
    val suffix = if (hour < 12) "AM" else "PM"
    val h12 = when (val h = hour % 12) { 0 -> 12; else -> h }
    return "$h12:${minute.toString().padStart(2, '0')} $suffix"
}
