package com.asur.gymapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import liftlog.shared.generated.resources.Res
import liftlog.shared.generated.resources.stamp
import org.jetbrains.compose.resources.painterResource

/**
 * Launch animation, about 1.8 s: the stamp drops in large and faint, presses
 * down at full ink, settles with a soft violet bleed, holds for a moment,
 * then the whole screen fades into the app underneath.
 */
@Composable
fun StampSplash(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(1.4f) }
    val ink = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val finish by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        coroutineScope { // drop in
            launch { scale.animateTo(1.28f, tween(260, easing = LinearOutSlowInEasing)) }
            ink.animateTo(0.25f, tween(260))
        }
        coroutineScope { // press
            launch { scale.animateTo(0.94f, tween(180, easing = FastOutLinearInEasing)) }
            ink.animateTo(1f, tween(180))
        }
        coroutineScope { // settle and bleed
            launch { scale.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
            glow.animateTo(1f, tween(320))
        }
        delay(700) // hold the settled stamp
        fade.animateTo(0f, tween(300))
        finish()
    }

    // Read outside drawBehind: MaterialTheme isn't available in draw scope.
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(420.dp).drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.16f + 0.2f * glow.value), Color.Transparent),
                        center = center,
                        radius = size.minDimension / 2
                    )
                )
            }
        )
        Image(
            painter = painterResource(Res.drawable.stamp),
            contentDescription = "KineZen",
            modifier = Modifier.size(200.dp).graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = ink.value
            }
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Text(
                buildAnnotatedString {
                    append("Kine")
                    withStyle(SpanStyle(color = accent)) { append("Zen") }
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "Train together. Stay consistent.",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.TextTertiary
            )
        }
    }
}
