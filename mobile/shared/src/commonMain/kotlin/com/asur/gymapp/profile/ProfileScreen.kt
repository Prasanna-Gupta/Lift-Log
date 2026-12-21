package com.asur.gymapp.profile

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.Goal
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.formatDayMonth
import com.asur.gymapp.core.formatMonthYear
import com.asur.gymapp.core.kgToLb
import com.asur.gymapp.core.lbToKg
import com.asur.gymapp.core.logDateForNow
import com.asur.gymapp.core.oneDecimal
import com.asur.gymapp.notifications.NotificationRoute
import com.asur.gymapp.notifications.NotificationRouter
import com.asur.gymapp.notifications.NotificationsScreen
import com.asur.gymapp.progress.ProgressPhotosScreen
import com.asur.gymapp.progress.ProgressScreen
import com.asur.gymapp.progress.logWeightQuick
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.ErrorState
import com.asur.gymapp.ui.LoadingState
import com.asur.gymapp.ui.NavBarClearance
import com.asur.gymapp.ui.PrimaryButton
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.SectionLabel
import com.asur.gymapp.ui.SheetHeader
import com.asur.gymapp.ui.Spacing

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    onNestedChange: (Boolean) -> Unit = {},
    // An initializer is required in common code; see NotificationsScreen.
    viewModel: ProfileViewModel = viewModel { ProfileViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val data = state.data
    val profile = data?.profile
    val streak = data?.streak
    val weightKg = data?.weightKg
    val workoutCount = data?.workoutCount ?: 0
    val unreadCount = data?.unreadCount ?: 0
    val activeDates = data?.activeDates.orEmpty()

    // Saveable, so rotating inside Progress, Photos, Notifications or the
    // editor no longer drops back to the profile tab.
    var editing by rememberSaveable { mutableStateOf(false) }
    var showPhotos by rememberSaveable { mutableStateOf(false) }
    var showProgress by rememberSaveable { mutableStateOf(false) }
    var showNotifications by rememberSaveable { mutableStateOf(false) }
    var showLogWeight by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(editing, showPhotos, showProgress, showNotifications, showLogWeight) {
        onNestedChange(editing || showPhotos || showProgress || showNotifications || showLogWeight)
    }

    // A tapped notification that belongs to Profile (a streak) or Progress
    // (a PR, the weekly recap). Leaves the editor alone so edits aren't lost.
    val pendingTap by NotificationRouter.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pendingTap) {
        val tap = pendingTap ?: return@LaunchedEffect
        when (tap.route) {
            NotificationRoute.PROFILE -> {
                showPhotos = false
                showProgress = false
                showNotifications = false
                showLogWeight = false
            }
            NotificationRoute.PROGRESS -> {
                showPhotos = false
                showNotifications = false
                showLogWeight = false
                showProgress = true
            }
            else -> return@LaunchedEffect
        }
        viewModel.refreshUnreadCount()
        NotificationRouter.consume(tap)
    }

    // Once per visit to the tab, not on every rotation.
    var refreshedThisVisit by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!refreshedThisVisit) {
            refreshedThisVisit = true
            viewModel.onShown()
        }
    }

    if (showProgress) {
        ProgressScreen(onBack = { showProgress = false })
        return
    }
    if (showPhotos) {
        ProgressPhotosScreen(onBack = { showPhotos = false })
        return
    }
    if (showNotifications) {
        NotificationsScreen(onBack = {
            showNotifications = false
            viewModel.refreshUnreadCount()
        })
        return
    }
    if (editing) {
        val p = profile
        if (p != null) {
            EditProfileScreen(
                profile = p,
                currentWeightKg = weightKg ?: 70.0,
                onBack = { editing = false },
                onSaved = {
                    editing = false
                    viewModel.load()
                }
            )
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen)
        ) {
            Spacer(Modifier.height(Spacing.xxl))
            val loadError = state.loadError
            if (state.loading && data == null) {
                LoadingState()
            } else if (loadError != null) {
                ErrorState(title = "Couldn't load your profile", message = loadError, onRetry = viewModel::load)
            } else {
                val p = profile
                ProfileHeader(
                    name = p?.name,
                    avatarUrl = p?.avatar_url,
                    memberSince = p?.created_at?.let { "Member since ${formatMonthYear(it)}" },
                    onEdit = { editing = true }
                )
                Spacer(Modifier.height(18.dp))
                StreakCard(
                    current = streak?.current_streak ?: 0,
                    longest = streak?.longest_streak ?: 0,
                    lastLogged = streak?.last_logged_date,
                    savedAfterMiss = streak?.warning_used == true,
                    workoutCount = workoutCount,
                    activeDates = activeDates
                )
                Spacer(Modifier.height(Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ShortcutTile(Icons.AutoMirrored.Filled.ShowChart, "Progress", modifier = Modifier.weight(1f)) { showProgress = true }
                    ShortcutTile(Icons.Filled.PhotoCamera, "Photos", modifier = Modifier.weight(1f)) { showPhotos = true }
                    ShortcutTile(Icons.Filled.Notifications, "Alerts", badgeCount = unreadCount, modifier = Modifier.weight(1f)) { showNotifications = true }
                }

                Spacer(Modifier.height(Spacing.xl))
                SectionLabel("Body & goals")
                GroupCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Weight", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(weightKg?.let { "${it.oneDecimal()} kg" } ?: "—", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(
                            "Log",
                            style = MaterialTheme.typography.labelMedium,
                            color = AppColors.OnAccentContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(AppColors.AccentContainer)
                                .clickable { showLogWeight = true }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    RowDivider()
                    DetailRow("Height", p?.height_cm?.let { "${it.toInt()} cm" } ?: "—")
                    RowDivider()
                    DetailRow("Age", ageLabel(p?.date_of_birth, LocalDate.parse(logDateForNow())))
                    RowDivider()
                    DetailRow(
                        "Activity",
                        p?.activity_level?.let { runCatching { ActivityLevel.valueOf(it) }.getOrNull() }
                            ?.let { "${it.title()} · ${it.detail()}" } ?: "—"
                    )
                    RowDivider()
                    DetailRow("Goal", p?.goal?.let { runCatching { Goal.valueOf(it).label }.getOrNull() } ?: "—")
                }

                Spacer(Modifier.height(Spacing.xl))
                SectionLabel("Connected apps")
                HealthConnectCard()

                Spacer(Modifier.height(Spacing.xl))
                SectionLabel("Shared with your groups")
                GroupCard {
                    PrivacyToggleRow(
                        title = "Workouts",
                        subtitle = "Show in the group feed",
                        checked = PrivacySetting.WORKOUTS.isOn(p),
                        onCheckedChange = { viewModel.onPrivacyChanged(PrivacySetting.WORKOUTS, it) }
                    )
                    RowDivider()
                    PrivacyToggleRow(
                        title = "Diet",
                        subtitle = "Show in the group feed",
                        checked = PrivacySetting.DIET.isOn(p),
                        onCheckedChange = { viewModel.onPrivacyChanged(PrivacySetting.DIET, it) }
                    )
                    RowDivider()
                    PrivacyToggleRow(
                        title = "Cardio and steps",
                        subtitle = "Show in the group feed",
                        checked = PrivacySetting.CARDIO.isOn(p),
                        onCheckedChange = { viewModel.onPrivacyChanged(PrivacySetting.CARDIO, it) }
                    )
                    RowDivider()
                    PrivacyToggleRow(
                        title = "Who's active today",
                        subtitle = "Show me in the status row on Home",
                        checked = PrivacySetting.STATUS_ROW.isOn(p),
                        onCheckedChange = { viewModel.onPrivacyChanged(PrivacySetting.STATUS_ROW, it) }
                    )
                    RowDivider()
                    PrivacyToggleRow(
                        title = "Leaderboard",
                        subtitle = "Appear in group rankings",
                        checked = PrivacySetting.LEADERBOARD.isOn(p),
                        onCheckedChange = { viewModel.onPrivacyChanged(PrivacySetting.LEADERBOARD, it) }
                    )
                }

                state.actionError?.let {
                    Spacer(Modifier.height(14.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 4.dp))
                }
                Spacer(Modifier.height(Spacing.xl))
                SignOutButton(onClick = viewModel::onSignOut)
                Spacer(Modifier.height(NavBarClearance))
            }
        }
    }

    if (showLogWeight) {
        LogWeightSheet(
            currentWeightKg = weightKg,
            onDismiss = { showLogWeight = false },
            onSaved = {
                showLogWeight = false
                viewModel.load()
            }
        )
    }
}

