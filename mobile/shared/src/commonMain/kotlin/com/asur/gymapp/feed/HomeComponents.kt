package com.asur.gymapp.feed

import com.asur.gymapp.profile.formatThousands
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.asur.gymapp.core.FeedItem
import com.asur.gymapp.core.currentLocalHour
import com.asur.gymapp.core.headerDateLabel
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.KzCard
import com.asur.gymapp.ui.MessageState
import com.asur.gymapp.ui.PrimaryButton
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.Spacing
import com.asur.gymapp.ui.rememberShareText
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

// ---------------------------------------------------------------------------
// Header

/** "Good morning" before noon, "Good afternoon" until 5 PM, then "Good evening". */
fun greetingFor(hour: Int): String = when {
    hour in 4..11 -> "Good morning"
    hour in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
internal fun HomeHeader(firstName: String?, showInvite: Boolean, onInvite: () -> Unit) {
    val dateLabel = remember { headerDateLabel() }
    val greeting = remember(firstName) { greetingFor(currentLocalHour()) + (firstName?.let { ", $it" } ?: "") }

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.xl),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(dateLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.xs))
            Text(greeting, style = MaterialTheme.typography.headlineSmall, maxLines = 2)
        }
        if (showInvite) {
            Spacer(Modifier.width(Spacing.md))
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, AppColors.Divider, CircleShape)
                    .clickable(onClick = onInvite),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Invite to group", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Group pills

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GroupPills(
    groups: List<GroupRow>,
    selectedGroupId: String?,
    onSelect: (String) -> Unit,
    onAddClick: () -> Unit,
    onLongPress: (GroupRow) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        items(groups, key = { it.id }) { group ->
            val selected = group.id == selectedGroupId
            val shape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier.height(36.dp).clip(shape)
                    .background(if (selected) AppColors.Accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
                    .border(1.dp, if (selected) AppColors.Accent.copy(alpha = 0.5f) else AppColors.Divider, shape)
                    .combinedClickable(onClick = { onSelect(group.id) }, onLongClick = { onLongPress(group) })
                    .padding(start = 6.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(24.dp).clip(CircleShape)
                        .background(if (selected) AppColors.Accent else AppColors.Divider),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        group.name.take(1).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) AppColors.OnAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    group.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp)
                )
            }
        }
        item(key = "new-group") {
            Box(
                modifier = Modifier.height(36.dp).clip(RoundedCornerShape(18.dp))
                    .dashedBorder(MaterialTheme.colorScheme.outline, 18.dp)
                    .clickable(onClick = onAddClick)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** A dashed outline, for "add" and placeholder shapes. */
internal fun Modifier.dashedBorder(color: Color, cornerRadius: Dp): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        style = Stroke(
            width = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
        ),
        cornerRadius = CornerRadius(cornerRadius.toPx())
    )
}

// ---------------------------------------------------------------------------
// Today card

@Composable
internal fun TodayCard(groupName: String, members: List<Pair<UserProfileRow, Boolean>>, myUserId: String?) {
    val trained = members.count { it.second }
    KzCard(modifier = Modifier.padding(horizontal = Spacing.screen)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Today in $groupName",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                "$trained of ${members.size} trained",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(14.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(members, key = { it.first.id }) { (user, active) ->
                val isMe = user.id == myUserId
                MemberAvatar(
                    name = if (isMe) "You" else user.name?.split(" ")?.firstOrNull() ?: "?",
                    initial = user.name?.take(1)?.uppercase() ?: "?",
                    avatarUrl = user.avatar_url,
                    active = active
                )
            }
        }
    }
}

