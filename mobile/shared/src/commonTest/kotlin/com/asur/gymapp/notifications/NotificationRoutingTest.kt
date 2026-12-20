package com.asur.gymapp.notifications

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The app's routes must match `route` in backend/src/notificationRules.js. */
class NotificationRoutingTest {

    @Test
    fun everyBackendTypeOpensItsScreen() {
        val expected = mapOf(
            "missed_workout" to NotificationRoute.LOG_WORKOUT,
            "missed_diet_log" to NotificationRoute.DIET,
            "streak_milestone" to NotificationRoute.PROFILE,
            "streak_restarted" to NotificationRoute.LOG_WORKOUT,
            "new_pr" to NotificationRoute.PROGRESS,
            "weekly_summary" to NotificationRoute.PROGRESS,
            "friend_activity" to NotificationRoute.FEED_DETAIL,
            "friend_pr" to NotificationRoute.HOME,
            "friend_streak_milestone" to NotificationRoute.HOME,
            "group_member_joined" to NotificationRoute.LEADERBOARD,
            "added_to_group" to NotificationRoute.HOME,
            "leaderboard_number_one" to NotificationRoute.LEADERBOARD,
            "leaderboard_rank_up" to NotificationRoute.LEADERBOARD,
            "leaderboard_overtaken" to NotificationRoute.LEADERBOARD,
        )
        expected.forEach { (type, route) -> assertEquals(route, routeForType(type), type) }
    }

    @Test
    fun unknownTypesOpenHome() {
        assertEquals(NotificationRoute.HOME, routeForType("something_new"))
    }

    @Test
    fun routeKeysRoundTrip() {
        NotificationRoute.entries.forEach { assertEquals(it, NotificationRoute.fromKey(it.key)) }
        assertNull(NotificationRoute.fromKey("nope"))
        assertNull(NotificationRoute.fromKey(null))
    }

    @Test
    fun inboxRowTapCarriesItsReference() {
        val row = NotificationRow(
            id = "n1", type = "friend_activity", title = "Meera logged Leg day", body = "6 exercises",
            reference_type = "workout", reference_id = "w1", is_read = false, created_at = "2026-12-20T12:00:00Z"
        )
        assertEquals(NotificationTap(NotificationRoute.FEED_DETAIL, "workout", "w1", "n1"), tapFor(row))
    }

    @Test
    fun consumeOnlyClearsTheSameTap() {
        val first = NotificationTap(NotificationRoute.HOME)
        val second = NotificationTap(NotificationRoute.DIET)
        NotificationRouter.open(first)
        NotificationRouter.open(second)
        NotificationRouter.consume(first)
        assertEquals(second, NotificationRouter.pending.value)
        NotificationRouter.consume(second)
        assertNull(NotificationRouter.pending.value)
    }
}
