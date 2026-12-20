package com.asur.gymapp.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Screens a notification can open. Mirrors `route` in backend/src/notificationRules.js. */
enum class NotificationRoute(val key: String) {
    HOME("home"),
    LEADERBOARD("leaderboard"),
    LOG_WORKOUT("log_workout"),
    DIET("diet"),
    PROFILE("profile"),
    PROGRESS("progress"),
    FEED_DETAIL("feed_detail");

    companion object {
        fun fromKey(key: String?): NotificationRoute? = entries.firstOrNull { it.key == key }
    }
}

/** What a tap asks for: the screen, the thing it's about, and the inbox row to mark read. */
data class NotificationTap(
    val route: NotificationRoute,
    val referenceType: String? = null,
    val referenceId: String? = null,
    val notificationId: String? = null,
)

/**
 * The screen each notification type opens. Used for inbox rows, which only
 * know their type; pushes carry the route themselves. Keep in step with TYPES
 * in backend/src/notificationRules.js.
 */
fun routeForType(type: String): NotificationRoute = when (type) {
    "missed_workout", "streak_restarted" -> NotificationRoute.LOG_WORKOUT
    "missed_diet_log" -> NotificationRoute.DIET
    "streak_milestone" -> NotificationRoute.PROFILE
    "new_pr", "weekly_summary" -> NotificationRoute.PROGRESS
    "friend_activity" -> NotificationRoute.FEED_DETAIL
    "group_member_joined",
    "leaderboard_number_one", "leaderboard_rank_up", "leaderboard_overtaken" -> NotificationRoute.LEADERBOARD
    else -> NotificationRoute.HOME
}

/** Builds the tap for an inbox row. */
fun tapFor(row: NotificationRow): NotificationTap = NotificationTap(
    route = routeForType(row.type),
    referenceType = row.reference_type,
    referenceId = row.reference_id,
    notificationId = row.id,
)

/**
 * Hands a tap from wherever it came from (a push opening MainActivity, or an
 * inbox row) to the screens. AppShell switches to the right tab; a screen that
 * owns the last step (Home's leaderboard or a post, Profile's Progress) takes
 * the tap with [consume] once it's showing.
 */
object NotificationRouter {
    private val _pending = MutableStateFlow<NotificationTap?>(null)
    val pending: StateFlow<NotificationTap?> = _pending.asStateFlow()

    fun open(tap: NotificationTap) {
        _pending.value = tap
    }

    /** Clears [tap] if it is still the pending one, so a newer tap is never lost. */
    fun consume(tap: NotificationTap) {
        _pending.compareAndSet(tap, null)
    }
}