@Composable
private fun MemberAvatar(name: String, initial: String, avatarUrl: String?, active: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(52.dp)) {
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            val ring = if (active) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
            else Modifier.dashedBorder(MaterialTheme.colorScheme.outline, 22.dp)
            Box(modifier = Modifier.size(44.dp).then(ring).padding(3.dp)) {
                Avatar(initial = initial, avatarUrl = avatarUrl, size = 38.dp, dimmed = !active)
            }
            if (active) {
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd).size(18.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Check, contentDescription = "Trained today", tint = AppColors.OnAccent, modifier = Modifier.size(11.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            name,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
            color = if (active) MaterialTheme.colorScheme.onSurface else AppColors.TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun Avatar(initial: String, avatarUrl: String?, size: Dp, dimmed: Boolean = false) {
    if (avatarUrl != null) {
        AsyncImage(
            model = avatarUrl,
            contentDescription = null,
            alpha = if (dimmed) 0.55f else 1f,
            modifier = Modifier.size(size).clip(CircleShape).background(AppColors.AccentContainer)
        )
    } else {
        Box(
            modifier = Modifier.size(size).clip(CircleShape).background(AppColors.AccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                initial,
                style = MaterialTheme.typography.titleSmall,
                color = if (dimmed) AppColors.TextTertiary else AppColors.OnAccentContainer
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Feed / Leaderboard switch

@Composable
internal fun HomeTabSwitch(tab: HomeTab, onTabChange: (HomeTab) -> Unit) {
    val outer = RoundedCornerShape(Radius.control)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen)
            .clip(outer)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, outer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(HomeTab.FEED to "Feed", HomeTab.LEADERBOARD to "Leaderboard").forEach { (value, label) ->
            val active = tab == value
            Box(
                modifier = Modifier.weight(1f).height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) AppColors.AccentContainer else Color.Transparent)
                    .clickable { onTabChange(value) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = if (active) MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize)
                    else MaterialTheme.typography.bodyMedium,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Feed

@Composable
internal fun FeedPostCard(
    group: FeedGroup,
    myUserId: String?,
    onOpenWorkout: (String) -> Unit,
    onOpenDiet: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latest = group.entries.first()
    val verb = when (latest.activity_type) {
        "diet" -> "Logged"
        "steps" -> "Moved"
        else -> "Trained"
    }
    val ago = relativeTime(latest.created_at)
    KzCard(modifier = modifier, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(initial = group.userName.take(1).uppercase(), avatarUrl = group.avatarUrl, size = 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (group.userId == myUserId) "You" else group.userName,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (ago == "now") "$verb just now" else if (ago.isEmpty()) verb else "$verb $ago ago",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        group.entries.forEach { item ->
            Spacer(Modifier.height(10.dp))
            FeedEntryTile(item) {
                val refId = item.reference_id ?: return@FeedEntryTile
                when (item.activity_type) {
                    "workout" -> onOpenWorkout(refId)
                    "diet" -> onOpenDiet(refId)
                    // cardio entries have no detail screen yet
                }
            }
        }
    }
}

@Composable
private fun FeedEntryTile(item: FeedItem, onClick: () -> Unit) {
    val tappable = item.activity_type == "workout" || item.activity_type == "diet"
    val (icon, title, meta) = feedEntryText(item)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.control))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(if (tappable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.AccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(Spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(meta, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (tappable) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AppColors.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun feedEntryText(item: FeedItem): Triple<ImageVector, String, String> = when (item.activity_type) {
    "workout" -> Triple(
        Icons.Filled.FitnessCenter,
        item.workout_title ?: "Workout",
        item.workout_exercise_count?.let { if (it == 1) "1 exercise" else "$it exercises" } ?: ""
    )
    "diet" -> Triple(
        Icons.Filled.Restaurant,
        item.meal_label ?: "Meal",
        "${item.diet_calories ?: 0} cal · ${item.diet_protein_g?.toInt() ?: 0} g protein"
    )
    "cardio" -> Triple(
        Icons.Filled.Favorite,
        item.cardio_title ?: item.cardio_activity_type ?: "Cardio",
        buildString {
            item.cardio_duration_minutes?.let { append("${it.toInt()} min") }
            item.cardio_calories?.let {
                if (isNotEmpty()) append(" · ")
                append("$it cal")
            }
        }
    )
    "steps" -> Triple(
        Icons.AutoMirrored.Filled.DirectionsWalk,
        "${formatThousands(item.steps_count ?: 0)} steps",
        item.steps_active_calories?.takeIf { it > 0 }?.let { "$it kcal active" } ?: "Today"
    )
    else -> Triple(Icons.Filled.FitnessCenter, "Logged activity", "")
}

@Composable
internal fun EmptyFeedCard(groupName: String, onLogWorkout: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen)
            .dashedBorder(MaterialTheme.colorScheme.outline, Radius.card)
            .padding(horizontal = Spacing.xl, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(56.dp).clip(CircleShape).background(AppColors.AccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(Spacing.md))
        Text("Nobody's trained today", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Be the first in $groupName. Your workouts and meals show up here for the crew.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Spacing.lg))
        Box(
            modifier = Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(Radius.control))
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onLogWorkout)
                .padding(horizontal = Spacing.xl),
            contentAlignment = Alignment.Center
        ) {
            Text("Log a workout", style = MaterialTheme.typography.labelLarge, color = AppColors.OnAccent)
        }
    }
}

// ---------------------------------------------------------------------------
// Leaderboard

@Composable
internal fun LeaderboardSection(entries: List<LeaderboardEntry>, myUserId: String?) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("This week", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("Resets Monday", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(Spacing.md))

        if (entries.isEmpty()) {
            MessageState(title = "No members yet", icon = Icons.Filled.EmojiEvents)
            return@Column
        }

        val podium = if (entries.size >= 3) entries.take(3) else emptyList()
        val rest = entries.drop(podium.size)
        val best = entries.maxOf { it.workouts_this_week }.coerceAtLeast(1)

        if (podium.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Second, first, third: the winner stands in the middle.
                PodiumSpot(podium[1], place = 2, blockHeight = 84.dp, avatar = 48.dp, isMe = podium[1].user_id == myUserId, modifier = Modifier.weight(1f))
                PodiumSpot(podium[0], place = 1, blockHeight = 112.dp, avatar = 56.dp, isMe = podium[0].user_id == myUserId, modifier = Modifier.weight(1f))
                PodiumSpot(podium[2], place = 3, blockHeight = 64.dp, avatar = 48.dp, isMe = podium[2].user_id == myUserId, modifier = Modifier.weight(1f))
            }
            if (rest.isNotEmpty()) Spacer(Modifier.height(14.dp))
        }

        if (rest.isNotEmpty()) {
            KzCard(contentPadding = 0.dp) {
                rest.forEachIndexed { i, entry ->
                    LeaderboardRow(
                        rank = podium.size + i + 1,
                        entry = entry,
                        best = best,
                        isMe = entry.user_id == myUserId
                    )
                }
            }
        }
    }
}

@Composable
private fun PodiumSpot(entry: LeaderboardEntry, place: Int, blockHeight: Dp, avatar: Dp, isMe: Boolean, modifier: Modifier) {
    val accent = when (place) {
        1 -> MaterialTheme.colorScheme.primary
        2 -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> AppColors.TextTertiary
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(avatar).border(2.dp, accent, CircleShape).padding(3.dp)) {
            Avatar(initial = entry.name.take(1).uppercase(), avatarUrl = entry.avatar_url, size = avatar - 6.dp)
        }
        Spacer(Modifier.height(Spacing.sm))
        Text(
            if (isMe) "You" else entry.name.split(" ").first(),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(Spacing.sm))
        Column(
            modifier = Modifier.fillMaxWidth().height(blockHeight)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    1.dp, AppColors.Divider,
                    RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("$place", style = MaterialTheme.typography.headlineSmall, color = accent)
            Text(workoutsLabel(entry.workouts_this_week), style = MaterialTheme.typography.bodySmall.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize))
        }
    }
}

@Composable
private fun LeaderboardRow(rank: Int, entry: LeaderboardEntry, best: Long, isMe: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(if (isMe) AppColors.Accent.copy(alpha = 0.10f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "$rank",
            style = MaterialTheme.typography.titleSmall,
            color = AppColors.TextTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(20.dp)
        )
        Spacer(Modifier.width(Spacing.md))
        Avatar(initial = entry.name.take(1).uppercase(), avatarUrl = entry.avatar_url, size = 36.dp)
        Spacer(Modifier.width(Spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isMe) "You" else entry.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(Spacing.sm))
                Text(workoutsLabel(entry.workouts_this_week), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(6.dp))
            // Bars scale against this week's leader; there is no weekly goal yet.
            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(AppColors.Divider)) {
                Box(
                    modifier = Modifier.fillMaxWidth(entry.workouts_this_week.toFloat() / best)
                        .height(6.dp).clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

private fun workoutsLabel(n: Long) = if (n == 1L) "1 workout" else "$n workouts"

// ---------------------------------------------------------------------------
// Invite sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InviteSheet(group: GroupRow, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val share = rememberShareText()
    var copied by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier.padding(top = 10.dp).width(36.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outline)
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen).padding(top = Spacing.md, bottom = Spacing.xxxl)) {
            Text("Invite to ${group.name}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(Spacing.xs))
            Text("Anyone with this code can join the group.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.lg))
            InviteCodeBoxes(group.invite_code)
            Spacer(Modifier.height(Spacing.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val outline = RoundedCornerShape(Radius.control)
                Row(
                    modifier = Modifier.weight(1f).height(52.dp).clip(outline)
                        .border(1.dp, MaterialTheme.colorScheme.outline, outline)
                        .clickable {
                            clipboard.setText(AnnotatedString(group.invite_code))
                            copied = true
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Text(if (copied) "Copied" else "Copy code", style = MaterialTheme.typography.labelLarge)
                }
                Box(modifier = Modifier.weight(1f)) {
                    PrimaryButton(
                        text = "Share invite",
                        onClick = { share("Join my group \"${group.name}\" on KineZen with code ${group.invite_code}") }
                    )
                }
            }
        }
    }
}

/** Shows a 6-character code as one box per character. Also used by the "Group created" step. */
@Composable
internal fun InviteCodeBoxes(code: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        code.forEach { ch ->
            Box(
                modifier = Modifier.weight(1f).height(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, AppColors.Divider, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(ch.toString(), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

// ---------------------------------------------------------------------------

@OptIn(ExperimentalTime::class)
internal fun relativeTime(isoTimestamp: String): String {
    return try {
        val then = Instant.parse(isoTimestamp)
        val now = Clock.System.now()
        val diffSeconds = (now - then).inWholeSeconds.coerceAtLeast(0)
        when {
            diffSeconds < 60 -> "now"
            diffSeconds < 3600 -> "${diffSeconds / 60}m"
            diffSeconds < 86400 -> "${diffSeconds / 3600}h"
            else -> "${diffSeconds / 86400}d"
        }
    } catch (e: Exception) {
        ""
    }
}
