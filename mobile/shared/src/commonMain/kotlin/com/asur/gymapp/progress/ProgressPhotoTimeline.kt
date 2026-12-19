package com.asur.gymapp.progress

import com.asur.gymapp.core.ProgressPhotoRow

import kotlinx.datetime.LocalDate

/** One month's heading on the photo timeline and the photos under it. */
data class PhotoMonth(
    /** "2026-12", the first seven characters of the photos' dates. */
    val monthKey: String,
    val photos: List<ProgressPhotoRow>,
)

/** Newest month first, newest photo first within each month. */
fun groupPhotosByMonth(photos: List<ProgressPhotoRow>): List<PhotoMonth> =
    photos
        .sortedByDescending { it.date }
        .groupBy { it.date.take(7) }
        .map { (month, monthPhotos) -> PhotoMonth(month, monthPhotos) }

/**
 * Most recent weight logged on or before the given date. That matches how
 * someone thinks of "what did I weigh around this photo", since weigh-ins and
 * photos are rarely on the same day. [history] must be oldest first, as
 * fetchWeightHistory returns it.
 */
fun weightNearDate(history: List<Pair<LocalDate, Double>>, date: String): Double? {
    val target = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
    return history.lastOrNull { it.first <= target }?.second
}
