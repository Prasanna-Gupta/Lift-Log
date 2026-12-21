package com.asur.gymapp.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/*
 * Activity icons for band workouts (feed tiles and the cardio detail screen).
 *
 * Kept beside KzIcons.kt rather than inside it, as extensions that read the
 * same way (KzIcons.Filled.Pool). Path data is copied unchanged from
 * androidx.compose.material.icons 1.7.3 (Copyright 2024 The Android Open
 * Source Project, Apache License 2.0). Each icon is built once, on first use.
 */

private val directionsRun: ImageVector by lazy {
    kzIcon("AutoMirrored.Filled.DirectionsRun", autoMirror = true) {
        kzPath {
            moveTo(13.49f, 5.48f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
            reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
            reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
            close()
            moveTo(9.89f, 19.38f)
            lineToRelative(1.0f, -4.4f)
            lineToRelative(2.1f, 2.0f)
            verticalLineToRelative(6.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-7.5f)
            lineToRelative(-2.1f, -2.0f)
            lineToRelative(0.6f, -3.0f)
            curveToRelative(1.3f, 1.5f, 3.3f, 2.5f, 5.5f, 2.5f)
            verticalLineToRelative(-2.0f)
            curveToRelative(-1.9f, 0.0f, -3.5f, -1.0f, -4.3f, -2.4f)
            lineToRelative(-1.0f, -1.6f)
            curveToRelative(-0.4f, -0.6f, -1.0f, -1.0f, -1.7f, -1.0f)
            curveToRelative(-0.3f, 0.0f, -0.5f, 0.1f, -0.8f, 0.1f)
            lineToRelative(-5.2f, 2.2f)
            verticalLineToRelative(4.7f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-3.4f)
            lineToRelative(1.8f, -0.7f)
            lineToRelative(-1.6f, 8.1f)
            lineToRelative(-4.9f, -1.0f)
            lineToRelative(-0.4f, 2.0f)
            lineToRelative(7.0f, 1.4f)
            close()
        }
    }
}

val KzIcons.AutoMirrored.Filled.DirectionsRun: ImageVector get() = directionsRun

private val directionsBike: ImageVector by lazy {
    kzIcon("AutoMirrored.Filled.DirectionsBike", autoMirror = true) {
        kzPath {
            moveTo(15.5f, 5.5f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
            reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
            reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
            close()
            moveTo(5.0f, 12.0f)
            curveToRelative(-2.8f, 0.0f, -5.0f, 2.2f, -5.0f, 5.0f)
            reflectiveCurveToRelative(2.2f, 5.0f, 5.0f, 5.0f)
            reflectiveCurveToRelative(5.0f, -2.2f, 5.0f, -5.0f)
            reflectiveCurveToRelative(-2.2f, -5.0f, -5.0f, -5.0f)
            close()
            moveTo(5.0f, 20.5f)
            curveToRelative(-1.9f, 0.0f, -3.5f, -1.6f, -3.5f, -3.5f)
            reflectiveCurveToRelative(1.6f, -3.5f, 3.5f, -3.5f)
            reflectiveCurveToRelative(3.5f, 1.6f, 3.5f, 3.5f)
            reflectiveCurveToRelative(-1.6f, 3.5f, -3.5f, 3.5f)
            close()
            moveTo(10.8f, 10.5f)
            lineToRelative(2.4f, -2.4f)
            lineToRelative(0.8f, 0.8f)
            curveToRelative(1.3f, 1.3f, 3.0f, 2.1f, 5.1f, 2.1f)
            lineTo(19.1f, 9.0f)
            curveToRelative(-1.5f, 0.0f, -2.7f, -0.6f, -3.6f, -1.5f)
            lineToRelative(-1.9f, -1.9f)
            curveToRelative(-0.5f, -0.4f, -1.0f, -0.6f, -1.6f, -0.6f)
            reflectiveCurveToRelative(-1.1f, 0.2f, -1.4f, 0.6f)
            lineTo(7.8f, 8.4f)
            curveToRelative(-0.4f, 0.4f, -0.6f, 0.9f, -0.6f, 1.4f)
            curveToRelative(0.0f, 0.6f, 0.2f, 1.1f, 0.6f, 1.4f)
            lineTo(11.0f, 14.0f)
            verticalLineToRelative(5.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-6.2f)
            lineToRelative(-2.2f, -2.3f)
            close()
            moveTo(19.0f, 12.0f)
            curveToRelative(-2.8f, 0.0f, -5.0f, 2.2f, -5.0f, 5.0f)
            reflectiveCurveToRelative(2.2f, 5.0f, 5.0f, 5.0f)
            reflectiveCurveToRelative(5.0f, -2.2f, 5.0f, -5.0f)
            reflectiveCurveToRelative(-2.2f, -5.0f, -5.0f, -5.0f)
            close()
            moveTo(19.0f, 20.5f)
            curveToRelative(-1.9f, 0.0f, -3.5f, -1.6f, -3.5f, -3.5f)
            reflectiveCurveToRelative(1.6f, -3.5f, 3.5f, -3.5f)
            reflectiveCurveToRelative(3.5f, 1.6f, 3.5f, 3.5f)
            reflectiveCurveToRelative(-1.6f, 3.5f, -3.5f, 3.5f)
            close()
        }
    }
}

val KzIcons.AutoMirrored.Filled.DirectionsBike: ImageVector get() = directionsBike

private val hiking: ImageVector by lazy {
    kzIcon("Filled.Hiking") {
        kzPath {
            moveTo(13.5f, 5.5f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
            reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
            reflectiveCurveTo(12.4f, 5.5f, 13.5f, 5.5f)
            close()
            moveTo(17.5f, 10.78f)
            curveToRelative(-1.23f, -0.37f, -2.22f, -1.17f, -2.8f, -2.18f)
            lineToRelative(-1.0f, -1.6f)
            curveToRelative(-0.41f, -0.65f, -1.11f, -1.0f, -1.84f, -1.0f)
            curveToRelative(-0.78f, 0.0f, -1.59f, 0.5f, -1.78f, 1.44f)
            reflectiveCurveTo(7.0f, 23.0f, 7.0f, 23.0f)
            horizontalLineToRelative(2.1f)
            lineToRelative(1.8f, -8.0f)
            lineToRelative(2.1f, 2.0f)
            verticalLineToRelative(6.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-7.5f)
            lineToRelative(-2.1f, -2.0f)
            lineToRelative(0.6f, -3.0f)
            curveToRelative(1.0f, 1.15f, 2.41f, 2.01f, 4.0f, 2.34f)
            verticalLineTo(23.0f)
            horizontalLineTo(19.0f)
            verticalLineTo(9.0f)
            horizontalLineToRelative(-1.5f)
            lineTo(17.5f, 10.78f)
            close()
            moveTo(7.43f, 13.13f)
            lineToRelative(-2.12f, -0.41f)
            curveToRelative(-0.54f, -0.11f, -0.9f, -0.63f, -0.79f, -1.17f)
            lineToRelative(0.76f, -3.93f)
            curveToRelative(0.21f, -1.08f, 1.26f, -1.79f, 2.34f, -1.58f)
            lineToRelative(1.16f, 0.23f)
            lineTo(7.43f, 13.13f)
            close()
        }
    }
}

val KzIcons.Filled.Hiking: ImageVector get() = hiking

private val pool: ImageVector by lazy {
    kzIcon("Filled.Pool") {
        kzPath {
            moveTo(22.0f, 21.0f)
            curveToRelative(-1.11f, 0.0f, -1.73f, -0.37f, -2.18f, -0.64f)
            curveToRelative(-0.37f, -0.22f, -0.6f, -0.36f, -1.15f, -0.36f)
            curveToRelative(-0.56f, 0.0f, -0.78f, 0.13f, -1.15f, 0.36f)
            curveToRelative(-0.46f, 0.27f, -1.07f, 0.64f, -2.18f, 0.64f)
            reflectiveCurveToRelative(-1.73f, -0.37f, -2.18f, -0.64f)
            curveToRelative(-0.37f, -0.22f, -0.6f, -0.36f, -1.15f, -0.36f)
            curveToRelative(-0.56f, 0.0f, -0.78f, 0.13f, -1.15f, 0.36f)
            curveToRelative(-0.46f, 0.27f, -1.08f, 0.64f, -2.19f, 0.64f)
            curveToRelative(-1.11f, 0.0f, -1.73f, -0.37f, -2.18f, -0.64f)
            curveToRelative(-0.37f, -0.23f, -0.6f, -0.36f, -1.15f, -0.36f)
            reflectiveCurveToRelative(-0.78f, 0.13f, -1.15f, 0.36f)
            curveToRelative(-0.46f, 0.27f, -1.08f, 0.64f, -2.19f, 0.64f)
            verticalLineToRelative(-2.0f)
            curveToRelative(0.56f, 0.0f, 0.78f, -0.13f, 1.15f, -0.36f)
            curveToRelative(0.46f, -0.27f, 1.08f, -0.64f, 2.19f, -0.64f)
            reflectiveCurveToRelative(1.73f, 0.37f, 2.18f, 0.64f)
            curveToRelative(0.37f, 0.23f, 0.59f, 0.36f, 1.15f, 0.36f)
            curveToRelative(0.56f, 0.0f, 0.78f, -0.13f, 1.15f, -0.36f)
            curveToRelative(0.46f, -0.27f, 1.08f, -0.64f, 2.19f, -0.64f)
            curveToRelative(1.11f, 0.0f, 1.73f, 0.37f, 2.18f, 0.64f)
            curveToRelative(0.37f, 0.22f, 0.6f, 0.36f, 1.15f, 0.36f)
            reflectiveCurveToRelative(0.78f, -0.13f, 1.15f, -0.36f)
            curveToRelative(0.45f, -0.27f, 1.07f, -0.64f, 2.18f, -0.64f)
            reflectiveCurveToRelative(1.73f, 0.37f, 2.18f, 0.64f)
            curveToRelative(0.37f, 0.23f, 0.59f, 0.36f, 1.15f, 0.36f)
            verticalLineToRelative(2.0f)
            close()
            moveTo(22.0f, 16.5f)
            curveToRelative(-1.11f, 0.0f, -1.73f, -0.37f, -2.18f, -0.64f)
            curveToRelative(-0.37f, -0.22f, -0.6f, -0.36f, -1.15f, -0.36f)
            curveToRelative(-0.56f, 0.0f, -0.78f, 0.13f, -1.15f, 0.36f)
            curveToRelative(-0.45f, 0.27f, -1.07f, 0.64f, -2.18f, 0.64f)
            reflectiveCurveToRelative(-1.73f, -0.37f, -2.18f, -0.64f)
            curveToRelative(-0.37f, -0.22f, -0.6f, -0.36f, -1.15f, -0.36f)
            curveToRelative(-0.56f, 0.0f, -0.78f, 0.13f, -1.15f, 0.36f)
            curveToRelative(-0.45f, 0.27f, -1.07f, 0.64f, -2.18f, 0.64f)
            reflectiveCurveToRelative(-1.73f, -0.37f, -2.18f, -0.64f)
            curveToRelative(-0.37f, -0.22f, -0.6f, -0.36f, -1.15f, -0.36f)
            reflectiveCurveToRelative(-0.78f, 0.13f, -1.15f, 0.36f)
            curveToRelative(-0.47f, 0.27f, -1.09f, 0.64f, -2.2f, 0.64f)
            verticalLineToRelative(-2.0f)
            curveToRelative(0.56f, 0.0f, 0.78f, -0.13f, 1.15f, -0.36f)
            curveToRelative(0.45f, -0.27f, 1.07f, -0.64f, 2.18f, -0.64f)
            reflectiveCurveToRelative(1.73f, 0.37f, 2.18f, 0.64f)
            curveToRelative(0.37f, 0.22f, 0.6f, 0.36f, 1.15f, 0.36f)
            curveToRelative(0.56f, 0.0f, 0.78f, -0.13f, 1.15f, -0.36f)
            curveToRelative(0.45f, -0.27f, 1.07f, -0.64f, 2.18f, -0.64f)
            reflectiveCurveToRelative(1.73f, 0.37f, 2.18f, 0.64f)
            curveToRelative(0.37f, 0.22f, 0.6f, 0.36f, 1.15f, 0.36f)
            reflectiveCurveToRelative(0.78f, -0.13f, 1.15f, -0.36f)
            curveToRelative(0.45f, -0.27f, 1.07f, -0.64f, 2.18f, -0.64f)
            reflectiveCurveToRelative(1.73f, 0.37f, 2.18f, 0.64f)
            curveToRelative(0.37f, 0.22f, 0.6f, 0.36f, 1.15f, 0.36f)
            verticalLineToRelative(2.0f)
            close()
            moveTo(8.67f, 12.0f)
            curveToRelative(0.56f, 0.0f, 0.78f, -0.13f, 1.15f, -0.36f)
            curveToRelative(0.46f, -0.27f, 1.08f, -0.64f, 2.19f, -0.64f)
            curveToRelative(1.11f, 0.0f, 1.73f, 0.37f, 2.18f, 0.64f)
            curveToRelative(0.37f, 0.22f, 0.6f, 0.36f, 1.15f, 0.36f)
            reflectiveCurveToRelative(0.78f, -0.13f, 1.15f, -0.36f)
            curveToRelative(0.12f, -0.07f, 0.26f, -0.15f, 0.41f, -0.23f)
            lineTo(10.48f, 5.0f)
            curveTo(8.93f, 3.45f, 7.5f, 2.99f, 5.0f, 3.0f)
            verticalLineToRelative(2.5f)
            curveToRelative(1.82f, -0.01f, 2.89f, 0.39f, 4.0f, 1.5f)
            lineToRelative(1.0f, 1.0f)
            lineToRelative(-3.25f, 3.25f)
            curveToRelative(0.31f, 0.12f, 0.56f, 0.27f, 0.77f, 0.39f)
            curveToRelative(0.37f, 0.23f, 0.59f, 0.36f, 1.15f, 0.36f)
            close()
        }
        kzPath {
            moveTo(16.5f, 5.5f)
            moveToRelative(-2.5f, 0.0f)
            arcToRelative(2.5f, 2.5f, 0.0f, true, true, 5.0f, 0.0f)
            arcToRelative(2.5f, 2.5f, 0.0f, true, true, -5.0f, 0.0f)
        }
    }
}

val KzIcons.Filled.Pool: ImageVector get() = pool

private val rowing: ImageVector by lazy {
    kzIcon("Filled.Rowing") {
        kzPath {
            moveTo(8.5f, 14.5f)
            lineTo(4.0f, 19.0f)
            lineToRelative(1.5f, 1.5f)
            lineTo(9.0f, 17.0f)
            horizontalLineToRelative(2.0f)
            lineTo(8.5f, 14.5f)
            close()
            moveTo(15.0f, 1.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
            reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
            reflectiveCurveTo(16.1f, 1.0f, 15.0f, 1.0f)
            close()
            moveTo(21.0f, 21.01f)
            lineTo(18.0f, 24.0f)
            lineToRelative(-2.99f, -3.01f)
            verticalLineTo(19.5f)
            lineToRelative(-7.1f, -7.09f)
            curveTo(7.6f, 12.46f, 7.3f, 12.48f, 7.0f, 12.48f)
            verticalLineToRelative(-2.16f)
            curveToRelative(1.66f, 0.03f, 3.61f, -0.87f, 4.67f, -2.04f)
            lineToRelative(1.4f, -1.55f)
            curveTo(13.42f, 6.34f, 14.06f, 6.0f, 14.72f, 6.0f)
            horizontalLineToRelative(0.03f)
            curveTo(15.99f, 6.01f, 17.0f, 7.02f, 17.0f, 8.26f)
            verticalLineToRelative(5.75f)
            curveToRelative(0.0f, 0.84f, -0.35f, 1.61f, -0.92f, 2.16f)
            lineToRelative(-3.58f, -3.58f)
            verticalLineToRelative(-2.27f)
            curveToRelative(-0.63f, 0.52f, -1.43f, 1.02f, -2.29f, 1.39f)
            lineTo(16.5f, 18.0f)
            horizontalLineTo(18.0f)
            lineTo(21.0f, 21.01f)
            close()
        }
    }
}

val KzIcons.Filled.Rowing: ImageVector get() = rowing

private val selfImprovement: ImageVector by lazy {
    kzIcon("Filled.SelfImprovement") {
        kzPath {
            moveTo(12.0f, 6.0f)
            moveToRelative(-2.0f, 0.0f)
            arcToRelative(2.0f, 2.0f, 0.0f, true, true, 4.0f, 0.0f)
            arcToRelative(2.0f, 2.0f, 0.0f, true, true, -4.0f, 0.0f)
        }
        kzPath {
            moveTo(21.0f, 16.0f)
            verticalLineToRelative(-2.0f)
            curveToRelative(-2.24f, 0.0f, -4.16f, -0.96f, -5.6f, -2.68f)
            lineToRelative(-1.34f, -1.6f)
            curveTo(13.68f, 9.26f, 13.12f, 9.0f, 12.53f, 9.0f)
            horizontalLineToRelative(-1.05f)
            curveToRelative(-0.59f, 0.0f, -1.15f, 0.26f, -1.53f, 0.72f)
            lineToRelative(-1.34f, 1.6f)
            curveTo(7.16f, 13.04f, 5.24f, 14.0f, 3.0f, 14.0f)
            verticalLineToRelative(2.0f)
            curveToRelative(2.77f, 0.0f, 5.19f, -1.17f, 7.0f, -3.25f)
            verticalLineTo(15.0f)
            lineToRelative(-3.88f, 1.55f)
            curveTo(5.45f, 16.82f, 5.0f, 17.48f, 5.0f, 18.21f)
            curveTo(5.0f, 19.2f, 5.8f, 20.0f, 6.79f, 20.0f)
            horizontalLineTo(9.0f)
            verticalLineToRelative(-0.5f)
            curveToRelative(0.0f, -1.38f, 1.12f, -2.5f, 2.5f, -2.5f)
            horizontalLineToRelative(3.0f)
            curveToRelative(0.28f, 0.0f, 0.5f, 0.22f, 0.5f, 0.5f)
            reflectiveCurveTo(14.78f, 18.0f, 14.5f, 18.0f)
            horizontalLineToRelative(-3.0f)
            curveToRelative(-0.83f, 0.0f, -1.5f, 0.67f, -1.5f, 1.5f)
            verticalLineTo(20.0f)
            horizontalLineToRelative(7.21f)
            curveTo(18.2f, 20.0f, 19.0f, 19.2f, 19.0f, 18.21f)
            curveToRelative(0.0f, -0.73f, -0.45f, -1.39f, -1.12f, -1.66f)
            lineTo(14.0f, 15.0f)
            verticalLineToRelative(-2.25f)
            curveTo(15.81f, 14.83f, 18.23f, 16.0f, 21.0f, 16.0f)
            close()
        }
    }
}

val KzIcons.Filled.SelfImprovement: ImageVector get() = selfImprovement

private inline fun kzIcon(
    name: String,
    autoMirror: Boolean = false,
    block: ImageVector.Builder.() -> ImageVector.Builder,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror,
).block().build()

private inline fun ImageVector.Builder.kzPath(
    fillAlpha: Float = 1f,
    strokeAlpha: Float = 1f,
    pathFillType: PathFillType = PathFillType.NonZero,
    pathBuilder: PathBuilder.() -> Unit,
): ImageVector.Builder = path(
    fill = SolidColor(Color.Black),
    fillAlpha = fillAlpha,
    stroke = null,
    strokeAlpha = strokeAlpha,
    strokeLineWidth = 1f,
    strokeLineCap = StrokeCap.Butt,
    strokeLineJoin = StrokeJoin.Bevel,
    strokeLineMiter = 1f,
    pathFillType = pathFillType,
    pathBuilder = pathBuilder,
)
