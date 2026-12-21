package com.asur.gymapp.core

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The time zone every log date is counted in. The backend's reminder job
 * (backend/src/nudgeScheduler.js) asks "has this user logged today?" in IST
 * with the same 04:00 rollover, so the app must count days in IST too, or a
 * phone set to another zone writes dates the server reads as the wrong day.
 * Change both together if users outside India ever join.
 */
val AppTimeZone: TimeZone = TimeZone.of("Asia/Kolkata")

/** The device's own clock and zone, for things only the user sees (greeting, header date). */
@OptIn(ExperimentalTime::class)
private fun nowLocal(): LocalDateTime =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

@OptIn(ExperimentalTime::class)
private fun nowInAppZone(): LocalDateTime =
    Clock.System.now().toLocalDateTime(AppTimeZone)

/**
 * The date a log entry belongs to. A session finished after midnight still
 * counts as the previous day, up to 04:00, so a late-night workout lands on
 * the day it was actually trained. Counted in [AppTimeZone].
 *
 * [now] is injectable so the rollover can be tested at a fixed time; callers
 * pass nothing and get the current time in [AppTimeZone].
 */
fun logDateForNow(now: LocalDateTime = nowInAppZone()): String =
    if (now.hour < 4) {
        now.date.minus(DatePeriod(days = 1)).toString()
    } else {
        now.date.toString()
    }

/** [logDateForNow] for an exact moment, whatever zone the device is set to. */
@OptIn(ExperimentalTime::class)
fun logDateAt(instant: Instant): String = logDateForNow(instant.toLocalDateTime(AppTimeZone))

/**
 * Whole years elapsed, decrementing when this year's birthday has not yet
 * arrived. [today] is injectable for testing; callers pass nothing.
 */
fun ageFromDob(dob: LocalDate, today: LocalDate = nowLocal().date): Int {
    var age = today.year - dob.year
    if (today.month.number < dob.month.number ||
        (today.month.number == dob.month.number && today.day < dob.day)) {
        age--
    }
    return age
}

private val headerWeekdays = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")
private val headerMonths = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")

/** The small date line above page titles, e.g. "SATURDAY, 19 DEC". */
fun headerDateLabel(now: LocalDateTime = nowLocal()): String =
    "${headerWeekdays[now.date.dayOfWeek.ordinal]}, ${now.date.day} ${headerMonths[now.date.month.ordinal]}"

/** The current local hour, for greetings. */
fun currentLocalHour(): Int = nowLocal().hour
