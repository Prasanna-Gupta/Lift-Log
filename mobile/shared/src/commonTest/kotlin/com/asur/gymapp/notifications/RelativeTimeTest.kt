package com.asur.gymapp.notifications

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Every notification carries one of these labels, and each threshold is an
 * off-by-one waiting to happen — the boundaries below are the exact seconds
 * where the wording changes.
 */
@OptIn(ExperimentalTime::class)
class RelativeTimeTest {

    private val now = Instant.parse("2026-12-18T12:00:00Z")

    private fun label(timestamp: String) = relativeTimeAgo(timestamp, now)

    @Test
    fun underAMinuteReadsAsJustNow() {
        assertEquals("just now", label("2026-12-18T11:59:30Z"))
        assertEquals("just now", label("2026-12-18T11:59:01Z"), "59 seconds is still just now")
    }

    @Test
    fun minutesBeginAtExactlySixtySeconds() {
        assertEquals("1m ago", label("2026-12-18T11:59:00Z"))
        assertEquals("59m ago", label("2026-12-18T11:00:01Z"), "one second short of an hour")
    }

    @Test
    fun hoursBeginAtExactlyOneHour() {
        assertEquals("1h ago", label("2026-12-18T11:00:00Z"))
        assertEquals("23h ago", label("2026-12-17T12:01:00Z"), "one minute short of a day")
    }

    @Test
    fun daysBeginAtExactlyTwentyFourHours() {
        assertEquals("1d ago", label("2026-12-17T12:00:00Z"))
        assertEquals("6d ago", label("2026-12-11T12:00:01Z"), "one second short of a week")
    }

    @Test
    fun weeksBeginAtExactlySevenDays() {
        assertEquals("1w ago", label("2026-12-11T12:00:00Z"))
        assertEquals("2w ago", label("2026-12-04T12:00:00Z"))
    }

    @Test
    fun aTimestampInTheFutureDoesNotReadAsNegative() {
        // Clock skew between the device and Postgres can put created_at ahead
        // of now; "-1h ago" would be worse than rounding to the floor.
        assertEquals("just now", label("2026-12-18T13:00:00Z"))
    }

    @Test
    fun anOffsetTimestampIsUnderstood() {
        // Postgres hands back timestamptz with an offset rather than a Z.
        assertEquals("1h ago", label("2026-12-18T16:30:00+05:30"))
    }

    @Test
    fun anUnparseableTimestampYieldsNoLabelRatherThanCrashing() {
        assertEquals("", label("not a timestamp"))
        assertEquals("", label(""))
    }
}
