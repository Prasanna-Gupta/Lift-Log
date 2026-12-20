package com.asur.gymapp.feed

import com.asur.gymapp.notifications.NotificationRoute
import com.asur.gymapp.notifications.NotificationRouter

import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import com.asur.gymapp.ui.PrimaryButton
import androidx.compose.ui.text.style.TextOverflow
import com.asur.gymapp.ui.NavBarClearance
import com.asur.gymapp.ui.Spacing
import com.asur.gymapp.ui.ErrorState
import com.asur.gymapp.ui.MessageState
import com.asur.gymapp.ui.KzCard
import com.asur.gymapp.ui.LoadingState
import com.asur.gymapp.core.FeedItem
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.supabase
import com.asur.gymapp.ui.AppColors

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import androidx.compose.material.icons.filled.Favorite

private enum class GroupSheetStep { MENU, CREATE, JOIN, CREATED }

@OptIn(ExperimentalTime::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeFeedScreen(
    onNestedChange: (Boolean) -> Unit = {},
    /** Switches to Log > Workout, from the empty feed's button. */
    onLogWorkout: () -> Unit = {},
    // An initializer is required in common code; see NotificationsScreen.
    viewModel: HomeFeedViewModel = viewModel { HomeFeedViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val groups = state.groups
    val selectedGroupId = state.selectedGroupId
    val loadingGroups = state.loadingGroups && groups.isEmpty()
    val tab = state.tab
    val refreshing = state.refreshing
    val errorMessage = state.error
    val groupStatus = state.feed?.status.orEmpty()
    val loadingFeed = state.feed == null
    val leaderboard = state.leaderboard.orEmpty()
    val loadingLeaderboard = state.leaderboard == null

    var showGroupSheet by rememberSaveable { mutableStateOf(false) }
    var showInviteSheet by rememberSaveable { mutableStateOf(false) }
    var groupPendingDelete by remember { mutableStateOf<GroupRow?>(null) }

    // Saveable, so rotating inside a post's detail keeps it open.
    var selectedWorkoutId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDietLogId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedWorkoutId, selectedDietLogId) {
        onNestedChange(selectedWorkoutId != null || selectedDietLogId != null)
    }

    // Once per visit to the tab, not on every rotation.
    var refreshedThisVisit by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!refreshedThisVisit) {
            refreshedThisVisit = true
            viewModel.onShown()
        }
    }

    // A tapped notification that belongs to Home: close any open post, then
    // show the leaderboard or the post it's about.
    val pendingTap by NotificationRouter.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pendingTap) {
        val tap = pendingTap ?: return@LaunchedEffect
        when (tap.route) {
            NotificationRoute.HOME -> {
                selectedWorkoutId = null
                selectedDietLogId = null
            }
            NotificationRoute.LEADERBOARD -> {
                selectedWorkoutId = null
                selectedDietLogId = null
                viewModel.openLeaderboard(tap.referenceId.takeIf { tap.referenceType == "group" })
            }
            NotificationRoute.FEED_DETAIL -> when (tap.referenceType) {
                "workout" -> { selectedDietLogId = null; selectedWorkoutId = tap.referenceId }
                "diet" -> { selectedWorkoutId = null; selectedDietLogId = tap.referenceId }
                else -> { selectedWorkoutId = null; selectedDietLogId = null }
            }
            else -> return@LaunchedEffect
        }
        NotificationRouter.consume(tap)
    }

    selectedWorkoutId?.let { id ->
        WorkoutDetailScreen(workoutId = id, onBack = { selectedWorkoutId = null })
        return
    }
    selectedDietLogId?.let { id ->
        DietDetailScreen(dietLogId = id, onBack = { selectedDietLogId = null })
        return
    }

    val grouped = state.feed?.groups.orEmpty()

    val me = supabase.auth.currentUserOrNull()
    val myUserId = me?.id
    // First name for the greeting: the Google account name, else the
    // profile name from the group status, else just "Good evening".
    val firstName = remember(me, groupStatus) {
        val fromAccount = me?.userMetadata?.get("full_name")?.jsonPrimitive?.contentOrNull
        val fromProfile = groupStatus.firstOrNull { it.first.id == myUserId }?.first?.name
        (fromAccount ?: fromProfile)?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotEmpty() }
    }
    val selectedGroup = groups.find { it.id == selectedGroupId }

    // One scrolling list for the whole page, with pull to refresh anywhere.
    // The Feed / Leaderboard switch sticks to the top once you scroll.
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = viewModel::onPullToRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = NavBarClearance)
        ) {
            item(key = "header") {
                HomeHeader(
                    firstName = firstName,
                    showInvite = selectedGroupId != null,
                    onInvite = { showInviteSheet = true }
                )
                Spacer(Modifier.height(18.dp))
            }

            if (loadingGroups) {
                item(key = "loading-groups") { LoadingState() }
            } else {
                item(key = "groups") {
                    GroupPills(
                        groups = groups,
                        selectedGroupId = selectedGroupId,
                        onSelect = viewModel::onGroupSelected,
                        onAddClick = { showGroupSheet = true },
                        onLongPress = { groupPendingDelete = it }
                    )
                    Spacer(Modifier.height(Spacing.lg))
                }

                if (groups.isEmpty() && errorMessage != null) {
                    item(key = "groups-error") {
                        ErrorState(title = "Couldn't load your groups", message = errorMessage, onRetry = { viewModel.loadGroups() })
                    }
                } else if (groups.isEmpty()) {
                    item(key = "no-groups") {
                        MessageState(
                            title = "No groups yet",
                            body = "Create a group or join one with a code to see your crew's activity and leaderboard.",
                            icon = Icons.Filled.Groups,
                            actionLabel = "Create or join a group",
                            onAction = { showGroupSheet = true }
                        )
                    }
                } else {
                    if (tab == HomeTab.FEED && groupStatus.isNotEmpty()) {
                        item(key = "today") {
                            TodayCard(groupName = selectedGroup?.name ?: "your group", members = groupStatus, myUserId = myUserId)
                            Spacer(Modifier.height(Spacing.sm))
                        }
                    }

                    stickyHeader(key = "tabs") {
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(vertical = Spacing.sm)
                        ) {
                            HomeTabSwitch(tab = tab, onTabChange = viewModel::onTabSelected)
                        }
                    }

                    errorMessage?.let {
                        item(key = "content-error") {
                            Text(
                                it,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.sm)
                            )
                        }
                    }

                    when (tab) {
                        HomeTab.FEED -> {
                            if (loadingFeed) {
                                item(key = "loading-feed") { LoadingState() }
                            } else if (grouped.isEmpty()) {
                                item(key = "empty-feed") {
                                    Spacer(Modifier.height(6.dp))
                                    EmptyFeedCard(groupName = selectedGroup?.name ?: "your group", onLogWorkout = onLogWorkout)
                                }
                            } else {
                                items(grouped, key = { it.userId + it.entries.first().id }) { group ->
                                    FeedPostCard(
                                        group = group,
                                        myUserId = myUserId,
                                        onOpenWorkout = { selectedWorkoutId = it },
                                        onOpenDiet = { selectedDietLogId = it },
                                        modifier = Modifier
                                            .padding(horizontal = Spacing.screen, vertical = 5.dp)
                                            .animateItem(
                                                fadeInSpec = tween(durationMillis = 400),
                                                placementSpec = tween(durationMillis = 400),
                                                fadeOutSpec = tween(durationMillis = 200)
                                            )
                                    )
                                }
                            }
                        }
                        HomeTab.LEADERBOARD -> {
                            item(key = "leaderboard") {
                                Spacer(Modifier.height(Spacing.sm))
                                if (loadingLeaderboard) {
                                    LoadingState()
                                } else {
                                    LeaderboardSection(entries = leaderboard, myUserId = myUserId)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGroupSheet) {
        GroupSheet(
            onDismiss = { showGroupSheet = false },
            onGroupReady = { group ->
                viewModel.onGroupReady(group)
                showGroupSheet = false
            }
        )
    }

    if (showInviteSheet) {
        val currentGroup = groups.find { it.id == selectedGroupId }
        if (currentGroup != null) {
            InviteSheet(group = currentGroup, onDismiss = { showInviteSheet = false })
        }
    }

    groupPendingDelete?.let { group ->
        val userId = supabase.auth.currentUserOrNull()?.id
        val isCreator = group.created_by == userId

        AlertDialog(
            onDismissRequest = { groupPendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium,
            title = {
                Text(
                    if (isCreator) "Delete \"${group.name}\"?" else "Leave \"${group.name}\"?",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    if (isCreator) "This removes the group for everyone in it. This can't be undone."
                    else "You'll need a new invite code to rejoin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    groupPendingDelete = null
                    viewModel.onRemoveGroup(group, isCreator)
                }) {
                    Text(if (isCreator) "Delete" else "Leave", color = AppColors.Destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { groupPendingDelete = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupSheet(onDismiss: () -> Unit, onGroupReady: (GroupRow) -> Unit) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(GroupSheetStep.MENU) }
    var nameText by remember { mutableStateOf("") }
    var codeText by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var createdGroup by remember { mutableStateOf<GroupRow?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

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
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Spacer(Modifier.height(4.dp))

            when (step) {
                GroupSheetStep.MENU -> {
                    Text("Groups", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "Create a new group or join one with a code",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))

                    SheetActionRow(icon = Icons.Filled.Add, label = "Create a group") {
                        error = null; step = GroupSheetStep.CREATE
                    }
                    Spacer(Modifier.height(10.dp))
                    SheetActionRow(icon = Icons.Filled.Groups, label = "Join with a code") {
                        error = null; step = GroupSheetStep.JOIN
                    }
                    Spacer(Modifier.height(16.dp))
                    Box(modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("Cancel", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                GroupSheetStep.CREATE -> {
                    Text("Create a group", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(18.dp))
                    SheetTextField(value = nameText, onValueChange = { nameText = it }, placeholder = "Group name")
                    error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(18.dp))
                    SheetPrimaryButton(
                        label = if (loading) "Creating" else "Create",
                        enabled = nameText.isNotBlank() && !loading
                    ) {
                        scope.launch {
                            loading = true; error = null
                            try {
                                val group = createGroup(nameText.trim())
                                createdGroup = group
                                step = GroupSheetStep.CREATED
                            } catch (e: Exception) {
                                error = "Couldn't create the group. ${e.message}"
                            } finally {
                                loading = false
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth().clickable { step = GroupSheetStep.MENU }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("Back", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                GroupSheetStep.CREATED -> {
                    val clipboard = LocalClipboardManager.current
                    var copied by remember { mutableStateOf(false) }
                    val group = createdGroup!!

                    Text("Group created", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "Share this code to invite people to \"${group.name}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(20.dp))

                    InviteCodeBoxes(group.invite_code)
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (copied) AppColors.AccentContainer else MaterialTheme.colorScheme.primary)
                            .clickable {
                                clipboard.setText(AnnotatedString(group.invite_code))
                                copied = true
                            }
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = if (copied) MaterialTheme.colorScheme.primary else AppColors.OnAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (copied) "Copied" else "Copy code",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (copied) MaterialTheme.colorScheme.primary else AppColors.OnAccent
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().clickable { onGroupReady(group) }.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Done", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                GroupSheetStep.JOIN -> {
                    Text("Join with a code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(18.dp))
                    SheetTextField(
                        value = codeText,
                        onValueChange = { codeText = it.uppercase().take(6) },
                        placeholder = "6-character code"
                    )
                    error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(18.dp))
                    SheetPrimaryButton(
                        label = if (loading) "Joining" else "Join",
                        enabled = codeText.length == 6 && !loading
                    ) {
                        scope.launch {
                            loading = true; error = null
                            try {
                                val group = joinGroupViaCode(codeText)
                                onGroupReady(group)
                            } catch (e: Exception) {
                                error = "Invalid code, or something went wrong."
                            } finally {
                                loading = false
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth().clickable { step = GroupSheetStep.MENU }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("Back", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(CircleShape).background(AppColors.AccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SheetTextField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Box(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextTertiary)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SheetPrimaryButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    PrimaryButton(text = label, onClick = onClick, enabled = enabled)
}
