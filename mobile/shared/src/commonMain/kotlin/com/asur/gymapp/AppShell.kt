package com.asur.gymapp

import com.asur.gymapp.ui.BottomFadeOverlay
import com.asur.gymapp.core.AppUpdateViewModel
import com.asur.gymapp.ui.UpdateBanner
import com.asur.gymapp.ui.Spacing
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.viewmodel.compose.viewModel
import com.asur.gymapp.diet.DietLogScreen
import com.asur.gymapp.feed.HomeFeedScreen
import com.asur.gymapp.notifications.NotificationRoute
import com.asur.gymapp.notifications.NotificationRouter
import com.asur.gymapp.notifications.markNotificationRead
import com.asur.gymapp.profile.ProfileScreen
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.workout.LogWorkoutScreen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

enum class Tab { HOME, LOG, PROFILE }
private enum class LogSection { WORKOUT, DIET }

@Composable
fun AppShell() {
    var currentTab by remember { mutableStateOf(Tab.HOME) }
    var logSection by remember { mutableStateOf(LogSection.WORKOUT) }
    var logNested by remember { mutableStateOf(false) }
    var profileNested by remember { mutableStateOf(false) }
    var homeNested by remember { mutableStateOf(false) }

    // A tapped notification (from the shade or the inbox): mark it read and
    // switch to its tab. Home and Profile take it from there themselves.
    val pendingTap by NotificationRouter.pending.collectAsState()
    // Not the effect's own scope: that is cancelled as soon as the tap is
    // consumed, which could cut the mark-read call off.
    val shellScope = rememberCoroutineScope()
    LaunchedEffect(pendingTap) {
        val tap = pendingTap ?: return@LaunchedEffect
        tap.notificationId?.let { id ->
            shellScope.launch {
                try {
                    markNotificationRead(id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Stays unread in the inbox; nothing else depends on it.
                }
            }
        }
        when (tap.route) {
            NotificationRoute.HOME, NotificationRoute.LEADERBOARD, NotificationRoute.FEED_DETAIL -> currentTab = Tab.HOME
            NotificationRoute.PROFILE, NotificationRoute.PROGRESS -> currentTab = Tab.PROFILE
            NotificationRoute.LOG_WORKOUT, NotificationRoute.DIET -> {
                logSection = if (tap.route == NotificationRoute.DIET) LogSection.DIET else LogSection.WORKOUT
                currentTab = Tab.LOG
                NotificationRouter.consume(tap)
            }
        }
    }

    // A newer APK on GitHub Releases, offered above the nav bar.
    val updateViewModel: AppUpdateViewModel = viewModel { AppUpdateViewModel() }
    val availableUpdate by updateViewModel.available.collectAsState()
    val uriHandler = LocalUriHandler.current

    val navVisible = when (currentTab) {
        Tab.HOME -> !homeNested
        Tab.LOG -> !logNested
        Tab.PROFILE -> !profileNested
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        when (currentTab) {
            Tab.HOME -> HomeFeedScreen(
                onNestedChange = { homeNested = it },
                onLogWorkout = {
                    logSection = LogSection.WORKOUT
                    currentTab = Tab.LOG
                }
            )
            Tab.LOG -> {
                Column {
                    if (!logNested) {
                        PillSegmentedRow(
                            options = listOf("Workout" to LogSection.WORKOUT, "Diet" to LogSection.DIET),
                            selected = logSection,
                            onSelect = { logSection = it }
                        )
                    }
                    when (logSection) {
                        LogSection.WORKOUT -> LogWorkoutScreen(onNestedChange = { logNested = it })
                        LogSection.DIET -> DietLogScreen(onNestedChange = { logNested = it })
                    }
                }
            }
            Tab.PROFILE -> ProfileScreen(onNestedChange = { profileNested = it })
        }

        if (navVisible) {
            // Content fades to the background behind the floating bar, on every tab.
            BottomFadeOverlay()
            FloatingNavBar(
                selected = currentTab,
                onSelect = { currentTab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            )
            availableUpdate?.let { release ->
                UpdateBanner(
                    release = release,
                    onDownload = { runCatching { uriHandler.openUri(release.downloadUrl) } },
                    onDismiss = updateViewModel::dismiss,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        // Nav bar: 16dp margin + 64dp tall, then a gap.
                        .padding(start = Spacing.lg, end = Spacing.lg, bottom = 16.dp + 64.dp + Spacing.md)
                )
            }
        }
    }
}

@Composable
private fun FloatingNavBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 40.dp).height(64.dp),
        shape = RoundedCornerShape(28.dp),
        color = AppColors.NavBar,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, AppColors.Divider)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(Icons.Filled.Home, "Home", selected == Tab.HOME) { onSelect(Tab.HOME) }
            NavItem(Icons.Filled.Add, "Log", selected == Tab.LOG) { onSelect(Tab.LOG) }
            NavItem(Icons.Filled.Person, "Profile", selected == Tab.PROFILE) { onSelect(Tab.PROFILE) }
        }
    }
}

@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val color = if (isSelected) MaterialTheme.colorScheme.primary else AppColors.TextTertiary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .sizeIn(minWidth = 64.dp, minHeight = 48.dp)
            .padding(vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
            color = color
        )
    }
}

@Composable
private fun <T> PillSegmentedRow(
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(3.dp)
    ) {
        options.forEach { (label, value) ->
            val active = selected == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
