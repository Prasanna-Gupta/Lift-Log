package com.asur.gymapp.feed

import com.asur.gymapp.core.FeedItem

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** How the home feed groups posts and picks which group to show. */
class HomeFeedTest {

    private fun item(id: String, user: String) = FeedItem(
        id = id,
        user_id = user,
        user_name = user.uppercase(),
        activity_type = "workout",
        created_at = "2026-12-19T10:00:00Z",
    )

    private fun group(id: String) = GroupRow(
        id = id,
        name = id,
        invite_code = "CODE",
        created_by = "u",
        created_at = "2026-12-01T00:00:00Z",
    )

    @Test
    fun consecutivePostsBySamePersonShareACard() {
        val grouped = groupConsecutive(listOf(item("1", "a"), item("2", "a"), item("3", "b")))
        assertEquals(listOf("a", "b"), grouped.map { it.userId })
        assertEquals(listOf("1", "2"), grouped[0].entries.map { it.id })
    }

    @Test
    fun samePersonLaterInTheFeedGetsANewCard() {
        val grouped = groupConsecutive(listOf(item("1", "a"), item("2", "b"), item("3", "a")))
        assertEquals(listOf("a", "b", "a"), grouped.map { it.userId })
    }

    @Test
    fun emptyFeedHasNoCards() {
        assertEquals(emptyList(), groupConsecutive(emptyList()))
    }

    @Test
    fun currentGroupWinsWhileItStillExists() {
        val groups = listOf(group("g1"), group("g2"), group("g3"))
        assertEquals("g2", chooseGroup(groups, currentId = "g2", savedId = "g3"))
    }

    @Test
    fun savedGroupIsUsedWhenCurrentIsGone() {
        val groups = listOf(group("g1"), group("g3"))
        assertEquals("g3", chooseGroup(groups, currentId = "g2", savedId = "g3"))
    }

    @Test
    fun fallsBackToFirstGroup() {
        val groups = listOf(group("g1"), group("g3"))
        assertEquals("g1", chooseGroup(groups, currentId = null, savedId = "left-group"))
    }

    @Test
    fun noGroupsMeansNothingSelected() {
        assertNull(chooseGroup(emptyList(), currentId = "g1", savedId = "g1"))
    }
}
