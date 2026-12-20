package com.asur.gymapp.notifications

import com.asur.gymapp.core.appContext

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives KineZen's pushes. The backend sends data-only messages, so this
 * runs for every one, in the foreground and the background, and the app draws
 * the notification itself (see [KineZenNotifications]).
 */
class KineZenMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // A push can start the process without MainActivity, which is where
        // appContext is normally set.
        appContext = applicationContext
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        if (data.isNotEmpty()) {
            KineZenNotifications.show(applicationContext, data)
        } else {
            // A plain notification message (e.g. sent from the Firebase console).
            val n = message.notification ?: return
            KineZenNotifications.show(
                applicationContext,
                mapOf("title" to n.title.orEmpty(), "body" to n.body.orEmpty(), "channel" to "progress", "route" to "home")
            )
        }
    }

    override fun onNewToken(token: String) {
        // Signed in: store it now. Signed out: App.kt registers it after sign-in.
        scope.launch {
            try {
                registerFcmToken()
            } catch (e: Exception) {
            }
        }
    }
}
