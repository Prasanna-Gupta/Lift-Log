package com.asur.gymapp.auth

import com.asur.gymapp.core.supabase
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.LogoImage
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.Spacing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

private val features = listOf(
    "Streaks and a 12-week heatmap",
    "Calorie and macro targets made for you",
    "Group feed and weekly leaderboard",
)

@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val scope = rememberCoroutineScope()
    var launching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun signIn() {
        if (launching) return
        launching = true
        error = null
        scope.launch {
            try {
                supabase.auth.signInWith(Google, redirectUrl = "com.asur.gymapp://login-callback")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Without a catch, a failure here (no network, no browser
                // to open) escaped the coroutine and crashed the app.
                error = "Couldn't start Google sign-in. ${e.message ?: "Check your connection and try again."}"
            } finally {
                launching = false
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Soft violet glow behind the top of the screen.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-120).dp)
                .size(520.dp)
                .background(
                    Brush.radialGradient(
                        listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), Color.Transparent)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 28.dp)
        ) {
            Spacer(Modifier.weight(1f))
            val tileShape = RoundedCornerShape(26.dp)
            Box(
                modifier = Modifier.size(88.dp)
                    .clip(tileShape)
                    .background(AppColors.AccentContainerDim)
                    .border(1.dp, AppColors.AccentContainer, tileShape)
                    .padding(Spacing.md),
                contentAlignment = Alignment.Center
            ) {
                LogoImage(modifier = Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(28.dp))
            Text(
                buildAnnotatedString {
                    append("Train together.\n")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("Stay consistent.") }
                },
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(Modifier.height(Spacing.md))
            Text(
                "Log workouts and meals, keep your streak alive, and see how your group is doing.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(Spacing.xxl))
            features.forEach { feature ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = Spacing.md)) {
                    Box(
                        modifier = Modifier.size(22.dp).clip(CircleShape).background(AppColors.AccentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(feature, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.weight(1.4f))

            // Light button: the one action on the screen, and the usual look for Google sign-in.
            Box(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .background(MaterialTheme.colorScheme.onSurface)
                    .clickable(enabled = !launching) { signIn() },
                contentAlignment = Alignment.Center
            ) {
                if (launching) {
                    CircularProgressIndicator(color = AppColors.OnAccent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(22.dp).clip(CircleShape).background(Color.White)
                                .border(1.dp, Color(0xFFDDDDDD), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("G", style = MaterialTheme.typography.labelLarge, color = Color(0xFF4285F4))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("Continue with Google", style = MaterialTheme.typography.labelLarge, color = AppColors.OnAccent)
                    }
                }
            }
            Spacer(Modifier.height(Spacing.md))
            Text(
                error ?: "New here? The same button creates your account.",
                style = MaterialTheme.typography.labelMedium,
                color = if (error != null) MaterialTheme.colorScheme.error else AppColors.TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(Spacing.xxl))
        }
    }
}
