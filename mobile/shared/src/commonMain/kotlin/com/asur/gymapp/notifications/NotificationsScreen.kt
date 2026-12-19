package com.asur.gymapp.notifications

import com.asur.gymapp.ui.AppColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                modifier = Modifier.size(22.dp).clickable(onClick = onBack)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                "Notifications",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (current is NotificationsUiState.Loaded && current.hasUnread) {
                Text(
                    "Mark all read",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { viewModel.onMarkAllReadClicked() }
                )
            }
        }

        when (current) {
            is NotificationsUiState.Loading -> {
                Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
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
                        body = "Streak milestones, nudges, and group activity will show up here."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(current.notifications, key = { _, n -> n.id }) { index, notification ->
                            NotificationRowItem(
                                notification = notification,
                                onClick = { viewModel.onNotificationOpened(notification.id) }
                            )
                            if (index < current.notifications.lastIndex) {
                                HorizontalDivider(color = AppColors.Divider)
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
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Notifications,
                contentDescription = null,
                tint = AppColors.TextTertiary,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                actionLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onAction)
            )
        }
    }
}

@OptIn(ExperimentalTime::class)
@Composable
private fun NotificationRowItem(notification: NotificationRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier.padding(top = 5.dp).size(7.dp).clip(CircleShape)
                .background(if (!notification.is_read) MaterialTheme.colorScheme.primary else AppColors.Divider)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                notification.body,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (!notification.is_read) FontWeight.Medium else FontWeight.Normal
            )
            Spacer(Modifier.height(3.dp))
            Text(relativeTimeAgo(notification.created_at), style = MaterialTheme.typography.labelSmall)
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
