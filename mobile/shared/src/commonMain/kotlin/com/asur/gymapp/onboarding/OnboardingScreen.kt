package com.asur.gymapp.onboarding

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.Goal
import com.asur.gymapp.core.ageFromDob
import com.asur.gymapp.core.formatThousands
import com.asur.gymapp.core.logDateForNow
import com.asur.gymapp.core.oneDecimal
import com.asur.gymapp.profile.detail
import com.asur.gymapp.profile.shortName
import com.asur.gymapp.profile.title
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.HeightPicker
import com.asur.gymapp.ui.PrimaryButton
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.Spacing
import com.asur.gymapp.ui.WeightPicker
import com.asur.gymapp.ui.WheelPicker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.datetime.LocalDate
import kotlin.math.roundToInt

private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "66.3" or "70" — no trailing ".0" and never two decimals. */
private fun trimmedKg(kg: Double): String {
    val s = kg.oneDecimal()
    return if (s.endsWith(".0")) s.dropLast(2) else s
}

private fun stepTitle(step: OnboardingStep): String = when (step) {
    OnboardingStep.WEIGHT -> "What do you weigh?"
    OnboardingStep.HEIGHT -> "How tall are you?"
    OnboardingStep.DOB -> "When's your birthday?"
    OnboardingStep.GENDER -> "Which body type should we use?"
    OnboardingStep.ACTIVITY -> "How active are you?"
    OnboardingStep.GOAL -> "What's your goal?"
    OnboardingStep.REVIEW -> "Looks right?"
}

private fun stepSubtitle(step: OnboardingStep): String = when (step) {
    OnboardingStep.WEIGHT -> "We use it to set your calorie and protein targets. You can change it any time."
    OnboardingStep.HEIGHT -> "Height goes into the same calorie formula."
    OnboardingStep.DOB -> "Age changes how many calories you burn at rest."
    OnboardingStep.GENDER -> "Used only for the calorie formula. It's never shown to anyone."
    OnboardingStep.ACTIVITY -> "Count training and your day job together."
    OnboardingStep.GOAL -> "This sets your calorie target. Protein goes up when you cut."
    OnboardingStep.REVIEW -> "Tap any row to change it."
}

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    // An initializer is required in common code; see NotificationsScreen.
    viewModel: OnboardingViewModel = viewModel { OnboardingViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val step = state.step
    val answers = state.answers

    LaunchedEffect(state.completed) {
        if (state.completed) {
            onComplete()
            viewModel.onCompletionHandled()
        }
    }

    Column(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .fillMaxSize()
    ) {
        StepTopBar(step = step, onBack = viewModel::onBack)

        Column(
            modifier = Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xxl)
        ) {
            Spacer(Modifier.height(Spacing.xxl))
            Text(stepTitle(step), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(Spacing.sm))
            Text(stepSubtitle(step), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.xxxl))

            when (step) {
                OnboardingStep.WEIGHT ->
                    WeightPicker(weightKg = answers.weightKg, onWeightKgChange = { kg -> viewModel.update { it.copy(weightKg = kg) } })
                OnboardingStep.HEIGHT ->
                    HeightPicker(heightCm = answers.heightCm, onHeightCmChange = { cm -> viewModel.update { it.copy(heightCm = cm) } })
                OnboardingStep.DOB -> BirthdayStep(answers = answers, yearOptions = viewModel.yearOptions, onChange = viewModel::update)
                OnboardingStep.GENDER -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        Triple("male", "Male", "Uses the male calorie formula"),
                        Triple("female", "Female", "Uses the female calorie formula"),
                        Triple("other", "Other / prefer not to say", "Uses the more conservative formula"),
                    ).forEach { (value, title, subtitle) ->
                        ChoiceCard(
                            title = title,
                            subtitle = subtitle,
                            selected = answers.gender == value,
                            onClick = { viewModel.update { it.copy(gender = value) } },
                            trailing = { RadioDot(selected = answers.gender == value) }
                        )
                    }
                }
                OnboardingStep.ACTIVITY -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ActivityLevel.entries.forEachIndexed { index, level ->
                        ChoiceCard(
                            title = level.title(),
                            subtitle = level.detail(),
                            selected = answers.activityLevel == level,
                            onClick = { viewModel.update { it.copy(activityLevel = level) } },
                            leading = { ActivityBars(level = index, selected = answers.activityLevel == level) }
                        )
                    }
                }
                OnboardingStep.GOAL -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Goal.entries.forEach { g ->
                        ChoiceCard(
                            title = g.shortName(),
                            subtitle = goalDescription(g),
                            selected = answers.goal == g,
                            onClick = { viewModel.update { it.copy(goal = g) } },
                            trailing = { Chip(goalAdjustmentLabel(g)) }
                        )
                    }
                }
                OnboardingStep.REVIEW -> ReviewStep(answers = answers, onEdit = viewModel::goTo)
            }

            state.error?.let {
                Spacer(Modifier.height(Spacing.lg))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(Spacing.xl))
        }

        PrimaryButton(
            text = if (step == OnboardingStep.REVIEW) "Start training" else "Continue",
            onClick = if (step == OnboardingStep.REVIEW) viewModel::onFinish else viewModel::onNext,
            enabled = answers.canLeave(step),
            loading = state.saving,
            modifier = Modifier.padding(start = Spacing.xxl, end = Spacing.xxl, top = Spacing.md, bottom = Spacing.xxl)
        )
    }
}

