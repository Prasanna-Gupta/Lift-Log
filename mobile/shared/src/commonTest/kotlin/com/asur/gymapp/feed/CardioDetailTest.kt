package com.asur.gymapp.feed

import com.asur.gymapp.core.UserProfileRow
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CardioDetailTest {

    private fun session(
        id: String = "s1",
        type: String = "Treadmill",
        title: String? = null,
        start: String = "2026-12-19T01:32:00Z",
        end: String = "2026-12-19T02:08:12Z",
        kcal: Int? = 312,
        meters: Double? = 4200.0,
        avgHr: Int? = null,
        minHr: Int? = null,
        maxHr: Int? = null,
        date: String = "2026-12-19",
    ) = CardioSessionRow(id, "u1", type, title, start, end, kcal, meters, avgHr, minHr, maxHr, date)

    @Test
    fun durationReadsLikeAClock() {
        assertEquals("36:12" to "min", formatClockDuration(2172))
        assertEquals("0:45" to "min", formatClockDuration(45))
        assertEquals("1:05:30" to "h", formatClockDuration(3930))
        assertEquals(2172L, sessionSeconds(session()))
        assertEquals(0L, sessionSeconds(session(start = "2026-12-19T02:00:00Z", end = "2026-12-19T01:00:00Z")))
        assertEquals(0L, sessionSeconds(session(start = "junk")))
    }

    @Test
    fun distancePaceAndSpeed() {
        assertEquals("4.20", formatKm(4200.0))
        assertEquals("0.85", formatKm(850.0))
        assertEquals("14.6", formatKm(14630.0))
        assertEquals("4.2 km", formatKmShort(4200.0))
        assertEquals("8'37\"", formatPace(2172, 4200.0))
        assertEquals("21.9", formatSpeed(2405, 14630.0))
        assertNull(formatPace(600, 50.0))
        // a band left recording while standing still
        assertNull(formatPace(7200, 1000.0))
    }

    @Test
    fun runsShowPaceRidesShowSpeedOthersNeither() {
        assertEquals(listOf("Calories", "Distance", "Avg pace"), cardioStats(session()).map { it.label })
        assertEquals(
            listOf("Calories", "Distance", "Avg speed"),
            cardioStats(session(type = "Cycling", end = "2026-12-19T02:12:05Z", meters = 14630.0)).map { it.label }
        )
        assertEquals(listOf("Calories", "Distance"), cardioStats(session(type = "Elliptical")).map { it.label })
        assertEquals("km/h", cardioStats(session(type = "Indoor cycling")).last().unit)
    }

    @Test
    fun missingNumbersAreLeftOutNotZero() {
        assertEquals(listOf("Calories"), cardioStats(session(meters = null)).map { it.label })
        assertEquals(emptyList(), cardioStats(session(kcal = 0, meters = null)))
        assertEquals("1,120", cardioStats(session(kcal = 1120, meters = null)).single().value)
    }

    @Test
    fun heartRateNeedsAnAverage() {
        assertNull(heartRateSummary(session()))
        assertEquals(HeartRateSummary(142, 98, 168), heartRateSummary(session(avgHr = 142, minHr = 98, maxHr = 168)))
        // a missing or impossible low/high falls back to the average
        assertEquals(HeartRateSummary(142, 142, 142), heartRateSummary(session(avgHr = 142, minHr = 150, maxHr = 120)))
        assertEquals(0f, heartRateFraction(40))
        assertEquals(1f, heartRateFraction(220))
        assertEquals(0.5f, heartRateFraction(125))
    }

    @Test
    fun titleFallsBackToTheType() {
        assertEquals("Treadmill", cardioTitle(session()))
        assertEquals("Treadmill", cardioTitle(session(title = "  ")))
        assertEquals("Evening ride", cardioTitle(session(title = "Evening ride")))
    }

    @Test
    fun timeLabelInTheGivenZone() {
        val ist = TimeZone.of("Asia/Kolkata")
        assertEquals("Sat, Dec 19 · 7:02 – 7:38 AM", sessionTimeLabel(session(), ist))
        assertEquals(
            "Sat, Dec 19 · 11:40 AM – 12:20 PM",
            sessionTimeLabel(session(start = "2026-12-19T06:10:00Z", end = "2026-12-19T06:50:00Z"), ist)
        )
        assertEquals("Sat, Dec 19 · 12:05 – 12:45 AM", sessionTimeLabel(session(start = "2026-12-18T18:35:00Z", end = "2026-12-18T19:15:00Z"), ist))
    }

    @Test
    fun weekBucketsMondayFirst() {
        val monday = LocalDate(2026, 12, 14)
        assertEquals(monday, weekStartOf(LocalDate(2026, 12, 19)))
        assertEquals(monday, weekStartOf(LocalDate(2026, 12, 14)))
        assertEquals(LocalDate(2026, 12, 14), weekStartOf(LocalDate(2026, 12, 20)))
        val week = listOf(
            session(id = "a", date = "2026-12-19"),
            session(id = "b", date = "2026-12-14", start = "2026-12-14T01:00:00Z", end = "2026-12-14T01:24:00Z", kcal = 200),
            session(id = "c", date = "2026-12-19", start = "2026-12-19T12:00:00Z", end = "2026-12-19T12:10:00Z", kcal = null),
            // the next week is ignored
            session(id = "d", date = "2026-12-21"),
        )
        assertEquals(listOf(24, 0, 0, 0, 0, 46, 0), weekMinutes(week, monday))
        assertEquals("3 sessions · 1 h 10 min · 512 kcal", weekSummary(week.take(3)))
        assertEquals("1 session · 24 min · 200 kcal", weekSummary(listOf(week[1])))
        assertEquals("1 session · 10 min", weekSummary(listOf(week[2])))
        assertEquals("2 h", formatMinutesTotal(120))
    }

    @Test
    fun weekHeadingSaysWhoseAndWhen() {
        val monday = LocalDate(2026, 12, 14)
        assertEquals("YOUR CARDIO THIS WEEK", weekHeading("Prasanna", true, monday, monday))
        assertEquals("AARAV'S CARDIO THIS WEEK", weekHeading("Aarav", false, monday, monday))
        assertEquals("THEIR CARDIO THIS WEEK", weekHeading(null, false, monday, monday))
        assertEquals("YOUR CARDIO, WEEK OF DEC 7", weekHeading(null, true, LocalDate(2026, 12, 7), monday))
    }

    @Test
    fun feedLineAddsTheDistance() {
        assertEquals("36 min · 4.2 km · 312 cal", cardioFeedMeta(36.2, 4200.0, 312))
        assertEquals("36 min · 312 cal", cardioFeedMeta(36.2, null, 312))
        assertEquals("36 min", cardioFeedMeta(36.2, 20.0, null))
    }

    @Test
    fun fullDetailLoadsTheOwnersWeek() = runTest {
        val tm = session()
        var askedRange: Triple<String, String, String>? = null
        val detail = fetchFullCardioDetail(
            "s1",
            fetchSession = { tm },
            fetchOwner = { UserProfileRow(id = it, name = "Aarav Shah") },
            fetchWeek = { user, from, to -> askedRange = Triple(user, from, to); emptyList() },
        )!!
        assertEquals(Triple("u1", "2026-12-14", "2026-12-20"), askedRange)
        assertEquals("Aarav Shah", detail.owner?.name)
        // the session itself is always in its week, even if the week read missed it
        assertEquals(listOf("s1"), detail.week.map { it.id })
    }

    @Test
    fun missingSessionIsNotFound() = runTest {
        assertNull(fetchFullCardioDetail("gone", fetchSession = { null }, fetchOwner = { null }, fetchWeek = { _, _, _ -> emptyList() }))
    }
}
