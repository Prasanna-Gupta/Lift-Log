package com.asur.gymapp.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import org.jetbrains.compose.resources.painterResource
import liftlog.shared.generated.resources.Res
import liftlog.shared.generated.resources.abdominals
import liftlog.shared.generated.resources.abductors
import liftlog.shared.generated.resources.adductors
import liftlog.shared.generated.resources.biceps
import liftlog.shared.generated.resources.calves
import liftlog.shared.generated.resources.chest
import liftlog.shared.generated.resources.forearms
import liftlog.shared.generated.resources.glutes
import liftlog.shared.generated.resources.hamstrings
import liftlog.shared.generated.resources.lats
import liftlog.shared.generated.resources.lower_back
import liftlog.shared.generated.resources.middle_back
import liftlog.shared.generated.resources.neck
import liftlog.shared.generated.resources.quadriceps
import liftlog.shared.generated.resources.shoulders
import liftlog.shared.generated.resources.traps
import liftlog.shared.generated.resources.triceps
import liftlog.shared.generated.resources.default_body
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private fun drawableFor(muscleGroup: String?): DrawableResource = when (muscleGroup?.lowercase()?.trim()) {
    "abdominals" -> Res.drawable.abdominals
    "abductors" -> Res.drawable.abductors
    "adductors" -> Res.drawable.adductors
    "biceps" -> Res.drawable.biceps
    "calves" -> Res.drawable.calves
    "chest" -> Res.drawable.chest
    "forearms" -> Res.drawable.forearms
    "glutes" -> Res.drawable.glutes
    "hamstrings" -> Res.drawable.hamstrings
    "lats" -> Res.drawable.lats
    "lower back" -> Res.drawable.lower_back
    "middle back" -> Res.drawable.middle_back
    "neck" -> Res.drawable.neck
    "quadriceps" -> Res.drawable.quadriceps
    "shoulders" -> Res.drawable.shoulders
    "traps" -> Res.drawable.traps
    "triceps" -> Res.drawable.triceps
    else -> Res.drawable.default_body
}

/**
 * Segmented body (upper body or legs) with the exercise's primary muscle group
 * in Iris. Colours are baked into each drawable, so there is no runtime tinting.
 */
@Composable
fun MuscleGroupIcon(muscleGroup: String?, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(drawableFor(muscleGroup)),
        contentDescription = muscleGroup,
        modifier = modifier
    )
}

private val allMuscleDrawables: List<DrawableResource> = listOf(
    Res.drawable.abdominals, Res.drawable.abductors, Res.drawable.adductors, Res.drawable.biceps,
    Res.drawable.calves, Res.drawable.chest, Res.drawable.forearms, Res.drawable.glutes,
    Res.drawable.hamstrings, Res.drawable.lats, Res.drawable.lower_back, Res.drawable.middle_back,
    Res.drawable.neck, Res.drawable.quadriceps, Res.drawable.shoulders, Res.drawable.traps,
    Res.drawable.triceps, Res.drawable.default_body,
)

/**
 * One shared painter per muscle drawing, for long lists. Each MuscleGroupIcon
 * makes its own painter, so scrolling 800+ exercises loaded and drew a
 * many-path vector for every row that came on screen. A shared painter is
 * loaded once and keeps its drawn bitmap between rows of the same size.
 */
@Composable
fun rememberMuscleIconPainters(): (String?) -> Painter {
    val painters = allMuscleDrawables.associateWith { painterResource(it) }
    return remember(painters) { { group -> painters.getValue(drawableFor(group)) } }
}
