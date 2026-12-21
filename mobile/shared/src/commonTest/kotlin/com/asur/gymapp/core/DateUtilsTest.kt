package com.asur.gymapp.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlin.test.assertEquals

/**
 * The 04:00 rollover decides which day a workout or meal is filed under, and
 * that date is what streaks, the feed and the nudge checks all key off. Getting
 * it wrong by a day is invisible in the UI and wrong everywhere else.
 */
class DateUtilsTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime(year, month, day, hour, minute)

    @Test
    fun eveningBelongsToTheSameDay() {
        assertEquals("2026-03-01", logDateForNow(at(2026, 3, 1, 23, 30)))
        assertEquals("2026-03-01", logDateForNow(at(2026, 3, 1, 20, 0)))
    }

    @Test
    fun afterMidnightStillCountsAsTheNightBefore() {
        assertEquals("2026-03-01", logDateForNow(at(2026, 3, 2, 0, 0)))
        assertEquals("2026-03-01", logDateForNow(at(2026, 3, 2, 1, 30)))
        assertEquals("2026-03-01", logDateForNow(at(2026, 3, 2, 3, 59)))
    }

    @Test
    fun fourAmStartsTheNewDay() {
        // The boundary itself: 03:59 is still yesterday, 04:00 is today.
        assertEquals("2026-03-01", logDateForNow(at(2026, 3, 2, 3, 59)))
        assertEquals("2026-03-02", logDateForNow(at(2026, 3, 2, 4, 0)))
        assertEquals("2026-03-02", logDateForNow(at(2026, 3, 2, 12, 0)))
    }

    @Test
    fun theRolloverCrossesMonthAndYearBoundaries() {
        // 2026 is not a leap year, so 1 March rolls back to 28 February.
        assertEquals("2026-02-28", logDateForNow(at(2026, 3, 1, 2, 0)))
        assertEquals("2025-12-31", logDateForNow(at(2026, 1, 1, 2, 0)))
        // 2024 is, so the same rollover must land on the 29th.
        assertEquals("2024-02-29", logDateForNow(at(2024, 3, 1, 1, 0)))
    }

    // -- age -----------------------------------------------------------------

    @Test
    fun ageTicksOverOnTheBirthdayItself() {
        val dob = LocalDate(2000, 6, 15)
        assertEquals(25, ageFromDob(dob, LocalDate(2026, 6, 14)), "the day before")
        assertEquals(26, ageFromDob(dob, LocalDate(2026, 6, 15)), "the day itself")
        assertEquals(26, ageFromDob(dob, LocalDate(2026, 6, 16)), "the day after")
    }

    @Test
    fun ageAccountsForBirthdaysLaterInTheYear() {
        val dob = LocalDate(2000, 6, 15)
        assertEquals(25, ageFromDob(dob, LocalDate(2026, 1, 1)), "January, before June")
        assertEquals(25, ageFromDob(dob, LocalDate(2026, 5, 20)), "an earlier month")
        assertEquals(26, ageFromDob(dob, LocalDate(2026, 12, 1)), "a later month")
    }

    @Test
    fun aLeapDayBirthdayTicksOverOnTheFirstOfMarch() {
        // In a non-leap year there is no 29 February, so the birthday is not
        // reached until 1 March.
        val dob = LocalDate(2004, 2, 29)
        assertEquals(21, ageFromDob(dob, LocalDate(2026, 2, 28)))
        assertEquals(22, ageFromDob(dob, LocalDate(2026, 3, 1)))
    }

    @Test
    fun ageIsZeroWithinTheFirstYear() {
        val dob = LocalDate(2026, 1, 10)
        assertEquals(0, ageFromDob(dob, LocalDate(2026, 6, 1)))
        assertEquals(0, ageFromDob(dob, LocalDate(2027, 1, 9)))
        assertEquals(1, ageFromDob(dob, LocalDate(2027, 1, 10)))
    }

    @OptIn(ExperimentalTime::class)
    @Test
    fun logDateIsCountedInIstWhateverTheDeviceZone() {
        // 23:30 IST on 1 March: same day.
        assertEquals("2026-03-01", logDateAt(Instant.parse("2026-03-01T18:00:00Z")))
        // 01:30 IST on 2 March: still 1 March under the 04:00 rule.
        assertEquals("2026-03-01", logDateAt(Instant.parse("2026-03-01T20:00:00Z")))
        // 04:00 IST on 2 March: the new day starts.
        assertEquals("2026-03-02", logDateAt(Instant.parse("2026-03-01T22:30:00Z")))
        // 05:30 IST on 2 March is 00:00 in UTC. A phone set to UTC used to
        // file this under 1 March (before its own 04:00); the server, which
        // counts in IST, already saw 2 March.
        assertEquals("2026-03-02", logDateAt(Instant.parse("2026-03-02T00:00:00Z")))
    }

    @Test
    fun appTimeZoneIsIst() {
        assertEquals("Asia/Kolkata", AppTimeZone.id)
    }
}
