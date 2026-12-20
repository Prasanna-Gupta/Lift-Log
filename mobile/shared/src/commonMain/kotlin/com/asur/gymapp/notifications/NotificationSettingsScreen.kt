package com.asur.gymapp.notifications

import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.ErrorState
import com.asur.gymapp.ui.LoadingState
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.SectionLabel
import com.asur.gymapp.ui.Spacing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/** Which time the picker dialog is editing. */
private enum class TimeField { WORKOUT, MEAL, QUIET_START, QUIET_END }

@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    viewModel: NotificationSettingsViewModel = viewModel { NotificationSettingsViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val current = state

    // Re-checked whenever the screen comes back, e.g. from Android settings.
    var systemEnabled by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        systemEnabled = notificationsEnabled()
        onPauseOrDispose { }
    }

    val snackbar = remember { SnackbarHostState() }
    val error = (current as? NotificationSettingsUiState.Loaded)?.error
    LaunchedEffect(error) {
        if (error != null) {
            snackbar.showSnackbar(error)
            viewModel.onErrorShown()
        }
    }

    var editingTime by remember { mutableStateOf<TimeField?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = Spacing.sm, end = Spacing.screen, top = Spacing.sm, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(22.dp))
                }
                Text("Notification settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }

            when (current) {
                is NotificationSettingsUiState.Loading -> LoadingState()
                is NotificationSettingsUiState.Failed -> ErrorState(
                    title = "Couldn't load your settings",
                    message = current.message,
                    onRetry = viewModel::load
                )
                is NotificationSettingsUiState.Loaded -> SettingsContent(
                    prefs = current.prefs,
                    systemEnabled = systemEnabled,
                    onChange = viewModel::onChange,
                    onPickTime = { editingTime = it },
                )
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    val prefs = (current as? NotificationSettingsUiState.Loaded)?.prefs
    val field = editingTime
    if (prefs != null && field != null) {
        val (initial, title) = when (field) {
            TimeField.WORKOUT -> prefs.workout_reminder_time to "Workout reminder"
            TimeField.MEAL -> prefs.meal_reminder_time to "Meal reminder"
            TimeField.QUIET_START -> prefs.quiet_start to "Quiet hours start"
            TimeField.QUIET_END -> prefs.quiet_end to "Quiet hours end"
        }
        TimePickerDialog(
            title = title,
            initial = initial,
            onDismiss = { editingTime = null },
            onConfirm = { h, m ->
                val value = timeOfDayString(h, m)
                viewModel.onChange {
                    when (field) {
                        TimeField.WORKOUT -> it.copy(workout_reminder_time = value)
                        TimeField.MEAL -> it.copy(meal_reminder_time = value)
                        TimeField.QUIET_START -> it.copy(quiet_start = value)
                        TimeField.QUIET_END -> it.copy(quiet_end = value)
                    }
                }
                editingTime = null
            }
        )
    }
}

@Composable
private fun SettingsContent(
    prefs: NotificationPrefs,
    systemEnabled: Boolean,
    onChange: ((NotificationPrefs) -> NotificationPrefs) -> Unit,
    onPickTime: (TimeField) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screen)
            .padding(bottom = Spacing.xxxl)
    ) {
        if (!systemEnabled) {
            PermissionBanner(onTurnOn = ::openNotificationSettings)
        }

        SettingsGroup("Reminders") {
            ToggleRow(
                title = "Workout reminder",
                subtitle = "If you haven't logged a workout by",
                checked = prefs.workout_reminder,
                onCheckedChange = { v -> onChange { it.copy(workout_reminder = v) } },
                time = formatTimeOfDay(prefs.workout_reminder_time),
                onTimeClick = { onPickTime(TimeField.WORKOUT) },
            )
            RowDivider()
            ToggleRow(
                title = "Meal reminder",
                subtitle = "If you haven't logged any food by",
                checked = prefs.meal_reminder,
                onCheckedChange = { v -> onChange { it.copy(meal_reminder = v) } },
                time = formatTimeOfDay(prefs.meal_reminder_time),
                onTimeClick = { onPickTime(TimeField.MEAL) },
            )
        }

        SettingsGroup("Your progress") {
            ToggleRow("Streaks", "Milestones, and a fresh start if one breaks", prefs.streaks,
                { v -> onChange { it.copy(streaks = v) } })
            RowDivider()
            ToggleRow("Personal records", "When you lift heavier than ever", prefs.personal_records,
                { v -> onChange { it.copy(personal_records = v) } })
            RowDivider()
            ToggleRow("Weekly recap", "Sundays at 6 PM", prefs.weekly_recap,
                { v -> onChange { it.copy(weekly_recap = v) } })
        }

        SettingsGroup("Friends") {
            ToggleRow("Friends' workouts and meals", "Delivered silently, grouped together", prefs.friend_activity,
                { v -> onChange { it.copy(friend_activity = v) } })
            RowDivider()
            ToggleRow("Friends' PRs and streaks", "Big moments from your groups", prefs.friend_highlights,
                { v -> onChange { it.copy(friend_highlights = v) } })
            RowDivider()
            ToggleRow("Group joins", "When someone joins a group you made", prefs.group_joins,
                { v -> onChange { it.copy(group_joins = v) } })
        }

        SettingsGroup("Leaderboard") {
            ToggleRow("Rank changes", "Reaching #1, moving up, or getting passed", prefs.leaderboard,
                { v -> onChange { it.copy(leaderboard = v) } })
        }

        SettingsGroup("Quiet hours") {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable { onChange { it.copy(quiet_hours = !it.quiet_hours) } }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.AccentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Text("Quiet hours", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(2.dp))
                    Text("Nothing buzzes. Everything still waits in your inbox.", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(Spacing.md))
                Switch(checked = prefs.quiet_hours, onCheckedChange = { v -> onChange { it.copy(quiet_hours = v) } })
            }
            if (prefs.quiet_hours) {
                RowDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = Spacing.md, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuietTimeButton("From", formatTimeOfDay(prefs.quiet_start), Modifier.weight(1f)) { onPickTime(TimeField.QUIET_START) }
                    QuietTimeButton("To", formatTimeOfDay(prefs.quiet_end), Modifier.weight(1f)) { onPickTime(TimeField.QUIET_END) }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        val linkShape = RoundedCornerShape(Radius.control)
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp)
                .clip(linkShape)
                .border(1.dp, AppColors.Divider, linkShape)
                .clickable(onClick = ::openNotificationSettings),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sound and vibration in Android settings", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Turning a type off here stops the push and the inbox entry.",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PermissionBanner(onTurnOn: () -> Unit) {
    val shape = RoundedCornerShape(Radius.card)
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs)
            .clip(shape)
            .background(accent.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = 0.28f), shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Notifications are off for KineZen", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text("Turn them on in Android settings to get reminders.", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(Spacing.md))
        Box(
            modifier = Modifier.height(36.dp).clip(RoundedCornerShape(12.dp)).background(accent)
                .clickable(onClick = onTurnOn).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Turn on", style = MaterialTheme.typography.labelLarge, color = AppColors.OnAccent)
        }
    }
}