@Composable
private fun ProfileHeader(name: String?, avatarUrl: String?, memberSince: String?, onEdit: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Violet ring around the photo, with a thin gap in the background colour.
        Box(
            modifier = Modifier.size(64.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)))
                .padding(2.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background)
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            if (avatarUrl != null) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().clip(CircleShape).background(AppColors.AccentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(initialsFor(name), style = MaterialTheme.typography.titleLarge, color = AppColors.OnAccentContainer)
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(name ?: "You", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            memberSince?.let {
                Spacer(Modifier.height(3.dp))
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        val pill = RoundedCornerShape(18.dp)
        Row(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(pill)
                .background(AppColors.AccentContainerDim)
                .border(1.dp, AppColors.AccentContainer, pill)
                .clickable(onClick = onEdit)
                .padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Edit, contentDescription = null, tint = AppColors.OnAccentContainer, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text("Edit", style = MaterialTheme.typography.labelLarge, color = AppColors.OnAccentContainer)
        }
    }
}

@Composable
private fun StreakCard(
    current: Int,
    longest: Int,
    lastLogged: String?,
    savedAfterMiss: Boolean,
    workoutCount: Int,
    activeDates: Set<String>,
) {
    val shape = RoundedCornerShape(20.dp)
    val animatedStreak by animateIntAsState(
        targetValue = current,
        animationSpec = tween(durationMillis = 800),
        label = "streak"
    )
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(AppColors.AccentContainerDim)
            .border(1.dp, AppColors.AccentContainer, shape)
            .padding(Spacing.lg)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = AppColors.OnAccent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    buildAnnotatedString {
                        append("$animatedStreak")
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = MaterialTheme.typography.bodyMedium.fontSize)) {
                            append(" day streak")
                        }
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onSurface)
                )
                Text(
                    buildString {
                        append("Longest ${if (longest == 1) "1 day" else "$longest days"}")
                        lastLogged?.let { append(" · last logged ${formatDayMonth(it)}") }
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (savedAfterMiss) {
            Spacer(Modifier.height(10.dp))
            Text("Saved after a missed day", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(Spacing.lg))
        HorizontalDivider(color = AppColors.AccentContainer)
        Spacer(Modifier.height(Spacing.md))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("LAST 12 WEEKS", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(if (workoutCount == 1) "1 workout" else "$workoutCount workouts", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(Spacing.md))
        StreakHeatmap(activeDates = activeDates)
    }
}

@Composable
private fun ShortcutTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(Radius.card)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = 14.dp)
    ) {
        Column {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd)
                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (badgeCount > 9) "9+" else "$badgeCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppColors.OnAccent
                )
            }
        }
    }
}

