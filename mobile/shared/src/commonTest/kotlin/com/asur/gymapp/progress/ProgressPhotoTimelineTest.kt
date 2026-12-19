package com.asur.gymapp.progress

import com.asur.gymapp.core.ProgressPhotoRow

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The photo timeline's month headings and the weight shown under each photo.
 * Both are easy to get subtly wrong: a photo under the wrong month, or a weight
 * from after the photo was taken.
 */
class ProgressPhotoTimelineTest {

    private fun photo(id: String, date: String) = ProgressPhotoRow(id = id, storage_path = "u/$id.jpg", date = date)

    @Test
    fun groupsNewestMonthFirstAndNewestPhotoFirst() {
        val months = groupPhotosByMonth(
            listOf(
                photo("a", "2026-11-03"),
                photo("b", "2026-12-18"),
                photo("c", "2026-11-28"),
                photo("d", "2026-12-01"),
            )
        )
        assertEquals(listOf("2026-12", "2026-11"), months.map { it.monthKey })
        assertEquals(listOf("b", "d"), months[0].photos.map { it.id })
        assertEquals(listOf("c", "a"), months[1].photos.map { it.id })
    }

    @Test
    fun yearBoundaryKeepsDecemberAfterJanuary() {
        val months = groupPhotosByMonth(listOf(photo("old", "2025-12-31"), photo("new", "2026-01-01")))
        assertEquals(listOf("2026-01", "2025-12"), months.map { it.monthKey })
    }

    @Test
    fun noPhotosNoMonths() {
        assertEquals(emptyList(), groupPhotosByMonth(emptyList()))
    }

    private val history = listOf(
        LocalDate(2026, 11, 1) to 80.0,
        LocalDate(2026, 11, 15) to 79.2,
        LocalDate(2026, 12, 1) to 78.5,
    )

    @Test
    fun weightIsTheLatestOnOrBeforeThePhoto() {
        assertEquals(79.2, weightNearDate(history, "2026-11-20"))
        assertEquals(78.5, weightNearDate(history, "2026-12-01"), "same-day weigh-in counts")
        assertEquals(78.5, weightNearDate(history, "2026-12-19"))
    }

    @Test
    fun noWeightBeforeThePhotoMeansNone() {
        // A later weigh-in must not be shown as the weight in an older photo.
        assertNull(weightNearDate(history, "2026-10-31"))
        assertNull(weightNearDate(emptyList(), "2026-12-01"))
    }

    @Test
    fun malformedDateMeansNone() {
        assertNull(weightNearDate(history, "not-a-date"))
    }
}