/** Back arrow (from step 2 on), a segmented progress bar and "3/7". */
@Composable
private fun StepTopBar(step: OnboardingStep, onBack: () -> Unit) {
    val total = OnboardingStep.entries.size
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.xs, end = Spacing.xl, top = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (step.ordinal > 0) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(22.dp))
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            repeat(total) { i ->
                Box(
                    modifier = Modifier.weight(1f).height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (i <= step.ordinal) MaterialTheme.colorScheme.primary else AppColors.Divider)
                )
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        Text("${step.ordinal + 1}/$total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BirthdayStep(
    answers: OnboardingAnswers,
    yearOptions: List<Int>,
    onChange: ((OnboardingAnswers) -> OnboardingAnswers) -> Unit,
) {
    val dayOptions = (1..daysInMonth(answers.dobMonthIndex, answers.dobYear)).toList()
    val today = remember { LocalDate.parse(logDateForNow()) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.Center) {
            // One band behind all three wheels, so the selection reads as one date.
            Box(
                modifier = Modifier.fillMaxWidth().height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.AccentContainer)
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                WheelPicker(
                    items = dayOptions,
                    selectedIndex = (answers.dobDay - 1).coerceIn(0, dayOptions.lastIndex),
                    onSelectedIndexChange = { i -> onChange { it.withDobDay(dayOptions[i]) } },
                    itemLabel = { "$it" },
                    showBand = false,
                    modifier = Modifier.weight(1f)
                )
                WheelPicker(
                    items = months,
                    selectedIndex = answers.dobMonthIndex,
                    onSelectedIndexChange = { i -> onChange { it.withDobMonth(i) } },
                    itemLabel = { it },
                    showBand = false,
                    modifier = Modifier.weight(1f)
                )
                WheelPicker(
                    items = yearOptions,
                    selectedIndex = yearOptions.indexOf(answers.dobYear).coerceAtLeast(0),
                    onSelectedIndexChange = { i -> onChange { it.withDobYear(yearOptions[i]) } },
                    itemLabel = { "$it" },
                    showBand = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(Spacing.xxl))
        Text(
            buildAnnotatedString {
                append("You're ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface)) {
                    append("${ageFromDob(answers.dateOfBirth, today)}")
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(Radius.card)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else AppColors.Divider, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading?.let {
            it()
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        trailing?.let {
            Spacer(Modifier.width(Spacing.md))
            it()
        }
    }
}

@Composable
private fun RadioDot(selected: Boolean) {
    if (selected) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(AppColors.OnAccent))
        }
    } else {
        Box(Modifier.size(22.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape))
    }
}

/** Five little bars, filled up to the level: a quick read of "how much". */
@Composable
private fun ActivityBars(level: Int, selected: Boolean) {
    Row(
        modifier = Modifier.width(28.dp).height(20.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        repeat(5) { k ->
            Box(
                modifier = Modifier.width(4.dp).height((6 + k * 3).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        when {
                            k > level -> MaterialTheme.colorScheme.outline
                            selected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        }
                    )
            )
        }
    }
}

@Composable
private fun Chip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = AppColors.OnAccentContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.chip))
            .background(AppColors.AccentContainer)
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
    )
}

private fun goalDescription(goal: Goal): String = when (goal) {
    Goal.CUT -> "Lose fat while keeping muscle"
    Goal.MAINTAIN -> "Stay where you are, get stronger"
    Goal.BULK -> "Build muscle with a small surplus"
}

/** "−20% kcal", read from the goal itself so it can't drift from the formula. */
private fun goalAdjustmentLabel(goal: Goal): String {
    val pct = (goal.calorieAdjustment * 100).roundToInt()
    return when {
        pct > 0 -> "+$pct% kcal"
        pct < 0 -> "−${-pct}% kcal"
        else -> "±0% kcal"
    }
}

@Composable
private fun ReviewStep(answers: OnboardingAnswers, onEdit: (OnboardingStep) -> Unit) {
    val today = remember { LocalDate.parse(logDateForNow()) }
    val targets = remember(answers) { answers.estimatedTargets(today) }
    val dob = answers.dateOfBirth

    targets?.let { t ->
        val shape = RoundedCornerShape(20.dp)
        Column(
            modifier = Modifier.fillMaxWidth()
                .clip(shape)
                .background(AppColors.AccentContainerDim)
                .border(1.dp, AppColors.AccentContainer, shape)
                .padding(Spacing.lg)
        ) {
            Text("YOUR DAILY TARGET", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.xs))
            Text(
                buildAnnotatedString {
                    append(formatThousands(t.targetCalories.toDouble()))
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = MaterialTheme.typography.bodyMedium.fontSize)) {
                        append(" kcal")
                    }
                },
                style = MaterialTheme.typography.displaySmall
            )
            Text(
                "${t.targetProteinG} g protein · ${t.targetFatG} g fat · ${t.targetFiberG} g fiber",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.OnAccentContainer
            )
        }
        Spacer(Modifier.height(Spacing.md))
    }

    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
    ) {
        val rows = listOf(
            Triple("Weight", "${trimmedKg(answers.weightKg)} kg", OnboardingStep.WEIGHT),
            Triple("Height", "${answers.heightCm.roundToInt()} cm", OnboardingStep.HEIGHT),
            Triple("Birthday", "${dob.day} ${months[dob.month.ordinal]} ${dob.year} · ${ageFromDob(dob, today)}", OnboardingStep.DOB),
            Triple("Body type", answers.gender?.replaceFirstChar { it.uppercase() } ?: "—", OnboardingStep.GENDER),
            Triple("Activity", answers.activityLevel?.title() ?: "—", OnboardingStep.ACTIVITY),
            Triple("Goal", answers.goal?.shortName() ?: "—", OnboardingStep.GOAL),
        )
        rows.forEachIndexed { i, (label, value, target) ->
            if (i > 0) HorizontalDivider(color = AppColors.Divider)
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable { onEdit(target) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(value, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Change $label", tint = AppColors.TextTertiary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
