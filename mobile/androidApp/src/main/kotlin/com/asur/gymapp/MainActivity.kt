package com.asur.gymapp

import com.asur.gymapp.core.appContext
import com.asur.gymapp.core.supabase
import com.asur.gymapp.notifications.KineZenNotifications
import com.asur.gymapp.profile.HEALTH_PERMISSIONS
import com.asur.gymapp.profile.HEALTH_REQUEST_PERMISSIONS
import com.asur.gymapp.profile.launchHealthConnectPermissionRequest
import com.asur.gymapp.profile.pendingHealthConnectPermissionResult
import com.asur.gymapp.profile.scheduleHealthConnectBackgroundSync

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted or not — registerFcmToken() in App.kt handles the actual token registration regardless */ }
    private val healthConnectPermissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { grantedPermissions ->
        Log.d("HealthConnect", "Callback fired. Granted: $grantedPermissions, pending deferred present: ${pendingHealthConnectPermissionResult != null}")
        val allGranted = grantedPermissions.containsAll(HEALTH_PERMISSIONS)
        pendingHealthConnectPermissionResult?.complete(allGranted)
        pendingHealthConnectPermissionResult = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        appContext = applicationContext
        supabase.handleDeeplinks(intent)
        scheduleHealthConnectBackgroundSync(applicationContext)
        KineZenNotifications.ensureChannels(applicationContext)
        // Opened by tapping a notification. Only on a fresh start: after a
        // rotation the same intent comes back and would open it a second time.
        if (savedInstanceState == null) KineZenNotifications.handleIntent(intent)

        launchHealthConnectPermissionRequest = {
            Log.d("HealthConnect", "Launching request for: $HEALTH_REQUEST_PERMISSIONS")
            healthConnectPermissionLauncher.launch(HEALTH_REQUEST_PERMISSIONS)
        }

        // Force-persist the session on every state change, including silent
        // background refreshes — closes the gap if the SDK's own auto-persist
        // doesn't fire reliably on refresh, not just on initial sign-in.
        lifecycleScope.launch {
            supabase.auth.sessionStatus.collect { status ->
                if (status is SessionStatus.Authenticated) {
                    supabase.auth.sessionManager.saveSession(status.session)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        supabase.handleDeeplinks(intent)
        KineZenNotifications.handleIntent(intent)
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
