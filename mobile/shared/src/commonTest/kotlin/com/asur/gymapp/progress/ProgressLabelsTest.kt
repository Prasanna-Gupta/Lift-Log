package com.asur.gymapp.progress

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The small labels on the redesigned progress screen. */
class ProgressLabelsTest {

    private val today = LocalDate(2026, 12, 17) // a Thursday; the week starts Mon 14 Dec

    @Test
    fun weightChangeNeedsTwoWeighIns() {
        assertNull(weightChangeLabel(emptyList(), ProgressRange.WEEK))
        assertNull(weightChangeLabel(listOf(today to 66.3), ProgressRange.WEEK))
    }

    @Test
    fun weightChangeShowsSignAndPeriod() {
        val down = listOf(LocalDate(2026, 12, 13) to 66.9, today to 66.3)
        assertEquals("−0.6 kg in 7 days", weightChangeLabel(down, ProgressRange.WEEK))
        val up = listOf(LocalDate(2026, 12, 1) to 66.0, today to 67.4)
        assertEquals("+1.4 kg in 30 days", weightChangeLabel(up, ProgressRange.MONTH))
        val all = listOf(LocalDate(2026, 9, 14) to 67.2, LocalDate(2026, 10, 6) to 66.3)
        assertEquals("−0.9 kg since Sep 14", weightChangeLabel(all, ProgressRange.ALL))
    }

    @Test
    fun aTinyChangeReadsAsNoChange() {
        val flat = listOf(LocalDate(2026, 12, 14) to 66.31, today to 66.34)
        assertEquals("No change in 7 days", weightChangeLabel(flat, ProgressRange.WEEK))
    }

    @Test
    fun newBadgeOnlyForRecordsSetThisWeek() {
        fun pr(on: LocalDate?) = ExercisePR("Row", 75.0, 8, 95.0, on)
        assertTrue(isNewThisWeek(pr(LocalDate(2026, 12, 14)), today))
        assertTrue(isNewThisWeek(pr(today), today))
        assertFalse(isNewThisWeek(pr(LocalDate(2026, 12, 13)), today))
        assertFalse(isNewThisWeek(pr(null), today))
    }

    @Test
    fun compactVolumeRounds() {
        assertEquals("0", compactVolume(0.0))
        assertEquals("850", compactVolume(850.0))
        assertEquals("1.5k", compactVolume(1500.0))
        assertEquals("1.5k", compactVolume(1520.0))
        assertEquals("2k", compactVolume(1980.0))
        assertEquals("8.7k", compactVolume(8730.0))
        assertEquals("21k", compactVolume(21400.0))
    }
}
