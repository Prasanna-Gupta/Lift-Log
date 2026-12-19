package com.asur.gymapp.core

import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

private val monthAbbrev = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

private fun parseIso(iso: String?): LocalDate? {
    if (iso.isNullOrBlank()) return null
    return runCatching { LocalDate.parse(iso.take(10)) }.getOrNull()
}

fun formatDayMonth(iso: String?): String {
    val d = parseIso(iso) ?: return "—"
    return "${monthAbbrev[d.month.number - 1]} ${d.day}"
}

fun formatMonthYear(iso: String?): String {
    val d = parseIso(iso) ?: return "—"
    return "${monthAbbrev[d.month.number - 1]} ${d.year}"
}

fun Double.oneDecimal(): String {
    val scaled = (this * 10).roundToInt()
    return "${scaled / 10}.${scaled % 10}"
}

fun formatThousands(value: Double): String {
    val n = value.roundToInt()
    if (n < 1000) return n.toString()
    val s = n.toString()
    return s.reversed().chunked(3).joinToString(",").reversed()
}
