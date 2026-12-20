package com.asur.gymapp.notifications

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class InboxFormatTest {

    private val ist = TimeZone.of("Asia/Kolkata")
    // Sunday 20 Dec 2026, 9:00 PM IST.
    private val now = Instant.parse("2026-12-20T15:30:00Z")

    private fun row(id: String, createdAt: String, type: String = "new_pr", title: String = "New PR: Bench press") =
        NotificationRow(id = id, type = type, title = title, body = "80 kg", is_read = false, created_at = createdAt)

    @Test
    fun splitsIntoTodayThisWeekAndEarlier() {
        val rows = listOf(
            row("a", "2026-12-20T14:30:00Z"),   // today 8:00 PM IST
            row("b", "2026-12-19T18:40:00Z"),   // 00:10 IST on the 20th: today in IST, not yesterday
            row("c", "2026-12-19T10:00:00Z"),   // Sat
            row("d", "2026-12-14T10:00:00Z"),   // Mon, six days ago
            row("e", "2026-12-13T10:00:00Z"),   // a week ago
        )
        val sections = inboxSections(rows, now, ist)
        assertEquals(listOf("Today", "This week", "Earlier"), sections.map { it.label })
        assertEquals(listOf("a", "b"), sections[0].rows.map { it.id })
        assertEquals(listOf("c", "d"), sections[1].rows.map { it.id })
        assertEquals(listOf("e"), sections[2].rows.map { it.id })
    }

    @Test
    fun leavesOutEmptySections() {
        val sections = inboxSections(listOf(row("a", "2026-12-19T10:00:00Z")), now, ist)
        assertEquals(listOf("This week"), sections.map { it.label })
    }

    @Test
    fun timeLabels() {
        assertEquals("8:00 PM", inboxTimeLabel("2026-12-20T14:30:00Z", now, ist))
        assertEquals("Sat", inboxTimeLabel("2026-12-19T10:00:00Z", now, ist))
        assertEquals("Mon", inboxTimeLabel("2026-12-14T10:00:00Z", now, ist))
        assertEquals("13 Dec", inboxTimeLabel("2026-12-13T10:00:00Z", now, ist))
        assertEquals("", inboxTimeLabel("not a time", now, ist))
    }

    @Test
    fun iconsPerType() {
        assertEquals(InboxIcon.REMINDER, inboxIconFor("missed_workout"))
        assertEquals(InboxIcon.STREAK, inboxIconFor("streak_restarted"))
        assertEquals(InboxIcon.PR, inboxIconFor("new_pr"))
        assertEquals(InboxIcon.RECAP, inboxIconFor("weekly_summary"))
        assertEquals(InboxIcon.GROUP, inboxIconFor("group_member_joined"))
        assertEquals(InboxIcon.RANK_UP, inboxIconFor("leaderboard_number_one"))
        assertEquals(InboxIcon.RANK_DOWN, inboxIconFor("leaderboard_overtaken"))
        assertEquals(InboxIcon.FRIEND, inboxIconFor("friend_activity"))
        assertEquals(InboxIcon.FRIEND_PR, inboxIconFor("friend_pr"))
    }

    @Test
    fun friendInitialAndSummary() {
        assertEquals("M", friendInitial("Meera logged Leg day"))
        assertEquals("?", friendInitial("  "))
        assertEquals("1 friend logged today", friendsSummaryText(1))
        assertEquals("3 friends logged today", friendsSummaryText(3))
    }

    @Test
    fun oldRowsTitledKineZenShowTheirBody() {
        assertEquals("Log your workout!" to null, inboxLines(row("a", "", title = "KineZen").copy(body = "Log your workout!")))
        assertEquals("New PR: Bench press" to "80 kg", inboxLines(row("b", "")))
    }
}
