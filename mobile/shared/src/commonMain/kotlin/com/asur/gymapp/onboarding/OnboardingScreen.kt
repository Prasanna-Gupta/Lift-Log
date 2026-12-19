package com.asur.gymapp.onboarding

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.Goal
import com.asur.gymapp.core.ageFromDob
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.HeightPicker
import com.asur.gymapp.ui.WeightPicker
import com.asur.gymapp.ui.WheelPicker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt

private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun formatTwoDecimal(value: Double): String {
    val scaled = (value * 100).roundToInt()
    val whole = scaled / 100
    val frac = (scaled % 100).let { if (it < 0) -it else it }
    return "$whole.${frac.toString().padStart(2, '0')}"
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

    val stepIndex = step.ordinal
    val progress = (stepIndex + 1).toFloat() / OnboardingStep.entries.size

    Column(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(4.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = AppColors.Divider,
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        Spacer(Modifier.height(28.dp))

        StepHeader(when (step) {
            OnboardingStep.WEIGHT -> "Your weight"
            OnboardingStep.HEIGHT -> "Your height"
            OnboardingStep.DOB -> "Your date of birth"
            OnboardingStep.GENDER -> "Gender"
            OnboardingStep.ACTIVITY -> "Activity level"
            OnboardingStep.GOAL -> "Goal"
            OnboardingStep.REVIEW -> "Review"
        })

        Spacer(Modifier.height(40.dp))

        when (step) {
            OnboardingStep.WEIGHT -> {
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    WeightPicker(weightKg = answers.weightKg, onWeightKgChange = { kg -> viewModel.update { it.copy(weightKg = kg) } })
                }
                PrimaryButton(label = "Next", onClick = viewModel::onNext)
            }
            OnboardingStep.HEIGHT -> {
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    HeightPicker(heightCm = answers.heightCm, onHeightCmChange = { cm -> viewModel.update { it.copy(heightCm = cm) } })
                }
                NavRow(onBack = viewModel::onBack, onNext = viewModel::onNext)
            }
            OnboardingStep.DOB -> {
                val dayOptions = (1..daysInMonth(answers.dobMonthIndex, answers.dobYear)).toList()
                val yearOptions = viewModel.yearOptions
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        WheelPicker(
                            items = dayOptions,
                            selectedIndex = (answers.dobDay - 1).coerceIn(0, dayOptions.lastIndex),
                            onSelectedIndexChange = { i -> viewModel.update { it.withDobDay(dayOptions[i]) } },
                            itemLabel = { "$it" },
                            modifier = Modifier.weight(1f)
                        )
                        WheelPicker(
                            items = months,
                            selectedIndex = answers.dobMonthIndex,
                            onSelectedIndexChange = { i -> viewModel.update { it.withDobMonth(i) } },
                            itemLabel = { it },
                            modifier = Modifier.weight(1f)
                        )
                        WheelPicker(
                            items = yearOptions,
                            selectedIndex = yearOptions.indexOf(answers.dobYear).coerceAtLeast(0),
                            onSelectedIndexChange = { i -> viewModel.update { it.withDobYear(yearOptions[i]) } },
                            itemLabel = { "$it" },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                NavRow(onBack = viewModel::onBack, onNext = viewModel::onNext)
            }
            OnboardingStep.GENDER -> {
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GenderCard("♂", "Male", answers.gender == "male", { viewModel.update { it.copy(gender = "male") } }, Modifier.weight(1f))
                        GenderCard("♀", "Female", answers.gender == "female", { viewModel.update { it.copy(gender = "female") } }, Modifier.weight(1f))
                        GenderCard("⚧", "Other", answers.gender == "other", { viewModel.update { it.copy(gender = "other") } }, Modifier.weight(1f))
                    }
                }
                NavRow(onBack = viewModel::onBack, onNext = viewModel::onNext, nextEnabled = answers.canLeave(step))
            }
            OnboardingStep.ACTIVITY -> {
                Column(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActivityLevel.entries.forEach { level ->
                        SelectableCard(level.label, answers.activityLevel == level, { viewModel.update { it.copy(activityLevel = level) } })
                    }
                }
                NavRow(onBack = viewModel::onBack, onNext = viewModel::onNext, nextEnabled = answers.canLeave(step))
            }
            OnboardingStep.GOAL -> {
                Column(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Goal.entries.forEach { g ->
                        SelectableCard(g.label, answers.goal == g, { viewModel.update { it.copy(goal = g) } })
                    }
                }
                NavRow(onBack = viewModel::onBack, onNext = viewModel::onNext, nextEnabled = answers.canLeave(step))
            }
            OnboardingStep.REVIEW -> {
                val dob = answers.dateOfBirth
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp)
                    ) {
                        ReviewRow("Weight", "${formatTwoDecimal(answers.weightKg)} kg")
                        ReviewRow("Height", "${answers.heightCm.roundToInt()} cm")
                        ReviewRow("Date of birth", "$dob")
                        ReviewRow("Age", "${ageFromDob(dob)}")
                        ReviewRow("Gender", answers.gender?.replaceFirstChar { it.uppercase() } ?: "—")
                        ReviewRow("Activity", answers.activityLevel?.label ?: "—")
                        ReviewRow("Goal", answers.goal?.label ?: "—", showDivider = false)
                    }
                    state.error?.let {
                        Spacer(Modifier.height(16.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row {
                    OutlinedButton(
                        onClick = viewModel::onBack,
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = MaterialTheme.shapes.medium
                    ) { Text("Back") }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = viewModel::onFinish,
                        enabled = !state.saving,
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = MaterialTheme.shapes.medium,
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = AppColors.OnAccent)
                    ) { Text(if (state.saving) "Saving" else "Finish", fontWeight = FontWeight.Medium) }
                }
            }
        }
    }
}

@Composable
private fun StepHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = MaterialTheme.shapes.medium,
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = AppColors.OnAccent)
    ) { Text(label, fontWeight = FontWeight.Medium) }
}

@Composable
private fun NavRow(onBack: () -> Unit, onNext: () -> Unit, nextEnabled: Boolean = true) {
    Row {
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.weight(1f).height(52.dp),
            shape = MaterialTheme.shapes.medium
        ) { Text("Back") }
        Spacer(Modifier.width(12.dp))
        Button(
            onClick = onNext,
            enabled = nextEnabled,
            modifier = Modifier.weight(1f).height(52.dp),
            shape = MaterialTheme.shapes.medium,
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = AppColors.OnAccent)
        ) { Text("Next", fontWeight = FontWeight.Medium) }
    }
}

@Composable
private fun ReviewRow(label: String, value: String, showDivider: Boolean = true) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
    if (showDivider) HorizontalDivider(color = AppColors.Divider)
}

@Composable
private fun GenderCard(symbol: String, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) AppColors.AccentContainer else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(symbol, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SelectableCard(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) AppColors.AccentContainer else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp, horizontal = 16.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal)
    }
}
