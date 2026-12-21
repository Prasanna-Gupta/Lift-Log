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
 * The app's own copy of the Material icons it uses.
 *
 * The material-icons-extended library is frozen at 1.7.3 and Compose Multiplatform marks
 * `compose.materialIconsExtended` as deprecated, so the shapes the app needs live here instead.
 * Path data is copied unchanged from androidx.compose.material.icons 1.7.3
 * (Copyright 2024 The Android Open Source Project, Apache License 2.0).
 *
 * Usage mirrors the old API: KzIcons.Filled.Add becomes KzIcons.Filled.Add.
 * Each icon is built once, on first use.
 */
object KzIcons {

    object Filled {
        val Add: ImageVector by lazy {
            kzIcon("Filled.Add") {
                kzPath {
                    moveTo(19.0f, 13.0f)
                    horizontalLineToRelative(-6.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-6.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(2.0f)
                    close()
                }
            }
        }

        val Bolt: ImageVector by lazy {
            kzIcon("Filled.Bolt") {
                kzPath {
                    moveTo(11.0f, 21.0f)
                    horizontalLineToRelative(-1.0f)
                    lineToRelative(1.0f, -7.0f)
                    horizontalLineTo(7.5f)
                    curveToRelative(-0.58f, 0.0f, -0.57f, -0.32f, -0.38f, -0.66f)
                    curveToRelative(0.19f, -0.34f, 0.05f, -0.08f, 0.07f, -0.12f)
                    curveTo(8.48f, 10.94f, 10.42f, 7.54f, 13.0f, 3.0f)
                    horizontalLineToRelative(1.0f)
                    lineToRelative(-1.0f, 7.0f)
                    horizontalLineToRelative(3.5f)
                    curveToRelative(0.49f, 0.0f, 0.56f, 0.33f, 0.47f, 0.51f)
                    lineToRelative(-0.07f, 0.15f)
                    curveTo(12.96f, 17.55f, 11.0f, 21.0f, 11.0f, 21.0f)
                    close()
                }
            }
        }

        val Check: ImageVector by lazy {
            kzIcon("Filled.Check") {
                kzPath {
                    moveTo(9.0f, 16.17f)
                    lineTo(4.83f, 12.0f)
                    lineToRelative(-1.42f, 1.41f)
                    lineTo(9.0f, 19.0f)
                    lineTo(21.0f, 7.0f)
                    lineToRelative(-1.41f, -1.41f)
                    close()
                }
            }
        }

        val Close: ImageVector by lazy {
            kzIcon("Filled.Close") {
                kzPath {
                    moveTo(19.0f, 6.41f)
                    lineTo(17.59f, 5.0f)
                    lineTo(12.0f, 10.59f)
                    lineTo(6.41f, 5.0f)
                    lineTo(5.0f, 6.41f)
                    lineTo(10.59f, 12.0f)
                    lineTo(5.0f, 17.59f)
                    lineTo(6.41f, 19.0f)
                    lineTo(12.0f, 13.41f)
                    lineTo(17.59f, 19.0f)
                    lineTo(19.0f, 17.59f)
                    lineTo(13.41f, 12.0f)
                    close()
                }
            }
        }

        val CloudOff: ImageVector by lazy {
            kzIcon("Filled.CloudOff") {
                kzPath {
                    moveTo(19.35f, 10.04f)
                    curveTo(18.67f, 6.59f, 15.64f, 4.0f, 12.0f, 4.0f)
                    curveToRelative(-1.48f, 0.0f, -2.85f, 0.43f, -4.01f, 1.17f)
                    lineToRelative(1.46f, 1.46f)
                    curveTo(10.21f, 6.23f, 11.08f, 6.0f, 12.0f, 6.0f)
                    curveToRelative(3.04f, 0.0f, 5.5f, 2.46f, 5.5f, 5.5f)
                    verticalLineToRelative(0.5f)
                    horizontalLineTo(19.0f)
                    curveToRelative(1.66f, 0.0f, 3.0f, 1.34f, 3.0f, 3.0f)
                    curveToRelative(0.0f, 1.13f, -0.64f, 2.11f, -1.56f, 2.62f)
                    lineToRelative(1.45f, 1.45f)
                    curveTo(23.16f, 18.16f, 24.0f, 16.68f, 24.0f, 15.0f)
                    curveToRelative(0.0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f)
                    close()
                    moveTo(3.0f, 5.27f)
                    lineToRelative(2.75f, 2.74f)
                    curveTo(2.56f, 8.15f, 0.0f, 10.77f, 0.0f, 14.0f)
                    curveToRelative(0.0f, 3.31f, 2.69f, 6.0f, 6.0f, 6.0f)
                    horizontalLineToRelative(11.73f)
                    lineToRelative(2.0f, 2.0f)
                    lineTo(21.0f, 20.73f)
                    lineTo(4.27f, 4.0f)
                    lineTo(3.0f, 5.27f)
                    close()
                    moveTo(7.73f, 10.0f)
                    lineToRelative(8.0f, 8.0f)
                    horizontalLineTo(6.0f)
                    curveToRelative(-2.21f, 0.0f, -4.0f, -1.79f, -4.0f, -4.0f)
                    reflectiveCurveToRelative(1.79f, -4.0f, 4.0f, -4.0f)
                    horizontalLineToRelative(1.73f)
                    close()
                }
            }
        }

        val ContentCopy: ImageVector by lazy {
            kzIcon("Filled.ContentCopy") {
                kzPath {
                    moveTo(16.0f, 1.0f)
                    lineTo(4.0f, 1.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(4.0f, 3.0f)
                    horizontalLineToRelative(12.0f)
                    lineTo(16.0f, 1.0f)
                    close()
                    moveTo(19.0f, 5.0f)
                    lineTo(8.0f, 5.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(11.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(21.0f, 7.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(19.0f, 21.0f)
                    lineTo(8.0f, 21.0f)
                    lineTo(8.0f, 7.0f)
                    horizontalLineToRelative(11.0f)
                    verticalLineToRelative(14.0f)
                    close()
                }
            }
        }

        val Delete: ImageVector by lazy {
            kzIcon("Filled.Delete") {
                kzPath {
                    moveTo(6.0f, 19.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(7.0f)
                    horizontalLineTo(6.0f)
                    verticalLineToRelative(12.0f)
                    close()
                    moveTo(19.0f, 4.0f)
                    horizontalLineToRelative(-3.5f)
                    lineToRelative(-1.0f, -1.0f)
                    horizontalLineToRelative(-5.0f)
                    lineToRelative(-1.0f, 1.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(4.0f)
                    close()
                }
            }
        }

        val Edit: ImageVector by lazy {
            kzIcon("Filled.Edit") {
                kzPath {
                    moveTo(3.0f, 17.25f)
                    verticalLineTo(21.0f)
                    horizontalLineToRelative(3.75f)
                    lineTo(17.81f, 9.94f)
                    lineToRelative(-3.75f, -3.75f)
                    lineTo(3.0f, 17.25f)
                    close()
                    moveTo(20.71f, 7.04f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(-2.34f, -2.34f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-1.83f, 1.83f)
                    lineToRelative(3.75f, 3.75f)
                    lineToRelative(1.83f, -1.83f)
                    close()
                }
            }
        }

        val EmojiEvents: ImageVector by lazy {
            kzIcon("Filled.EmojiEvents") {
                kzPath {
                    moveTo(19.0f, 5.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(3.0f)
                    horizontalLineTo(7.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(5.0f)
                    curveTo(3.9f, 5.0f, 3.0f, 5.9f, 3.0f, 7.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 2.55f, 1.92f, 4.63f, 4.39f, 4.94f)
                    curveToRelative(0.63f, 1.5f, 1.98f, 2.63f, 3.61f, 2.96f)
                    verticalLineTo(19.0f)
                    horizontalLineTo(7.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(10.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(-3.1f)
                    curveToRelative(1.63f, -0.33f, 2.98f, -1.46f, 3.61f, -2.96f)
                    curveTo(19.08f, 12.63f, 21.0f, 10.55f, 21.0f, 8.0f)
                    verticalLineTo(7.0f)
                    curveTo(21.0f, 5.9f, 20.1f, 5.0f, 19.0f, 5.0f)
                    close()
                    moveTo(5.0f, 8.0f)
                    verticalLineTo(7.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(3.82f)
                    curveTo(5.84f, 10.4f, 5.0f, 9.3f, 5.0f, 8.0f)
                    close()
                    moveTo(19.0f, 8.0f)
                    curveToRelative(0.0f, 1.3f, -0.84f, 2.4f, -2.0f, 2.82f)
                    verticalLineTo(7.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(8.0f)
                    close()
                }
            }
        }

        val Favorite: ImageVector by lazy {
            kzIcon("Filled.Favorite") {
                kzPath {
                    moveTo(12.0f, 21.35f)
                    lineToRelative(-1.45f, -1.32f)
                    curveTo(5.4f, 15.36f, 2.0f, 12.28f, 2.0f, 8.5f)
                    curveTo(2.0f, 5.42f, 4.42f, 3.0f, 7.5f, 3.0f)
                    curveToRelative(1.74f, 0.0f, 3.41f, 0.81f, 4.5f, 2.09f)
                    curveTo(13.09f, 3.81f, 14.76f, 3.0f, 16.5f, 3.0f)
                    curveTo(19.58f, 3.0f, 22.0f, 5.42f, 22.0f, 8.5f)
                    curveToRelative(0.0f, 3.78f, -3.4f, 6.86f, -8.55f, 11.54f)
                    lineTo(12.0f, 21.35f)
                    close()
                }
            }
        }

        val FavoriteBorder: ImageVector by lazy {
            kzIcon("Filled.FavoriteBorder") {
                kzPath {
                    moveTo(16.5f, 3.0f)
                    curveToRelative(-1.74f, 0.0f, -3.41f, 0.81f, -4.5f, 2.09f)
                    curveTo(10.91f, 3.81f, 9.24f, 3.0f, 7.5f, 3.0f)
                    curveTo(4.42f, 3.0f, 2.0f, 5.42f, 2.0f, 8.5f)
                    curveToRelative(0.0f, 3.78f, 3.4f, 6.86f, 8.55f, 11.54f)
                    lineTo(12.0f, 21.35f)
                    lineToRelative(1.45f, -1.32f)
                    curveTo(18.6f, 15.36f, 22.0f, 12.28f, 22.0f, 8.5f)
                    curveTo(22.0f, 5.42f, 19.58f, 3.0f, 16.5f, 3.0f)
                    close()
                    moveTo(12.1f, 18.55f)
                    lineToRelative(-0.1f, 0.1f)
                    lineToRelative(-0.1f, -0.1f)
                    curveTo(7.14f, 14.24f, 4.0f, 11.39f, 4.0f, 8.5f)
                    curveTo(4.0f, 6.5f, 5.5f, 5.0f, 7.5f, 5.0f)
                    curveToRelative(1.54f, 0.0f, 3.04f, 0.99f, 3.57f, 2.36f)
                    horizontalLineToRelative(1.87f)
                    curveTo(13.46f, 5.99f, 14.96f, 5.0f, 16.5f, 5.0f)
                    curveToRelative(2.0f, 0.0f, 3.5f, 1.5f, 3.5f, 3.5f)
                    curveToRelative(0.0f, 2.89f, -3.14f, 5.74f, -7.9f, 10.05f)
                    close()
                }
            }
        }

        val FitnessCenter: ImageVector by lazy {
            kzIcon("Filled.FitnessCenter") {
                kzPath {
                    moveTo(20.57f, 14.86f)
                    lineTo(22.0f, 13.43f)
                    lineTo(20.57f, 12.0f)
                    lineTo(17.0f, 15.57f)
                    lineTo(8.43f, 7.0f)
                    lineTo(12.0f, 3.43f)
                    lineTo(10.57f, 2.0f)
                    lineTo(9.14f, 3.43f)
                    lineTo(7.71f, 2.0f)
                    lineTo(5.57f, 4.14f)
                    lineTo(4.14f, 2.71f)
                    lineTo(2.71f, 4.14f)
                    lineToRelative(1.43f, 1.43f)
                    lineTo(2.0f, 7.71f)
                    lineToRelative(1.43f, 1.43f)
                    lineTo(2.0f, 10.57f)
                    lineTo(3.43f, 12.0f)
                    lineTo(7.0f, 8.43f)
                    lineTo(15.57f, 17.0f)
                    lineTo(12.0f, 20.57f)
                    lineTo(13.43f, 22.0f)
                    lineToRelative(1.43f, -1.43f)
                    lineTo(16.29f, 22.0f)
                    lineToRelative(2.14f, -2.14f)
                    lineToRelative(1.43f, 1.43f)
                    lineToRelative(1.43f, -1.43f)
                    lineToRelative(-1.43f, -1.43f)
                    lineTo(22.0f, 16.29f)
                    close()
                }
            }
        }

        val Groups: ImageVector by lazy {
            kzIcon("Filled.Groups") {
                kzPath {
                    moveTo(12.0f, 12.75f)
                    curveToRelative(1.63f, 0.0f, 3.07f, 0.39f, 4.24f, 0.9f)
                    curveToRelative(1.08f, 0.48f, 1.76f, 1.56f, 1.76f, 2.73f)
                    lineTo(18.0f, 18.0f)
                    horizontalLineTo(6.0f)
                    lineToRelative(0.0f, -1.61f)
                    curveToRelative(0.0f, -1.18f, 0.68f, -2.26f, 1.76f, -2.73f)
                    curveTo(8.93f, 13.14f, 10.37f, 12.75f, 12.0f, 12.75f)
                    close()
                    moveTo(4.0f, 13.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    curveTo(2.0f, 12.1f, 2.9f, 13.0f, 4.0f, 13.0f)
                    close()
                    moveTo(5.13f, 14.1f)
                    curveTo(4.76f, 14.04f, 4.39f, 14.0f, 4.0f, 14.0f)
                    curveToRelative(-0.99f, 0.0f, -1.93f, 0.21f, -2.78f, 0.58f)
                    curveTo(0.48f, 14.9f, 0.0f, 15.62f, 0.0f, 16.43f)
                    verticalLineTo(18.0f)
                    lineToRelative(4.5f, 0.0f)
                    verticalLineToRelative(-1.61f)
                    curveTo(4.5f, 15.56f, 4.73f, 14.78f, 5.13f, 14.1f)
                    close()
                    moveTo(20.0f, 13.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    curveTo(18.0f, 12.1f, 18.9f, 13.0f, 20.0f, 13.0f)
                    close()
                    moveTo(24.0f, 16.43f)
                    curveToRelative(0.0f, -0.81f, -0.48f, -1.53f, -1.22f, -1.85f)
                    curveTo(21.93f, 14.21f, 20.99f, 14.0f, 20.0f, 14.0f)
                    curveToRelative(-0.39f, 0.0f, -0.76f, 0.04f, -1.13f, 0.1f)
                    curveToRelative(0.4f, 0.68f, 0.63f, 1.46f, 0.63f, 2.29f)
                    verticalLineTo(18.0f)
                    lineToRelative(4.5f, 0.0f)
                    verticalLineTo(16.43f)
                    close()
                    moveTo(12.0f, 6.0f)
                    curveToRelative(1.66f, 0.0f, 3.0f, 1.34f, 3.0f, 3.0f)
                    curveToRelative(0.0f, 1.66f, -1.34f, 3.0f, -3.0f, 3.0f)
                    reflectiveCurveToRelative(-3.0f, -1.34f, -3.0f, -3.0f)
                    curveTo(9.0f, 7.34f, 10.34f, 6.0f, 12.0f, 6.0f)
                    close()
                }
            }
        }

        val Home: ImageVector by lazy {
            kzIcon("Filled.Home") {
                kzPath {
                    moveTo(10.0f, 20.0f)
                    verticalLineToRelative(-6.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineToRelative(-8.0f)
                    horizontalLineToRelative(3.0f)
                    lineTo(12.0f, 3.0f)
                    lineTo(2.0f, 12.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(8.0f)
                    close()
                }
            }
        }

        val KeyboardArrowDown: ImageVector by lazy {
            kzIcon("Filled.KeyboardArrowDown") {
                kzPath {
                    moveTo(7.41f, 8.59f)
                    lineTo(12.0f, 13.17f)
                    lineToRelative(4.59f, -4.58f)
                    lineTo(18.0f, 10.0f)
                    lineToRelative(-6.0f, 6.0f)
                    lineToRelative(-6.0f, -6.0f)
                    lineToRelative(1.41f, -1.41f)
                    close()
                }
            }
        }

        val LocalFireDepartment: ImageVector by lazy {
            kzIcon("Filled.LocalFireDepartment") {
                kzPath {
                    moveTo(12.0f, 12.9f)
                    lineToRelative(-2.13f, 2.09f)
                    curveTo(9.31f, 15.55f, 9.0f, 16.28f, 9.0f, 17.06f)
                    curveTo(9.0f, 18.68f, 10.35f, 20.0f, 12.0f, 20.0f)
                    reflectiveCurveToRelative(3.0f, -1.32f, 3.0f, -2.94f)
                    curveToRelative(0.0f, -0.78f, -0.31f, -1.52f, -0.87f, -2.07f)
                    lineTo(12.0f, 12.9f)
                    close()
                }
                kzPath {
                    moveTo(16.0f, 6.0f)
                    lineToRelative(-0.44f, 0.55f)
                    curveTo(14.38f, 8.02f, 12.0f, 7.19f, 12.0f, 5.3f)
                    verticalLineTo(2.0f)
                    curveToRelative(0.0f, 0.0f, -8.0f, 4.0f, -8.0f, 11.0f)
                    curveToRelative(0.0f, 2.92f, 1.56f, 5.47f, 3.89f, 6.86f)
                    curveTo(7.33f, 19.07f, 7.0f, 18.1f, 7.0f, 17.06f)
                    curveToRelative(0.0f, -1.32f, 0.52f, -2.56f, 1.47f, -3.5f)
                    lineTo(12.0f, 10.1f)
                    lineToRelative(3.53f, 3.47f)
                    curveToRelative(0.95f, 0.93f, 1.47f, 2.17f, 1.47f, 3.5f)
                    curveToRelative(0.0f, 1.02f, -0.31f, 1.96f, -0.85f, 2.75f)
                    curveToRelative(1.89f, -1.15f, 3.29f, -3.06f, 3.71f, -5.3f)
                    curveTo(20.52f, 10.97f, 18.79f, 7.62f, 16.0f, 6.0f)
                    close()
                }
            }
        }

        val Lock: ImageVector by lazy {
            kzIcon("Filled.Lock") {
                kzPath {
                    moveTo(18.0f, 8.0f)
                    horizontalLineToRelative(-1.0f)
                    lineTo(17.0f, 6.0f)
                    curveToRelative(0.0f, -2.76f, -2.24f, -5.0f, -5.0f, -5.0f)
                    reflectiveCurveTo(7.0f, 3.24f, 7.0f, 6.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(6.0f, 8.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(10.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(12.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(20.0f, 10.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(12.0f, 17.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(0.9f, -2.0f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(2.0f, 0.9f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(-0.9f, 2.0f, -2.0f, 2.0f)
                    close()
                    moveTo(15.1f, 8.0f)
                    lineTo(8.9f, 8.0f)
                    lineTo(8.9f, 6.0f)
                    curveToRelative(0.0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
                    curveToRelative(1.71f, 0.0f, 3.1f, 1.39f, 3.1f, 3.1f)
                    verticalLineToRelative(2.0f)
                    close()
                }
            }
        }

        val MoreHoriz: ImageVector by lazy {
            kzIcon("Filled.MoreHoriz") {
                kzPath {
                    moveTo(6.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(18.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(12.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                }
            }
        }

        val Notifications: ImageVector by lazy {
            kzIcon("Filled.Notifications") {
                kzPath {
                    moveTo(12.0f, 22.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(18.0f, 16.0f)
                    verticalLineToRelative(-5.0f)
                    curveToRelative(0.0f, -3.07f, -1.64f, -5.64f, -4.5f, -6.32f)
                    lineTo(13.5f, 4.0f)
                    curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
                    reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
                    verticalLineToRelative(0.68f)
                    curveTo(7.63f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
                    verticalLineToRelative(5.0f)
                    lineToRelative(-2.0f, 2.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineToRelative(-1.0f)
                    lineToRelative(-2.0f, -2.0f)
                    close()
                }
            }
        }

        val Person: ImageVector by lazy {
            kzIcon("Filled.Person") {
                kzPath {
                    moveTo(12.0f, 12.0f)
                    curveToRelative(2.21f, 0.0f, 4.0f, -1.79f, 4.0f, -4.0f)
                    reflectiveCurveToRelative(-1.79f, -4.0f, -4.0f, -4.0f)
                    reflectiveCurveToRelative(-4.0f, 1.79f, -4.0f, 4.0f)
                    reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
                    close()
                    moveTo(12.0f, 14.0f)
                    curveToRelative(-2.67f, 0.0f, -8.0f, 1.34f, -8.0f, 4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineToRelative(-2.0f)
                    curveToRelative(0.0f, -2.66f, -5.33f, -4.0f, -8.0f, -4.0f)
                    close()
                }
            }
        }

        val PersonAdd: ImageVector by lazy {
            kzIcon("Filled.PersonAdd") {
                kzPath {
                    moveTo(15.0f, 12.0f)
                    curveToRelative(2.21f, 0.0f, 4.0f, -1.79f, 4.0f, -4.0f)
                    reflectiveCurveToRelative(-1.79f, -4.0f, -4.0f, -4.0f)
                    reflectiveCurveToRelative(-4.0f, 1.79f, -4.0f, 4.0f)
                    reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
                    close()
                    moveTo(6.0f, 10.0f)
                    lineTo(6.0f, 7.0f)
                    lineTo(4.0f, 7.0f)
                    verticalLineToRelative(3.0f)
                    lineTo(1.0f, 10.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(6.0f, 10.0f)
                    close()
                    moveTo(15.0f, 14.0f)
                    curveToRelative(-2.67f, 0.0f, -8.0f, 1.34f, -8.0f, 4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineToRelative(-2.0f)
                    curveToRelative(0.0f, -2.66f, -5.33f, -4.0f, -8.0f, -4.0f)
                    close()
                }
            }
        }

        val PhotoCamera: ImageVector by lazy {
            kzIcon("Filled.PhotoCamera") {
                kzPath {
                    moveTo(12.0f, 12.0f)
                    moveToRelative(-3.2f, 0.0f)
                    arcToRelative(3.2f, 3.2f, 0.0f, true, true, 6.4f, 0.0f)
                    arcToRelative(3.2f, 3.2f, 0.0f, true, true, -6.4f, 0.0f)
                }
                kzPath {
                    moveTo(9.0f, 2.0f)
                    lineTo(7.17f, 4.0f)
                    lineTo(4.0f, 4.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(22.0f, 6.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineToRelative(-3.17f)
                    lineTo(15.0f, 2.0f)
                    lineTo(9.0f, 2.0f)
                    close()
                    moveTo(12.0f, 17.0f)
                    curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
                    reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
                    reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
                    reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
                    close()
                }
            }
        }

        val Remove: ImageVector by lazy {
            kzIcon("Filled.Remove") {
                kzPath {
                    moveTo(19.0f, 13.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(2.0f)
                    close()
                }
            }
        }

        val Restaurant: ImageVector by lazy {
            kzIcon("Filled.Restaurant") {
                kzPath {
                    moveTo(11.0f, 9.0f)
                    lineTo(9.0f, 9.0f)
                    lineTo(9.0f, 2.0f)
                    lineTo(7.0f, 2.0f)
                    verticalLineToRelative(7.0f)
                    lineTo(5.0f, 9.0f)
                    lineTo(5.0f, 2.0f)
                    lineTo(3.0f, 2.0f)
                    verticalLineToRelative(7.0f)
                    curveToRelative(0.0f, 2.12f, 1.66f, 3.84f, 3.75f, 3.97f)
                    lineTo(6.75f, 22.0f)
                    horizontalLineToRelative(2.5f)
                    verticalLineToRelative(-9.03f)
                    curveTo(11.34f, 12.84f, 13.0f, 11.12f, 13.0f, 9.0f)
                    lineTo(13.0f, 2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(7.0f)
                    close()
                    moveTo(16.0f, 6.0f)
                    verticalLineToRelative(8.0f)
                    horizontalLineToRelative(2.5f)
                    verticalLineToRelative(8.0f)
                    lineTo(21.0f, 22.0f)
                    lineTo(21.0f, 2.0f)
                    curveToRelative(-2.76f, 0.0f, -5.0f, 2.24f, -5.0f, 4.0f)
                    close()
                }
            }
        }

        val Search: ImageVector by lazy {
            kzIcon("Filled.Search") {
                kzPath {
                    moveTo(15.5f, 14.0f)
                    horizontalLineToRelative(-0.79f)
                    lineToRelative(-0.28f, -0.27f)
                    curveTo(15.41f, 12.59f, 16.0f, 11.11f, 16.0f, 9.5f)
                    curveTo(16.0f, 5.91f, 13.09f, 3.0f, 9.5f, 3.0f)
                    reflectiveCurveTo(3.0f, 5.91f, 3.0f, 9.5f)
                    reflectiveCurveTo(5.91f, 16.0f, 9.5f, 16.0f)
                    curveToRelative(1.61f, 0.0f, 3.09f, -0.59f, 4.23f, -1.57f)
                    lineToRelative(0.27f, 0.28f)
                    verticalLineToRelative(0.79f)
                    lineToRelative(5.0f, 4.99f)
                    lineTo(20.49f, 19.0f)
                    lineToRelative(-4.99f, -5.0f)
                    close()
                    moveTo(9.5f, 14.0f)
                    curveTo(7.01f, 14.0f, 5.0f, 11.99f, 5.0f, 9.5f)
                    reflectiveCurveTo(7.01f, 5.0f, 9.5f, 5.0f)
                    reflectiveCurveTo(14.0f, 7.01f, 14.0f, 9.5f)
                    reflectiveCurveTo(11.99f, 14.0f, 9.5f, 14.0f)
                    close()
                }
            }
        }

        val SearchOff: ImageVector by lazy {
            kzIcon("Filled.SearchOff") {
                kzPath {
                    moveTo(15.5f, 14.0f)
                    horizontalLineToRelative(-0.79f)
                    lineToRelative(-0.28f, -0.27f)
                    curveTo(15.41f, 12.59f, 16.0f, 11.11f, 16.0f, 9.5f)
                    curveTo(16.0f, 5.91f, 13.09f, 3.0f, 9.5f, 3.0f)
                    curveTo(6.08f, 3.0f, 3.28f, 5.64f, 3.03f, 9.0f)
                    horizontalLineToRelative(2.02f)
                    curveTo(5.3f, 6.75f, 7.18f, 5.0f, 9.5f, 5.0f)
                    curveTo(11.99f, 5.0f, 14.0f, 7.01f, 14.0f, 9.5f)
                    reflectiveCurveTo(11.99f, 14.0f, 9.5f, 14.0f)
                    curveToRelative(-0.17f, 0.0f, -0.33f, -0.03f, -0.5f, -0.05f)
                    verticalLineToRelative(2.02f)
                    curveTo(9.17f, 15.99f, 9.33f, 16.0f, 9.5f, 16.0f)
                    curveToRelative(1.61f, 0.0f, 3.09f, -0.59f, 4.23f, -1.57f)
                    lineTo(14.0f, 14.71f)
                    verticalLineToRelative(0.79f)
                    lineToRelative(5.0f, 4.99f)
                    lineTo(20.49f, 19.0f)
                    lineTo(15.5f, 14.0f)
                    close()
                }
                kzPath {
                    moveTo(6.47f, 10.82f)
                    lineToRelative(-2.47f, 2.47f)
                    lineToRelative(-2.47f, -2.47f)
                    lineToRelative(-0.71f, 0.71f)
                    lineToRelative(2.47f, 2.47f)
                    lineToRelative(-2.47f, 2.47f)
                    lineToRelative(0.71f, 0.71f)
                    lineToRelative(2.47f, -2.47f)
                    lineToRelative(2.47f, 2.47f)
                    lineToRelative(0.71f, -0.71f)
                    lineToRelative(-2.47f, -2.47f)
                    lineToRelative(2.47f, -2.47f)
                    close()
                }
            }
        }

        val SystemUpdate: ImageVector by lazy {
            kzIcon("Filled.SystemUpdate") {
                kzPath {
                    moveTo(17.0f, 1.01f)
                    lineTo(7.0f, 1.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(18.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(10.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(19.0f, 3.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -1.99f, -2.0f, -1.99f)
                    close()
                    moveTo(17.0f, 19.0f)
                    lineTo(7.0f, 19.0f)
                    lineTo(7.0f, 5.0f)
                    horizontalLineToRelative(10.0f)
                    verticalLineToRelative(14.0f)
                    close()
                    moveTo(16.0f, 13.0f)
                    horizontalLineToRelative(-3.0f)
                    lineTo(13.0f, 8.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(5.0f)
                    lineTo(8.0f, 13.0f)
                    lineToRelative(4.0f, 4.0f)
                    lineToRelative(4.0f, -4.0f)
                    close()
                }
            }
        }
    }

    object Outlined {
        val ArrowDownward: ImageVector by lazy {
            kzIcon("Outlined.ArrowDownward") {
                kzPath {
                    moveTo(20.0f, 12.0f)
                    lineToRelative(-1.41f, -1.41f)
                    lineTo(13.0f, 16.17f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(12.17f)
                    lineToRelative(-5.58f, -5.59f)
                    lineTo(4.0f, 12.0f)
                    lineToRelative(8.0f, 8.0f)
                    lineToRelative(8.0f, -8.0f)
                    close()
                }
            }
        }

        val ArrowUpward: ImageVector by lazy {
            kzIcon("Outlined.ArrowUpward") {
                kzPath {
                    moveTo(4.0f, 12.0f)
                    lineToRelative(1.41f, 1.41f)
                    lineTo(11.0f, 7.83f)
                    verticalLineTo(20.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(7.83f)
                    lineToRelative(5.58f, 5.59f)
                    lineTo(20.0f, 12.0f)
                    lineToRelative(-8.0f, -8.0f)
                    lineToRelative(-8.0f, 8.0f)
                    close()
                }
            }
        }

        val Bolt: ImageVector by lazy {
            kzIcon("Outlined.Bolt") {
                kzPath {
                    moveTo(11.0f, 21.0f)
                    horizontalLineToRelative(-1.0f)
                    lineToRelative(1.0f, -7.0f)
                    horizontalLineTo(7.5f)
                    curveToRelative(-0.88f, 0.0f, -0.33f, -0.75f, -0.31f, -0.78f)
                    curveTo(8.48f, 10.94f, 10.42f, 7.54f, 13.01f, 3.0f)
                    horizontalLineToRelative(1.0f)
                    lineToRelative(-1.0f, 7.0f)
                    horizontalLineToRelative(3.51f)
                    curveToRelative(0.4f, 0.0f, 0.62f, 0.19f, 0.4f, 0.66f)
                    curveTo(12.97f, 17.55f, 11.0f, 21.0f, 11.0f, 21.0f)
                    close()
                }
            }
        }

        val CalendarMonth: ImageVector by lazy {
            kzIcon("Outlined.CalendarMonth") {
                kzPath {
                    moveTo(19.0f, 4.0f)
                    horizontalLineToRelative(-1.0f)
                    verticalLineTo(2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(2.0f)
                    horizontalLineTo(6.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(5.0f)
                    curveTo(3.89f, 4.0f, 3.01f, 4.9f, 3.01f, 6.0f)
                    lineTo(3.0f, 20.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(6.0f)
                    curveTo(21.0f, 4.9f, 20.1f, 4.0f, 19.0f, 4.0f)
                    close()
                    moveTo(19.0f, 20.0f)
                    horizontalLineTo(5.0f)
                    verticalLineTo(10.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(20.0f)
                    close()
                    moveTo(19.0f, 8.0f)
                    horizontalLineTo(5.0f)
                    verticalLineTo(6.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(8.0f)
                    close()
                    moveTo(9.0f, 14.0f)
                    horizontalLineTo(7.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(14.0f)
                    close()
                    moveTo(13.0f, 14.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(14.0f)
                    close()
                    moveTo(17.0f, 14.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(14.0f)
                    close()
                    moveTo(9.0f, 18.0f)
                    horizontalLineTo(7.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(18.0f)
                    close()
                    moveTo(13.0f, 18.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(18.0f)
                    close()
                    moveTo(17.0f, 18.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(18.0f)
                    close()
                }
            }
        }

        val DarkMode: ImageVector by lazy {
            kzIcon("Outlined.DarkMode") {
                kzPath {
                    moveTo(9.37f, 5.51f)
                    curveTo(9.19f, 6.15f, 9.1f, 6.82f, 9.1f, 7.5f)
                    curveToRelative(0.0f, 4.08f, 3.32f, 7.4f, 7.4f, 7.4f)
                    curveToRelative(0.68f, 0.0f, 1.35f, -0.09f, 1.99f, -0.27f)
                    curveTo(17.45f, 17.19f, 14.93f, 19.0f, 12.0f, 19.0f)
                    curveToRelative(-3.86f, 0.0f, -7.0f, -3.14f, -7.0f, -7.0f)
                    curveTo(5.0f, 9.07f, 6.81f, 6.55f, 9.37f, 5.51f)
                    close()
                    moveTo(12.0f, 3.0f)
                    curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
                    reflectiveCurveToRelative(4.03f, 9.0f, 9.0f, 9.0f)
                    reflectiveCurveToRelative(9.0f, -4.03f, 9.0f, -9.0f)
                    curveToRelative(0.0f, -0.46f, -0.04f, -0.92f, -0.1f, -1.36f)
                    curveToRelative(-0.98f, 1.37f, -2.58f, 2.26f, -4.4f, 2.26f)
                    curveToRelative(-2.98f, 0.0f, -5.4f, -2.42f, -5.4f, -5.4f)
                    curveToRelative(0.0f, -1.81f, 0.89f, -3.42f, 2.26f, -4.4f)
                    curveTo(12.92f, 3.04f, 12.46f, 3.0f, 12.0f, 3.0f)
                    lineTo(12.0f, 3.0f)
                    close()
                }
            }
        }

        val Delete: ImageVector by lazy {
            kzIcon("Outlined.Delete") {
                kzPath {
                    moveTo(16.0f, 9.0f)
                    verticalLineToRelative(10.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(9.0f)
                    horizontalLineToRelative(8.0f)
                    moveToRelative(-1.5f, -6.0f)
                    horizontalLineToRelative(-5.0f)
                    lineToRelative(-1.0f, 1.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(-3.5f)
                    lineToRelative(-1.0f, -1.0f)
                    close()
                    moveTo(18.0f, 7.0f)
                    horizontalLineTo(6.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(7.0f)
                    close()
                }
            }
        }

        val Groups: ImageVector by lazy {
            kzIcon("Outlined.Groups") {
                kzPath {
                    moveTo(4.0f, 13.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    curveTo(2.0f, 12.1f, 2.9f, 13.0f, 4.0f, 13.0f)
                    close()
                    moveTo(5.13f, 14.1f)
                    curveTo(4.76f, 14.04f, 4.39f, 14.0f, 4.0f, 14.0f)
                    curveToRelative(-0.99f, 0.0f, -1.93f, 0.21f, -2.78f, 0.58f)
                    curveTo(0.48f, 14.9f, 0.0f, 15.62f, 0.0f, 16.43f)
                    verticalLineTo(18.0f)
                    lineToRelative(4.5f, 0.0f)
                    verticalLineToRelative(-1.61f)
                    curveTo(4.5f, 15.56f, 4.73f, 14.78f, 5.13f, 14.1f)
                    close()
                    moveTo(20.0f, 13.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    curveTo(18.0f, 12.1f, 18.9f, 13.0f, 20.0f, 13.0f)
                    close()
                    moveTo(24.0f, 16.43f)
                    curveToRelative(0.0f, -0.81f, -0.48f, -1.53f, -1.22f, -1.85f)
                    curveTo(21.93f, 14.21f, 20.99f, 14.0f, 20.0f, 14.0f)
                    curveToRelative(-0.39f, 0.0f, -0.76f, 0.04f, -1.13f, 0.1f)
                    curveToRelative(0.4f, 0.68f, 0.63f, 1.46f, 0.63f, 2.29f)
                    verticalLineTo(18.0f)
                    lineToRelative(4.5f, 0.0f)
                    verticalLineTo(16.43f)
                    close()
                    moveTo(16.24f, 13.65f)
                    curveToRelative(-1.17f, -0.52f, -2.61f, -0.9f, -4.24f, -0.9f)
                    curveToRelative(-1.63f, 0.0f, -3.07f, 0.39f, -4.24f, 0.9f)
                    curveTo(6.68f, 14.13f, 6.0f, 15.21f, 6.0f, 16.39f)
                    verticalLineTo(18.0f)
                    horizontalLineToRelative(12.0f)
                    verticalLineToRelative(-1.61f)
                    curveTo(18.0f, 15.21f, 17.32f, 14.13f, 16.24f, 13.65f)
                    close()
                    moveTo(8.07f, 16.0f)
                    curveToRelative(0.09f, -0.23f, 0.13f, -0.39f, 0.91f, -0.69f)
                    curveToRelative(0.97f, -0.38f, 1.99f, -0.56f, 3.02f, -0.56f)
                    reflectiveCurveToRelative(2.05f, 0.18f, 3.02f, 0.56f)
                    curveToRelative(0.77f, 0.3f, 0.81f, 0.46f, 0.91f, 0.69f)
                    horizontalLineTo(8.07f)
                    close()
                    moveTo(12.0f, 8.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveTo(11.45f, 8.0f, 12.0f, 8.0f)
                    moveTo(12.0f, 6.0f)
                    curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
                    curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
                    reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
                    curveTo(15.0f, 7.34f, 13.66f, 6.0f, 12.0f, 6.0f)
                    lineTo(12.0f, 6.0f)
                    close()
                }
            }
        }

        val LocalFireDepartment: ImageVector by lazy {
            kzIcon("Outlined.LocalFireDepartment") {
                kzPath {
                    moveTo(16.0f, 6.0f)
                    lineToRelative(-0.44f, 0.55f)
                    curveToRelative(-0.42f, 0.52f, -0.98f, 0.75f, -1.54f, 0.75f)
                    curveTo(13.0f, 7.3f, 12.0f, 6.52f, 12.0f, 5.3f)
                    verticalLineTo(2.0f)
                    curveToRelative(0.0f, 0.0f, -8.0f, 4.0f, -8.0f, 11.0f)
                    curveToRelative(0.0f, 4.42f, 3.58f, 8.0f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(8.0f, -3.58f, 8.0f, -8.0f)
                    curveTo(20.0f, 10.04f, 18.39f, 7.38f, 16.0f, 6.0f)
                    close()
                    moveTo(12.0f, 19.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, -0.87f, -2.0f, -1.94f)
                    curveToRelative(0.0f, -0.51f, 0.2f, -0.99f, 0.58f, -1.36f)
                    lineToRelative(1.42f, -1.4f)
                    lineToRelative(1.43f, 1.4f)
                    curveTo(13.8f, 16.07f, 14.0f, 16.55f, 14.0f, 17.06f)
                    curveTo(14.0f, 18.13f, 13.1f, 19.0f, 12.0f, 19.0f)
                    close()
                    moveTo(15.96f, 17.5f)
                    lineTo(15.96f, 17.5f)
                    curveToRelative(0.04f, -0.36f, 0.22f, -1.89f, -1.13f, -3.22f)
                    lineToRelative(0.0f, 0.0f)
                    lineTo(12.0f, 11.5f)
                    lineToRelative(-2.83f, 2.78f)
                    lineToRelative(0.0f, 0.0f)
                    curveToRelative(-1.36f, 1.34f, -1.17f, 2.88f, -1.13f, 3.22f)
                    curveTo(6.79f, 16.4f, 6.0f, 14.79f, 6.0f, 13.0f)
                    curveToRelative(0.0f, -3.16f, 2.13f, -5.65f, 4.03f, -7.25f)
                    curveToRelative(0.23f, 1.99f, 1.93f, 3.55f, 3.99f, 3.55f)
                    curveToRelative(0.78f, 0.0f, 1.54f, -0.23f, 2.18f, -0.66f)
                    curveTo(17.34f, 9.78f, 18.0f, 11.35f, 18.0f, 13.0f)
                    curveTo(18.0f, 14.79f, 17.21f, 16.4f, 15.96f, 17.5f)
                    close()
                }
            }
        }

        val Notifications: ImageVector by lazy {
            kzIcon("Outlined.Notifications") {
                kzPath {
                    moveTo(12.0f, 22.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(18.0f, 16.0f)
                    verticalLineToRelative(-5.0f)
                    curveToRelative(0.0f, -3.07f, -1.63f, -5.64f, -4.5f, -6.32f)
                    lineTo(13.5f, 4.0f)
                    curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
                    reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
                    verticalLineToRelative(0.68f)
                    curveTo(7.64f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
                    verticalLineToRelative(5.0f)
                    lineToRelative(-2.0f, 2.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineToRelative(16.0f)
                    verticalLineToRelative(-1.0f)
                    lineToRelative(-2.0f, -2.0f)
                    close()
                    moveTo(16.0f, 17.0f)
                    lineTo(8.0f, 17.0f)
                    verticalLineToRelative(-6.0f)
                    curveToRelative(0.0f, -2.48f, 1.51f, -4.5f, 4.0f, -4.5f)
                    reflectiveCurveToRelative(4.0f, 2.02f, 4.0f, 4.5f)
                    verticalLineToRelative(6.0f)
                    close()
                }
            }
        }

        val Settings: ImageVector by lazy {
            kzIcon("Outlined.Settings") {
                kzPath {
                    moveTo(19.43f, 12.98f)
                    curveToRelative(0.04f, -0.32f, 0.07f, -0.64f, 0.07f, -0.98f)
                    curveToRelative(0.0f, -0.34f, -0.03f, -0.66f, -0.07f, -0.98f)
                    lineToRelative(2.11f, -1.65f)
                    curveToRelative(0.19f, -0.15f, 0.24f, -0.42f, 0.12f, -0.64f)
                    lineToRelative(-2.0f, -3.46f)
                    curveToRelative(-0.09f, -0.16f, -0.26f, -0.25f, -0.44f, -0.25f)
                    curveToRelative(-0.06f, 0.0f, -0.12f, 0.01f, -0.17f, 0.03f)
                    lineToRelative(-2.49f, 1.0f)
                    curveToRelative(-0.52f, -0.4f, -1.08f, -0.73f, -1.69f, -0.98f)
                    lineToRelative(-0.38f, -2.65f)
                    curveTo(14.46f, 2.18f, 14.25f, 2.0f, 14.0f, 2.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(-0.25f, 0.0f, -0.46f, 0.18f, -0.49f, 0.42f)
                    lineToRelative(-0.38f, 2.65f)
                    curveToRelative(-0.61f, 0.25f, -1.17f, 0.59f, -1.69f, 0.98f)
                    lineToRelative(-2.49f, -1.0f)
                    curveToRelative(-0.06f, -0.02f, -0.12f, -0.03f, -0.18f, -0.03f)
                    curveToRelative(-0.17f, 0.0f, -0.34f, 0.09f, -0.43f, 0.25f)
                    lineToRelative(-2.0f, 3.46f)
                    curveToRelative(-0.13f, 0.22f, -0.07f, 0.49f, 0.12f, 0.64f)
                    lineToRelative(2.11f, 1.65f)
                    curveToRelative(-0.04f, 0.32f, -0.07f, 0.65f, -0.07f, 0.98f)
                    curveToRelative(0.0f, 0.33f, 0.03f, 0.66f, 0.07f, 0.98f)
                    lineToRelative(-2.11f, 1.65f)
                    curveToRelative(-0.19f, 0.15f, -0.24f, 0.42f, -0.12f, 0.64f)
                    lineToRelative(2.0f, 3.46f)
                    curveToRelative(0.09f, 0.16f, 0.26f, 0.25f, 0.44f, 0.25f)
                    curveToRelative(0.06f, 0.0f, 0.12f, -0.01f, 0.17f, -0.03f)
                    lineToRelative(2.49f, -1.0f)
                    curveToRelative(0.52f, 0.4f, 1.08f, 0.73f, 1.69f, 0.98f)
                    lineToRelative(0.38f, 2.65f)
                    curveToRelative(0.03f, 0.24f, 0.24f, 0.42f, 0.49f, 0.42f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(0.25f, 0.0f, 0.46f, -0.18f, 0.49f, -0.42f)
                    lineToRelative(0.38f, -2.65f)
                    curveToRelative(0.61f, -0.25f, 1.17f, -0.59f, 1.69f, -0.98f)
                    lineToRelative(2.49f, 1.0f)
                    curveToRelative(0.06f, 0.02f, 0.12f, 0.03f, 0.18f, 0.03f)
                    curveToRelative(0.17f, 0.0f, 0.34f, -0.09f, 0.43f, -0.25f)
                    lineToRelative(2.0f, -3.46f)
                    curveToRelative(0.12f, -0.22f, 0.07f, -0.49f, -0.12f, -0.64f)
                    lineToRelative(-2.11f, -1.65f)
                    close()
                    moveTo(17.45f, 11.27f)
                    curveToRelative(0.04f, 0.31f, 0.05f, 0.52f, 0.05f, 0.73f)
                    curveToRelative(0.0f, 0.21f, -0.02f, 0.43f, -0.05f, 0.73f)
                    lineToRelative(-0.14f, 1.13f)
                    lineToRelative(0.89f, 0.7f)
                    lineToRelative(1.08f, 0.84f)
                    lineToRelative(-0.7f, 1.21f)
                    lineToRelative(-1.27f, -0.51f)
                    lineToRelative(-1.04f, -0.42f)
                    lineToRelative(-0.9f, 0.68f)
                    curveToRelative(-0.43f, 0.32f, -0.84f, 0.56f, -1.25f, 0.73f)
                    lineToRelative(-1.06f, 0.43f)
                    lineToRelative(-0.16f, 1.13f)
                    lineToRelative(-0.2f, 1.35f)
                    horizontalLineToRelative(-1.4f)
                    lineToRelative(-0.19f, -1.35f)
                    lineToRelative(-0.16f, -1.13f)
                    lineToRelative(-1.06f, -0.43f)
                    curveToRelative(-0.43f, -0.18f, -0.83f, -0.41f, -1.23f, -0.71f)
                    lineToRelative(-0.91f, -0.7f)
                    lineToRelative(-1.06f, 0.43f)
                    lineToRelative(-1.27f, 0.51f)
                    lineToRelative(-0.7f, -1.21f)
                    lineToRelative(1.08f, -0.84f)
                    lineToRelative(0.89f, -0.7f)
                    lineToRelative(-0.14f, -1.13f)
                    curveToRelative(-0.03f, -0.31f, -0.05f, -0.54f, -0.05f, -0.74f)
                    reflectiveCurveToRelative(0.02f, -0.43f, 0.05f, -0.73f)
                    lineToRelative(0.14f, -1.13f)
                    lineToRelative(-0.89f, -0.7f)
                    lineToRelative(-1.08f, -0.84f)
                    lineToRelative(0.7f, -1.21f)
                    lineToRelative(1.27f, 0.51f)
                    lineToRelative(1.04f, 0.42f)
                    lineToRelative(0.9f, -0.68f)
                    curveToRelative(0.43f, -0.32f, 0.84f, -0.56f, 1.25f, -0.73f)
                    lineToRelative(1.06f, -0.43f)
                    lineToRelative(0.16f, -1.13f)
                    lineToRelative(0.2f, -1.35f)
                    horizontalLineToRelative(1.39f)
                    lineToRelative(0.19f, 1.35f)
                    lineToRelative(0.16f, 1.13f)
                    lineToRelative(1.06f, 0.43f)
                    curveToRelative(0.43f, 0.18f, 0.83f, 0.41f, 1.23f, 0.71f)
                    lineToRelative(0.91f, 0.7f)
                    lineToRelative(1.06f, -0.43f)
                    lineToRelative(1.27f, -0.51f)
                    lineToRelative(0.7f, 1.21f)
                    lineToRelative(-1.07f, 0.85f)
                    lineToRelative(-0.89f, 0.7f)
                    lineToRelative(0.14f, 1.13f)
                    close()
                    moveTo(12.0f, 8.0f)
                    curveToRelative(-2.21f, 0.0f, -4.0f, 1.79f, -4.0f, 4.0f)
                    reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
                    reflectiveCurveToRelative(4.0f, -1.79f, 4.0f, -4.0f)
                    reflectiveCurveToRelative(-1.79f, -4.0f, -4.0f, -4.0f)
                    close()
                    moveTo(12.0f, 14.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(0.9f, -2.0f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(2.0f, 0.9f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(-0.9f, 2.0f, -2.0f, 2.0f)
                    close()
                }
            }
        }
    }

    object AutoMirrored {
        object Filled {
            val ArrowBack: ImageVector by lazy {
                kzIcon("AutoMirrored.Filled.ArrowBack", autoMirror = true) {
                    kzPath {
                        moveTo(20.0f, 11.0f)
                        horizontalLineTo(7.83f)
                        lineToRelative(5.59f, -5.59f)
                        lineTo(12.0f, 4.0f)
                        lineToRelative(-8.0f, 8.0f)
                        lineToRelative(8.0f, 8.0f)
                        lineToRelative(1.41f, -1.41f)
                        lineTo(7.83f, 13.0f)
                        horizontalLineTo(20.0f)
                        verticalLineToRelative(-2.0f)
                        close()
                    }
                }
            }

            val DirectionsWalk: ImageVector by lazy {
                kzIcon("AutoMirrored.Filled.DirectionsWalk", autoMirror = true) {
                    kzPath {
                        moveTo(13.5f, 5.5f)
                        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                        reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                        close()
                        moveTo(9.8f, 8.9f)
                        lineTo(7.0f, 23.0f)
                        horizontalLineToRelative(2.1f)
                        lineToRelative(1.8f, -8.0f)
                        lineToRelative(2.1f, 2.0f)
                        verticalLineToRelative(6.0f)
                        horizontalLineToRelative(2.0f)
                        verticalLineToRelative(-7.5f)
                        lineToRelative(-2.1f, -2.0f)
                        lineToRelative(0.6f, -3.0f)
                        curveTo(14.8f, 12.0f, 16.8f, 13.0f, 19.0f, 13.0f)
                        verticalLineToRelative(-2.0f)
                        curveToRelative(-1.9f, 0.0f, -3.5f, -1.0f, -4.3f, -2.4f)
                        lineToRelative(-1.0f, -1.6f)
                        curveToRelative(-0.4f, -0.6f, -1.0f, -1.0f, -1.7f, -1.0f)
                        curveToRelative(-0.3f, 0.0f, -0.5f, 0.1f, -0.8f, 0.1f)
                        lineTo(6.0f, 8.3f)
                        verticalLineTo(13.0f)
                        horizontalLineToRelative(2.0f)
                        verticalLineTo(9.6f)
                        lineToRelative(1.8f, -0.7f)
                    }
                }
            }

            val KeyboardArrowRight: ImageVector by lazy {
                kzIcon("AutoMirrored.Filled.KeyboardArrowRight", autoMirror = true) {
                    kzPath {
                        moveTo(8.59f, 16.59f)
                        lineTo(13.17f, 12.0f)
                        lineTo(8.59f, 7.41f)
                        lineTo(10.0f, 6.0f)
                        lineToRelative(6.0f, 6.0f)
                        lineToRelative(-6.0f, 6.0f)
                        lineToRelative(-1.41f, -1.41f)
                        close()
                    }
                }
            }

            val ShowChart: ImageVector by lazy {
                kzIcon("AutoMirrored.Filled.ShowChart", autoMirror = true) {
                    kzPath {
                        moveTo(3.5f, 18.49f)
                        lineToRelative(6.0f, -6.01f)
                        lineToRelative(4.0f, 4.0f)
                        lineTo(22.0f, 6.92f)
                        lineToRelative(-1.41f, -1.41f)
                        lineToRelative(-7.09f, 7.97f)
                        lineToRelative(-4.0f, -4.0f)
                        lineTo(2.0f, 16.99f)
                        close()
                    }
                }
            }
        }
    }
}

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
