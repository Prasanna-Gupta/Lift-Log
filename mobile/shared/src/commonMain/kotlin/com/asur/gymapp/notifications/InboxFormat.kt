package com.asur.gymapp.notifications

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The badge on the left of an inbox row. */
enum class InboxIcon { REMINDER, STREAK, PR, RECAP, GROUP, RANK_UP, RANK_DOWN, FRIEND, FRIEND_PR }

fun inboxIconFor(type: String): InboxIcon = when (type) {
    "missed_workout", "missed_diet_log" -> InboxIcon.REMINDER
    "streak_milestone", "streak_restarted" -> InboxIcon.STREAK
    "new_pr" -> InboxIcon.PR
    "weekly_summary" -> InboxIcon.RECAP
    "group_member_joined", "added_to_group" -> InboxIcon.GROUP
    "leaderboard_number_one", "leaderboard_rank_up" -> InboxIcon.RANK_UP
    "leaderboard_overtaken" -> InboxIcon.RANK_DOWN
    "friend_pr" -> InboxIcon.FRIEND_PR
    "friend_activity", "friend_streak_milestone" -> InboxIcon.FRIEND
    else -> InboxIcon.REMINDER
}

/** Friend rows show an avatar with the friend's initial, taken from the title ("Meera logged Leg day"). */
fun friendInitial(title: String): String =
    title.trim().firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "?"

data class InboxSection(val label: String, val rows: List<NotificationRow>)

private val shortWeekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val shortMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

@OptIn(ExperimentalTime::class)
private fun localOf(iso: String, zone: TimeZone): LocalDateTime? =
    try { Instant.parse(iso).toLocalDateTime(zone) } catch (e: Exception) { null }

/**
 * Splits the inbox into Today, This week (the six days before today) and
 * Earlier, keeping the newest-first order. Empty sections are left out.
 */
@OptIn(ExperimentalTime::class)
fun inboxSections(
    rows: List<NotificationRow>,
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZone.currentSystemDefault(),
): List<InboxSection> {
    val today = now.toLocalDateTime(zone).date
    val buckets = rows.groupBy { row ->
        val date = localOf(row.created_at, zone)?.date
        val daysAgo = date?.daysUntil(today)
        when {
            daysAgo == null -> 2
            daysAgo <= 0 -> 0
            daysAgo < 7 -> 1
            else -> 2
        }
    }
    return listOf(0 to "Today", 1 to "This week", 2 to "Earlier").mapNotNull { (key, label) ->
        buckets[key]?.let { InboxSection(label, it) }
    }
}

/** "8:00 PM" for today, "Sat" for this week, "12 Dec" before that. */
@OptIn(ExperimentalTime::class)
fun inboxTimeLabel(
    iso: String,
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZone.currentSystemDefault(),
): String {
    val then = localOf(iso, zone) ?: return ""
    val daysAgo = then.date.daysUntil(now.toLocalDateTime(zone).date)
    return when {
        daysAgo <= 0 -> formatClock(then.hour, then.minute)
        daysAgo < 7 -> shortWeekdays[then.date.dayOfWeek.ordinal]
        else -> "${then.date.day} ${shortMonths[then.date.month.ordinal]}"
    }
}

/** Title of the folded friend-activity notification. */
fun friendsSummaryText(count: Int): String =
    if (count == 1) "1 friend logged today" else "$count friends logged today"

/**
 * Headline and second line of an inbox row. Rows saved before the new copy
 * all have the title "KineZen", so for those the body becomes the headline.
 */
fun inboxLines(row: NotificationRow): Pair<String, String?> =
    if (row.title.isBlank() || row.title.equals("KineZen", ignoreCase = true)) row.body to null
    else row.title to row.body.ifBlank { null }