@Composable
private fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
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
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(Spacing.lg))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PrivacyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(14.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SignOutButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(Radius.control)
    Box(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(AppColors.Destructive.copy(alpha = 0.08f))
            .border(1.dp, AppColors.Destructive.copy(alpha = 0.45f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("Sign out", style = MaterialTheme.typography.labelLarge, color = AppColors.Destructive)
    }
}

@Composable
fun EditProfileScreen(
    profile: UserProfileRow,
    currentWeightKg: Double,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    // Every field is saveable, so rotating mid-edit keeps what was typed.
    // The enums are saved by name, which any platform can store.
    var weightIsKg by rememberSaveable { mutableStateOf(profile.unit_preference != "imperial") }
    var heightIsCm by rememberSaveable { mutableStateOf(profile.unit_preference != "imperial") }
    var weightText by rememberSaveable {
        mutableStateOf(
            if (weightIsKg) currentWeightKg.oneDecimal()
            else kgToLb(currentWeightKg).oneDecimal()
        )
    }
    val startCm = profile.height_cm ?: 170.0
    val startFeetInches = cmToFeetInches(startCm)
    var heightCmText by rememberSaveable { mutableStateOf(startCm.roundToInt().toString()) }
    var heightFtText by rememberSaveable { mutableStateOf(startFeetInches.feet.toString()) }
    var heightInText by rememberSaveable { mutableStateOf(startFeetInches.inches.toString()) }
    var activityName by rememberSaveable { mutableStateOf(profile.activity_level) }
    var goalName by rememberSaveable { mutableStateOf(profile.goal) }
    val activityLevel = activityName?.let { runCatching { ActivityLevel.valueOf(it) }.getOrNull() }
    val goal = goalName?.let { runCatching { Goal.valueOf(it) }.getOrNull() }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var dirty by rememberSaveable { mutableStateOf(false) }
    fun resolvedWeightKg(): Double? {
        val v = weightText.toDoubleOrNull() ?: return null
        return if (weightIsKg) v else lbToKg(v)
    }
    fun resolvedHeightCm(): Double? {
        return if (heightIsCm) {
            heightCmText.toDoubleOrNull()
        } else {
            val ft = heightFtText.toIntOrNull() ?: return null
            val inch = heightInText.toIntOrNull() ?: 0
            feetInchesToCm(ft, inch)
        }
    }
    fun attemptBack() {
        if (dirty) showDiscardDialog = true else onBack()
    }
    fun save() {
        val kg = resolvedWeightKg()
        val cm = resolvedHeightCm()
        val problem = profileEditError(kg, cm, activityLevel, goal)
        if (problem != null || kg == null || cm == null || activityLevel == null || goal == null) {
            errorMessage = problem
            return
        }
        scope.launch {
            saving = true
            errorMessage = null
            try {
                updateProfileDetails(kg, cm, activityLevel.name, goal.name)
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = "Couldn't save. ${e.message}"
            } finally {
                saving = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.xs, end = Spacing.screen, top = Spacing.sm, bottom = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { attemptBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(22.dp))
            }
            Text("Edit profile", style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen)
        ) {
            Spacer(Modifier.height(Spacing.md))
            SectionLabel("Measurements")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                MeasureCard(
                    label = "Weight",
                    units = listOf("kg", "lb"),
                    selectedUnit = if (weightIsKg) 0 else 1,
                    onUnitSelected = { idx ->
                        val toKg = idx == 0
                        if (toKg != weightIsKg) {
                            val v = weightText.toDoubleOrNull()
                            if (v != null) {
                                weightText = if (toKg) lbToKg(v).oneDecimal() else kgToLb(v).oneDecimal()
                            }
                            weightIsKg = toKg
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    BigNumberField(value = weightText, onValueChange = { weightText = it; dirty = true }, modifier = Modifier.weight(1f))
                    UnitSuffix(if (weightIsKg) "kg" else "lb")
                }
                MeasureCard(
                    label = "Height",
                    units = listOf("cm", "ft"),
                    selectedUnit = if (heightIsCm) 0 else 1,
                    onUnitSelected = { idx ->
                        val toCm = idx == 0
                        if (toCm != heightIsCm) {
                            if (toCm) {
                                val ft = heightFtText.toIntOrNull() ?: 0
                                val inch = heightInText.toIntOrNull() ?: 0
                                heightCmText = feetInchesToCm(ft, inch).roundToInt().toString()
                            } else {
                                val cm = heightCmText.toDoubleOrNull() ?: 0.0
                                val fi = cmToFeetInches(cm)
                                heightFtText = fi.feet.toString()
                                heightInText = fi.inches.toString()
                            }
                            heightIsCm = toCm
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    if (heightIsCm) {
                        BigNumberField(value = heightCmText, onValueChange = { heightCmText = it; dirty = true }, modifier = Modifier.weight(1f))
                        UnitSuffix("cm")
                    } else {
                        BigNumberField(value = heightFtText, onValueChange = { heightFtText = it; dirty = true }, modifier = Modifier.weight(1f))
                        UnitSuffix("ft")
                        Spacer(Modifier.width(6.dp))
                        BigNumberField(value = heightInText, onValueChange = { heightInText = it; dirty = true }, modifier = Modifier.weight(1f))
                        UnitSuffix("in")
                    }
                }
            }

            Spacer(Modifier.height(Spacing.xl))
            SectionLabel("Activity")
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ActivityLevel.entries.forEach { level ->
                    ChoiceRow(
                        title = level.title(),
                        subtitle = level.detail(),
                        selected = level == activityLevel,
                        onClick = { activityName = level.name; dirty = true }
                    )
                }
            }

            Spacer(Modifier.height(Spacing.xl))
            SectionLabel("Goal")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Goal.entries.forEach { g ->
                    GoalChip(
                        label = g.shortName(),
                        selected = g == goal,
                        onClick = { goalName = g.name; dirty = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            errorMessage?.let {
                Spacer(Modifier.height(14.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 4.dp))
            }
            Spacer(Modifier.height(Spacing.xl))
        }

        // Pinned save bar. It used to sit 124dp above the bottom, leaving a big gap.
        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
            HorizontalDivider(color = AppColors.Divider)
            PrimaryButton(
                text = "Save changes",
                onClick = { save() },
                loading = saving,
                modifier = Modifier.padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.md, bottom = Spacing.xxl)
            )
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium,
            title = { Text("Discard changes?", style = MaterialTheme.typography.titleMedium) },
            text = { Text("Your edits won't be saved.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = { showDiscardDialog = false; onBack() }) {
                    Text("Discard", color = AppColors.Destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep editing", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

/** A measurement card: label and unit switch on top, the big input below. */
@Composable
private fun MeasureCard(
    label: String,
    units: List<String>,
    selectedUnit: Int,
    onUnitSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    field: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Radius.card)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .padding(Spacing.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            UnitToggle(options = units, selectedIndex = selectedUnit, onSelect = onUnitSelected)
        }
        Spacer(Modifier.height(10.dp))
        val fieldShape = RoundedCornerShape(12.dp)
        Row(
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(fieldShape)
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, if (focused) MaterialTheme.colorScheme.primary else AppColors.Divider, fieldShape)
                .onFocusChanged { focused = it.hasFocus }
                .padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            content = field
        )
    }
}

@Composable
private fun BigNumberField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    BasicTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() || it == '.' }.take(6)) },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@Composable
private fun UnitSuffix(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun UnitToggle(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { i, label ->
            val active = i == selectedIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) AppColors.OnAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ChoiceRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Radius.control)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else AppColors.Divider, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(Spacing.md))
        if (selected) {
            Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        } else {
            Box(modifier = Modifier.size(20.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape))
        }
    }
}

@Composable
private fun GoalChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else AppColors.Divider, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = if (selected) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogWeightSheet(currentWeightKg: Double?, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var weightText by remember { mutableStateOf(currentWeightKg?.oneDecimal() ?: "") }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier.padding(top = 10.dp).width(36.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp)).background(AppColors.Divider)
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen).padding(top = Spacing.lg, bottom = 28.dp)) {
            SheetHeader(title = "Log weight", subtitle = "Today, ${formatDayMonth(logDateForNow())}")
            val fieldShape = RoundedCornerShape(Radius.card)
            Row(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .clip(fieldShape)
                    .background(MaterialTheme.colorScheme.background)
                    .border(1.dp, MaterialTheme.colorScheme.primary, fieldShape)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = weightText,
                    onValueChange = { raw -> weightText = raw.filter { it.isDigit() || it == '.' }.take(6) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.displaySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Text("kg", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            errorMessage?.let {
                Spacer(Modifier.height(Spacing.sm))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(Spacing.lg))
            val weight = weightText.toDoubleOrNull()
            val valid = weight != null && weight in 20.0..400.0
            PrimaryButton(
                text = "Save",
                enabled = valid,
                loading = saving,
                onClick = {
                    val w = weight ?: return@PrimaryButton
                    scope.launch {
                        saving = true
                        errorMessage = null
                        try {
                            logWeightQuick(w)
                            onSaved()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            errorMessage = "Couldn't save. ${e.message}"
                        } finally {
                            saving = false
                        }
                    }
                }
            )
        }
    }
}