@Composable
private fun SettingsGroup(label: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(Spacing.xl))
    SectionLabel(label)
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape),
        content = content
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(color = AppColors.Divider)
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    time: String? = null,
    onTimeClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        if (time != null && onTimeClick != null) {
            Spacer(Modifier.width(Spacing.md))
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier.height(32.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, AppColors.Divider, shape)
                    .clickable(enabled = checked, onClick = onTimeClick)
                    .padding(horizontal = Spacing.md),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    time,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (checked) MaterialTheme.colorScheme.onSurface else AppColors.TextTertiary
                )
            }
        }
        Spacer(Modifier.width(Spacing.md))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun QuietTimeButton(label: String, time: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier.height(56.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, AppColors.Divider, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
        Spacer(Modifier.height(2.dp))
        Text(time, style = MaterialTheme.typography.titleSmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
) {
    val (h, m) = parseTimeOfDay(initial)
    val pickerState = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            TimePicker(
                state = pickerState,
                colors = TimePickerDefaults.colors(
                    clockDialColor = MaterialTheme.colorScheme.surfaceVariant,
                    selectorColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    timeSelectorSelectedContainerColor = AppColors.AccentContainer,
                    timeSelectorSelectedContentColor = AppColors.OnAccentContainer,
                    timeSelectorUnselectedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    periodSelectorSelectedContainerColor = AppColors.AccentContainer,
                    periodSelectorSelectedContentColor = AppColors.OnAccentContainer,
                    periodSelectorBorderColor = AppColors.Divider,
                    periodSelectorUnselectedContainerColor = Color.Transparent,
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pickerState.hour, pickerState.minute) }) {
                Text("Set", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
