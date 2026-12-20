package com.asur.gymapp

import com.asur.gymapp.auth.LoginScreen
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.UserScopedViewModels
import com.asur.gymapp.core.rememberUserScopedStores
import com.asur.gymapp.core.supabase
import com.asur.gymapp.notifications.registerFcmToken
import com.asur.gymapp.onboarding.OnboardingScreen
import com.asur.gymapp.profile.fetchUserProfile
import com.asur.gymapp.profile.hasHealthConnectPermissions
import com.asur.gymapp.profile.syncHealthConnectData
import com.asur.gymapp.ui.KineZenTheme
import com.asur.gymapp.ui.StampSplash

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.tooling.preview.Preview
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException

@Composable
@Preview
fun App() {
    KineZenTheme {
        // The stamp plays once per launch, over whatever is loading underneath.
        var splashDone by rememberSaveable { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
            AppContent()
            if (!splashDone) StampSplash(onFinished = { splashDone = true })
        }
    }
}

@Composable
private fun AppContent() {
    run {
        val sessionStatus by supabase.auth.sessionStatus.collectAsState()
        val status = sessionStatus
        val userStores = rememberUserScopedStores()

        if (status is SessionStatus.Authenticated) {
            val userId = status.session.user?.id ?: ""
            UserScopedViewModels(userId = userId, holder = userStores) {
                var profile by remember { mutableStateOf<UserProfileRow?>(null) }
                var loading by remember { mutableStateOf(true) }
                var loadError by remember { mutableStateOf<String?>(null) }
                var attempt by remember { mutableStateOf(0) }

                // Re-runs when the session refreshes, too. It deliberately doesn't
                // reset `loading` here: that would blank the screen and throw away
                // AppShell's state on every token refresh.
                LaunchedEffect(status, attempt) {
                    try {
                        profile = fetchUserProfile()
                        loadError = null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // This was uncaught, so starting the app offline crashed it
                        // before any screen appeared. A failed refresh after the
                        // profile has loaded keeps the app as it is.
                        if (profile == null) loadError = e.message ?: "Check your connection and try again."
                        loading = false
                        return@LaunchedEffect
                    }
                    loading = false
                    registerFcmToken()
                    if (hasHealthConnectPermissions()) {
                        syncHealthConnectData()
                    }
                }

                val error = loadError
                when {
                    loading -> {}
                    error != null -> StartupError(message = error, onRetry = { loading = true; attempt++ })
                    profile?.onboarding_completed == true -> AppShell()
                    else -> OnboardingScreen(onComplete = {
                        profile = profile?.copy(onboarding_completed = true)
                    })
                }
            }
        } else {
            // Signed out: the previous user's screens must not come back. A
            // failed token refresh isn't a sign-out, so it keeps them.
            if (status is SessionStatus.NotAuthenticated) {
                LaunchedEffect(Unit) { userStores.clearAll() }
            }
            LoginScreen(onLoggedIn = { })
        }
    }
}

@Composable
private fun StartupError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Couldn't load your profile", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onRetry) { Text("Try again", color = MaterialTheme.colorScheme.primary) }
    }
}
