package com.asur.gymapp.feed

import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.profile.formatThousands
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** One row of cardio_sessions, as the detail screen reads it. */
@Serializable
data class CardioSessionRow(
    val id: String,
    val user_id: String,
    val activity_type: String,
    val title: String? = null,
    val start_time: String,
    val end_time: String,
    val calories_burned: Int? = null,
    val distance_meters: Double? = null,
    val avg_heart_rate: Int? = null,
    val min_heart_rate: Int? = null,
    val max_heart_rate: Int? = null,
    val date: String,
)

/** Everything the cardio detail screen shows: the session, whose it is, and that person's week. */
data class CardioDetail(
    val session: CardioSessionRow,
    val owner: UserProfileRow?,
    /** The owner's sessions from Monday to Sunday of the session's week, this one included. */
    val week: List<CardioSessionRow>,
)

/** Whether a session reads better as pace (min per km) or speed (km/h). */
enum class CardioPaceKind { PACE, SPEED, NONE }

fun paceKindFor(activityType: String?): CardioPaceKind = when (activityType) {
    "Running", "Treadmill", "Walking", "Hiking" -> CardioPaceKind.PACE
    "Cycling", "Indoor cycling" -> CardioPaceKind.SPEED
    else -> CardioPaceKind.NONE
}

/** The big title: the band's own name for the session, else its type ("Treadmill"). */
fun cardioTitle(session: CardioSessionRow): String =
    session.title?.trim()?.takeIf { it.isNotEmpty() } ?: session.activity_type

@OptIn(ExperimentalTime::class)
private fun parseInstant(iso: String): Instant? = runCatching { Instant.parse(iso) }.getOrNull()

/** Whole seconds between start and end, or 0 when either can't be read or end is first. */
@OptIn(ExperimentalTime::class)
fun sessionSeconds(session: CardioSessionRow): Long {
    val start = parseInstant(session.start_time) ?: return 0
    val end = parseInstant(session.end_time) ?: return 0
    return (end - start).inWholeSeconds.coerceAtLeast(0)
}

/** 2172 -> ("36:12", "min"); 3930 -> ("1:05:30", "h"). */
fun formatClockDuration(seconds: Long): Pair<String, String> {
    val s = seconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) {
        "$h:${m.pad2()}:${sec.pad2()}" to "h"
    } else {
        "$m:${sec.pad2()}" to "min"
    }
}

/** 133 -> "2 h 13 min"; 45 -> "45 min"; 120 -> "2 h". */
fun formatMinutesTotal(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "$m min"
        m == 0 -> "$h h"
        else -> "$h h $m min"
    }
}

/** 4200.0 -> "4.20"; 14630.0 -> "14.6". Two decimals under 10 km, one above. */
fun formatKm(meters: Double): String {
    val km = meters / 1000.0
    return if (km < 10.0) {
        val hundredths = (km * 100).roundToInt()
        "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
    } else {
        val tenths = (km * 10).roundToInt()
        "${tenths / 10}.${tenths % 10}"
    }
}

/** The feed line's shorter distance: "4.2 km", "14.6 km". */
fun formatKmShort(meters: Double): String {
    val tenths = (meters / 100.0).roundToInt()
    return "${tenths / 10}.${tenths % 10} km"
}

/** Seconds per km as 8'37". Null when the distance is too short to mean anything. */
fun formatPace(seconds: Long, meters: Double): String? {
    if (seconds <= 0 || meters < 100.0) return null
    val perKm = (seconds / (meters / 1000.0)).roundToLong()
    // Slower than 60 min/km is a band that kept recording while standing still.
    if (perKm >= 3600) return null
    return "${perKm / 60}'${(perKm % 60).pad2()}\""
}

/** Average km/h with one decimal: "21.9". Null when it can't be worked out. */
fun formatSpeed(seconds: Long, meters: Double): String? {
    if (seconds <= 0 || meters < 100.0) return null
    val tenths = (meters / seconds * 3.6 * 10).roundToInt()
    return "${tenths / 10}.${tenths % 10}"
}

/** One small number tile under the duration. */
data class CardioStat(val value: String, val unit: String, val label: String)

/**
 * The tiles to show, in order. A number the band didn't send is left out
 * rather than shown as 0, so a yoga session may have just calories.
 */
fun cardioStats(session: CardioSessionRow): List<CardioStat> {
    val seconds = sessionSeconds(session)
    val meters = session.distance_meters?.takeIf { it > 0.0 }
    return buildList {
        session.calories_burned?.takeIf { it > 0 }?.let { add(CardioStat(formatThousands(it), "kcal", "Calories")) }
        if (meters != null) {
            add(CardioStat(formatKm(meters), "km", "Distance"))
            when (paceKindFor(session.activity_type)) {
                CardioPaceKind.PACE -> formatPace(seconds, meters)?.let { add(CardioStat(it, "/km", "Avg pace")) }
                CardioPaceKind.SPEED -> formatSpeed(seconds, meters)?.let { add(CardioStat(it, "km/h", "Avg speed")) }
                CardioPaceKind.NONE -> Unit
            }
        }
    }
}

