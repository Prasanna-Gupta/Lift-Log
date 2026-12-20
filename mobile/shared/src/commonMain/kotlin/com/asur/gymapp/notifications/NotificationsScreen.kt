package com.asur.gymapp.notifications

import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.LoadingState
import com.asur.gymapp.ui.MessageState
import com.asur.gymapp.ui.Spacing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    // An initializer is required here: common code cannot instantiate a
    // ViewModel from its type, because the native targets have no reflection.
    viewModel: NotificationsViewModel = viewModel { NotificationsViewModel() },
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    if (showSettings) {
        NotificationSettingsScreen(onBack = { showSettings = false })
        return
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Read once into a local: a delegated property cannot be smart-cast, so
    // the branches below would each need an explicit cast otherwise.
    val current = state

    // Once per visit, not on every rotation.
    var refreshedThisVisit by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!refreshedThisVisit) {
            refreshedThisVisit = true
            viewModel.onShown()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.sm, end = Spacing.md, top = Spacing.sm, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(22.dp))
            }
            Text("Notifications", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (current is NotificationsUiState.Loaded && current.hasUnread) {
                TextButton(onClick = viewModel::onMarkAllReadClicked) {
                    Text("Mark all read", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            IconButton(onClick = { showSettings = true }) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = "Notification settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        when (current) {
            is NotificationsUiState.Loading -> {
                LoadingState()
            }

            is NotificationsUiState.Failed -> {
                EmptyNotificationsMessage(
                    title = "Couldn't load notifications",
                    body = current.message,
                    actionLabel = "Try again",
                    onAction = viewModel::load
                )
            }

            is NotificationsUiState.Loaded -> {
                if (current.notifications.isEmpty()) {
                    EmptyNotificationsMessage(
                        title = "Nothing yet",
                        body = "Reminders, streaks, PRs and your groups' activity will show up here."
                    )
                } else {
                    val sections = remember(current.notifications) { inboxSections(current.notifications) }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen),
                        contentPadding = PaddingValues(bottom = Spacing.xxl)
                    ) {
                        sections.forEach { section ->
                            item(key = "label-${section.label}") {
                                Text(
                                    section.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(top = 18.dp, bottom = Spacing.xs)
                                )
                            }
                            itemsIndexed(section.rows, key = { _, n -> n.id }) { index, notification ->
                                InboxRow(
                                    notification = notification,
                                    onClick = {
                                        viewModel.onNotificationOpened(notification.id)
                                        // Already marked read above, so the router needn't.
                                        NotificationRouter.open(tapFor(notification).copy(notificationId = null))
                                    }
                                )
                                if (index < section.rows.lastIndex) {
                                    HorizontalDivider(color = AppColors.Divider)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyNotificationsMessage(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    MessageState(
        title = title,
        body = body,
        icon = Icons.Filled.Notifications,
        actionLabel = actionLabel,
        onAction = onAction
    )
}

private fun iconImage(icon: InboxIcon): ImageVector = when (icon) {
    InboxIcon.REMINDER -> Icons.Outlined.Notifications
    InboxIcon.STREAK -> Icons.Outlined.LocalFireDepartment
    InboxIcon.PR -> Icons.Outlined.Bolt
    InboxIcon.RECAP -> Icons.Outlined.CalendarMonth
    InboxIcon.GROUP -> Icons.Outlined.Groups
    InboxIcon.RANK_UP -> Icons.Outlined.ArrowUpward
    InboxIcon.RANK_DOWN -> Icons.Outlined.ArrowDownward
    InboxIcon.FRIEND, InboxIcon.FRIEND_PR -> Icons.Outlined.Groups
}

@Composable
private fun InboxBadge(notification: NotificationRow, headline: String) {
    val icon = inboxIconFor(notification.type)
    if (icon == InboxIcon.FRIEND || icon == InboxIcon.FRIEND_PR) {
        Box(Modifier.size(40.dp)) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF2E2A45)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    friendInitial(headline),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFD9D3FF)
                )
            }
            if (icon == InboxIcon.FRIEND_PR) {
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 6.dp)
                        .size(18.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(2.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = AppColors.OnAccent, modifier = Modifier.size(10.dp))
                }
            }
        }
    } else {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.AccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(iconImage(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun InboxRow(notification: NotificationRow, onClick: () -> Unit) {
    val unread = !notification.is_read
    val (headline, detail) = inboxLines(notification)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        InboxBadge(notification, headline)
        Spacer(Modifier.width(Spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    headline,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (unread) MaterialTheme.colorScheme.onSurface else Color(0xFFD8D6E2),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    inboxTimeLabel(notification.created_at),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = MaterialTheme.typography.bodySmall.letterSpacing),
                    color = AppColors.TextTertiary
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    detail.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = MaterialTheme.typography.bodyMedium.lineHeight),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(Spacing.sm))
                Box(
                    modifier = Modifier.padding(top = 5.dp).size(8.dp).clip(CircleShape)
                        .background(if (unread) MaterialTheme.colorScheme.primary else Color.Transparent)
                )
            }
        }
    }
}

/**
 * "3h ago" and friends. [now] is injectable so the thresholds can be tested at
 * a fixed instant; callers pass nothing and get the system clock.
 */
@OptIn(ExperimentalTime::class)
internal fun relativeTimeAgo(isoTimestamp: String, now: Instant = Clock.System.now()): String {
    return try {
        val then = Instant.parse(isoTimestamp)
        val diff = (now - then).inWholeSeconds.coerceAtLeast(0)
        when {
            diff < 60 -> "just now"
            diff < 3600 -> "${diff / 60}m ago"
            diff < 86400 -> "${diff / 3600}h ago"
            diff < 604800 -> "${diff / 86400}d ago"
            else -> "${diff / 604800}w ago"
        }
    } catch (e: Exception) {
        ""
    }
}
