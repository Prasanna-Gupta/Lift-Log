package com.asur.gymapp.notifications

import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NotificationPrefsTest {

    @Test
    fun formatsPostgresTimesAsClockTimes() {
        assertEquals("8:00 PM", formatTimeOfDay("20:00:00"))
        assertEquals("9:00 PM", formatTimeOfDay("21:00"))
        assertEquals("10:30 PM", formatTimeOfDay("22:30:00"))
        assertEquals("7:00 AM", formatTimeOfDay("07:00:00"))
        assertEquals("12:00 AM", formatTimeOfDay("00:00:00"))
        assertEquals("12:15 PM", formatTimeOfDay("12:15:00"))
    }

    @Test
    fun parsesAndWritesTimes() {
        assertEquals(22 to 30, parseTimeOfDay("22:30:00"))
        assertEquals(7 to 0, parseTimeOfDay("07:00"))
        assertEquals(20 to 0, parseTimeOfDay("garbage"))
        assertEquals(20 to 0, parseTimeOfDay("25:00"))
        assertEquals("07:05:00", timeOfDayString(7, 5))
        assertEquals("21:00:00", timeOfDayString(21, 0))
    }

    @Test
    fun defaultsMatchTheMigration() {
        val p = NotificationPrefs()
        assertEquals("20:00:00", p.workout_reminder_time)
        assertEquals("21:00:00", p.meal_reminder_time)
        assertEquals("22:30:00", p.quiet_start)
        assertEquals("07:00:00", p.quiet_end)
        assertTrue(p.workout_reminder && p.meal_reminder && p.streaks && p.quiet_hours)
    }

    @Test
    fun saveSendsEveryColumnEvenAtItsDefault() {
        // Switching a type back on must reach the server: an upsert that
        // leaves the column out would keep it off.
        val json = prefsJson(NotificationPrefs(streaks = true), userId = "u1")
        val columns = setOf(
            "user_id", "workout_reminder", "workout_reminder_time", "meal_reminder", "meal_reminder_time",
            "streaks", "personal_records", "weekly_recap", "friend_activity", "friend_highlights",
            "group_joins", "leaderboard", "quiet_hours", "quiet_start", "quiet_end",
        )
        assertEquals(columns, json.keys)
        assertEquals(true, json["streaks"]!!.jsonPrimitive.boolean)
        assertEquals("u1", json["user_id"]!!.jsonPrimitive.content)
    }
}