/** The heart-rate card's numbers, or null when the band didn't record any. */
data class HeartRateSummary(val avg: Int, val min: Int, val max: Int)

fun heartRateSummary(session: CardioSessionRow): HeartRateSummary? {
    val avg = session.avg_heart_rate?.takeIf { it > 0 } ?: return null
    val min = session.min_heart_rate?.takeIf { it in 1..avg } ?: avg
    val max = session.max_heart_rate?.takeIf { it >= avg } ?: avg
    return HeartRateSummary(avg, min, max)
}

/** Where a bpm value sits on the card's bar, which runs from 50 to 200 bpm. */
fun heartRateFraction(bpm: Int): Float = ((bpm - 50) / 150f).coerceIn(0f, 1f)

private val shortWeekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val shortMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun clockTime(t: LocalDateTime): Pair<String, String> {
    val h12 = when (val h = t.hour % 12) { 0 -> 12; else -> h }
    return "$h12:${t.minute.pad2()}" to (if (t.hour < 12) "AM" else "PM")
}

/**
 * "Sat, Dec 19 · 7:02 – 7:38 AM", or "11:40 AM – 12:20 PM" across noon.
 * Shown in the phone's own time zone, like every other clock in the app.
 */
@OptIn(ExperimentalTime::class)
fun sessionTimeLabel(session: CardioSessionRow, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val start = parseInstant(session.start_time)?.toLocalDateTime(zone)
    val end = parseInstant(session.end_time)?.toLocalDateTime(zone)
    if (start == null) return session.date
    val day = "${shortWeekdays[start.date.dayOfWeek.ordinal]}, ${shortMonths[start.date.month.ordinal]} ${start.date.day}"
    val (startClock, startHalf) = clockTime(start)
    if (end == null || end <= start) return "$day · $startClock $startHalf"
    val (endClock, endHalf) = clockTime(end)
    val range = if (startHalf == endHalf) "$startClock – $endClock $endHalf" else "$startClock $startHalf – $endClock $endHalf"
    return "$day · $range"
}

/** The Monday of [date]'s week. */
fun weekStartOf(date: LocalDate): LocalDate = date.minus(DatePeriod(days = date.dayOfWeek.ordinal))

/** The session's own date, or null if the row has a bad one. */
fun sessionDate(session: CardioSessionRow): LocalDate? =
    runCatching { LocalDate.parse(session.date.take(10)) }.getOrNull()

/** Minutes of cardio per day, Monday first, for the week starting [monday]. */
fun weekMinutes(sessions: List<CardioSessionRow>, monday: LocalDate): List<Int> {
    val seconds = LongArray(7)
    val sunday = monday.plus(DatePeriod(days = 6))
    for (s in sessions) {
        val d = sessionDate(s) ?: continue
        if (d < monday || d > sunday) continue
        seconds[d.dayOfWeek.ordinal] += sessionSeconds(s)
    }
    return seconds.map { ((it + 30) / 60).toInt() }
}

/** "4 sessions · 2 h 13 min · 1,120 kcal" (calories left out when none were recorded). */
fun weekSummary(sessions: List<CardioSessionRow>): String {
    val count = if (sessions.size == 1) "1 session" else "${sessions.size} sessions"
    val minutes = ((sessions.sumOf { sessionSeconds(it) } + 30) / 60).toInt()
    val kcal = sessions.sumOf { it.calories_burned ?: 0 }
    return buildString {
        append(count)
        append(" · ")
        append(formatMinutesTotal(minutes))
        if (kcal > 0) append(" · ${formatThousands(kcal)} kcal")
    }
}

/**
 * The week card's heading: "YOUR CARDIO THIS WEEK", "AARAV'S CARDIO THIS WEEK",
 * or "YOUR CARDIO, WEEK OF DEC 14" for an older week.
 */
fun weekHeading(ownerFirstName: String?, isOwn: Boolean, monday: LocalDate, thisMonday: LocalDate): String {
    val who = when {
        isOwn -> "YOUR"
        ownerFirstName.isNullOrBlank() -> "THEIR"
        else -> "${ownerFirstName.uppercase()}'S"
    }
    return if (monday == thisMonday) {
        "$who CARDIO THIS WEEK"
    } else {
        "$who CARDIO, WEEK OF ${shortMonths[monday.month.ordinal].uppercase()} ${monday.day}"
    }
}

/** The feed tile's second line: "36 min · 4.2 km · 312 cal". */
fun cardioFeedMeta(durationMinutes: Double?, distanceMeters: Double?, calories: Int?): String = buildList {
    durationMinutes?.let { add("${it.toInt()} min") }
    distanceMeters?.takeIf { it >= 100.0 }?.let { add(formatKmShort(it)) }
    calories?.let { add("$it cal") }
}.joinToString(" · ")

private fun Long.pad2() = toString().padStart(2, '0')
private fun Int.pad2() = toString().padStart(2, '0')
