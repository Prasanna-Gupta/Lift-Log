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

@OptIn(ExperimentalTime::class)
private fun nowLocal(): LocalDateTime =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

/**
 * The date a log entry belongs to. A session finished after midnight still
 * counts as the previous day, up to 04:00, so a late-night workout lands on
 * the day it was actually trained.
 *
 * [now] is injectable so the rollover can be tested at a fixed time; callers
 * pass nothing and get the device clock.
 */
fun logDateForNow(now: LocalDateTime = nowLocal()): String =
    if (now.hour < 4) {
        now.date.minus(DatePeriod(days = 1)).toString()
    } else {
        now.date.toString()
    }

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
