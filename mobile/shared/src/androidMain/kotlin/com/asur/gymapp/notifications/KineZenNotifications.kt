package com.asur.gymapp.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Draws KineZen's notifications from FCM data messages: the bare-k icon in
 * Iris, the four channels, one leaderboard notification per group, and
 * friend activity folded into a "N friends logged today" group.
 */
object KineZenNotifications {
    const val CHANNEL_REMINDERS = "reminders"
    const val CHANNEL_PROGRESS = "progress"
    const val CHANNEL_FRIENDS = "friends"
    const val CHANNEL_LEADERBOARD = "leaderboard"

    private const val ACCENT = 0xFF9D8CFF.toInt()
    private const val FRIENDS_GROUP = "com.asur.gymapp.FRIENDS"
    private const val FRIENDS_SUMMARY_ID = 7001

    // Intent extras MainActivity reads back with [tapFromIntent].
    private const val EXTRA_ROUTE = "kz_route"
    private const val EXTRA_REFERENCE_TYPE = "kz_reference_type"
    private const val EXTRA_REFERENCE_ID = "kz_reference_id"
    private const val EXTRA_NOTIFICATION_ID = "kz_notification_id"

    /** Safe to call any number of times; Android keeps the user's changes to existing channels. */
    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_REMINDERS, "Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Missed workout and missed meals"
                },
                NotificationChannel(CHANNEL_PROGRESS, "Your progress", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Streaks, personal records and your weekly recap"
                },
                NotificationChannel(CHANNEL_FRIENDS, "Friends", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "What your groups are logging. Silent."
                },
                NotificationChannel(CHANNEL_LEADERBOARD, "Leaderboard", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Reaching #1, moving up, or getting passed"
                },
            )
        )
    }

    /** The bare k from res/drawable, looked up by name because the drawable lives in the app module. */
    private fun smallIcon(context: Context): Int {
        val id = context.resources.getIdentifier("ic_stat_kinezen", "drawable", context.packageName)
        return if (id != 0) id else context.applicationInfo.icon
    }

    // canPost() checks POST_NOTIFICATIONS before anything is posted.
    @SuppressLint("MissingPermission")
    fun show(context: Context, data: Map<String, String>) {
        val title = data["title"].orEmpty()
        val body = data["body"].orEmpty()
        if (title.isEmpty() && body.isEmpty()) return
        if (!canPost(context)) return
        ensureChannels(context)

        val type = data["type"].orEmpty()
        val channel = data["channel"]?.takeIf {
            it in setOf(CHANNEL_REMINDERS, CHANNEL_PROGRESS, CHANNEL_FRIENDS, CHANNEL_LEADERBOARD)
        } ?: CHANNEL_PROGRESS
        val route = NotificationRoute.fromKey(data["route"]) ?: routeForType(type)
        val tap = NotificationTap(
            route = route,
            referenceType = data["reference_type"]?.ifEmpty { null },
            referenceId = data["reference_id"]?.ifEmpty { null },
            notificationId = data["notification_id"]?.ifEmpty { null },
        )
        // Same tag, same slot: the newest leaderboard change for a group, or
        // today's reminder, replaces the one before it instead of stacking.
        val tag = data["tag"]?.ifEmpty { null } ?: if (channel == CHANNEL_REMINDERS) type else null
        val id = if (tag != null) 0 else (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val requestCode = (tag ?: id.toString()).hashCode()

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(smallIcon(context))
            .setColor(ACCENT)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntentFor(context, tap, requestCode))

        if (type == "missed_workout") {
            builder.addAction(0, "Log workout", pendingIntentFor(context, tap, requestCode + 1))
        }
        if (channel == CHANNEL_FRIENDS) {
            builder.setGroup(FRIENDS_GROUP).setSilent(true)
        }

        val manager = NotificationManagerCompat.from(context)
        try {
            manager.notify(tag, id, builder.build())
            if (channel == CHANNEL_FRIENDS) postFriendsSummary(context)
        } catch (e: SecurityException) {
            // Permission was revoked between the check and the post.
        }
    }

    /** Two or more friend notifications fold under one "N friends logged today" summary. */
    @SuppressLint("MissingPermission")
    private fun postFriendsSummary(context: Context) {
        val system = context.getSystemService(NotificationManager::class.java) ?: return
        val friends = system.activeNotifications.filter {
            it.notification.group == FRIENDS_GROUP && it.id != FRIENDS_SUMMARY_ID
        }
        if (friends.size < 2) return
        val lines = friends.mapNotNull { it.notification.extras.getCharSequence(NotificationCompat.EXTRA_TITLE) }
        // Two posts from one friend still count as one friend.
        val people = lines.map { it.toString().substringBefore(' ') }.distinct().size
        val summaryText = friendsSummaryText(maxOf(people, 1))
        val style = NotificationCompat.InboxStyle().setBigContentTitle(summaryText)
        lines.take(5).forEach { style.addLine(it) }
        val summary = NotificationCompat.Builder(context, CHANNEL_FRIENDS)
            .setSmallIcon(smallIcon(context))
            .setColor(ACCENT)
            .setContentTitle(summaryText)
            .setContentText(lines.joinToString(", "))
            .setStyle(style)
            .setGroup(FRIENDS_GROUP)
            .setGroupSummary(true)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntentFor(context, NotificationTap(NotificationRoute.HOME), FRIENDS_SUMMARY_ID))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(FRIENDS_SUMMARY_ID, summary)
        } catch (e: SecurityException) {
        }
    }

    private fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun pendingIntentFor(context: Context, tap: NotificationTap, requestCode: Int): PendingIntent {
        val intent = (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent())
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_ROUTE, tap.route.key)
            .putExtra(EXTRA_REFERENCE_TYPE, tap.referenceType)
            .putExtra(EXTRA_REFERENCE_ID, tap.referenceId)
            .putExtra(EXTRA_NOTIFICATION_ID, tap.notificationId)
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** The tap a notification's intent carries, or null for an ordinary launch. */
    fun tapFromIntent(intent: Intent?): NotificationTap? {
        val route = NotificationRoute.fromKey(intent?.getStringExtra(EXTRA_ROUTE)) ?: return null
        return NotificationTap(
            route = route,
            referenceType = intent?.getStringExtra(EXTRA_REFERENCE_TYPE),
            referenceId = intent?.getStringExtra(EXTRA_REFERENCE_ID),
            notificationId = intent?.getStringExtra(EXTRA_NOTIFICATION_ID),
        )
    }

    /**
     * Called by MainActivity for its launch and new intents. Clears the extras
     * afterwards so a rotation or a return from recents doesn't open it again.
     */
    fun handleIntent(intent: Intent?) {
        val tap = tapFromIntent(intent) ?: return
        intent?.removeExtra(EXTRA_ROUTE)
        NotificationRouter.open(tap)
    }
}
