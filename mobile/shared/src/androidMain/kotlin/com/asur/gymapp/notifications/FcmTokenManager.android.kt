package com.asur.gymapp.notifications

import com.asur.gymapp.core.supabase

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.coroutines.cancellation.CancellationException

actual suspend fun registerFcmToken() {
    if (supabase.auth.currentUserOrNull() == null) {
        Log.d("FCM", "No user session yet, skipping token registration")
        return
    }
    try {
        val token = FirebaseMessaging.getInstance().token.await()
        // An RPC rather than an upsert: if another account used this phone
        // before, the row is theirs and RLS refuses the upsert, which left
        // the phone on the old account (supabase/migrations/0009).
        supabase.postgrest.rpc("claim_device_token", buildJsonObject { put("p_token", token) })
        Log.d("FCM", "Token registered")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("FCM", "Failed to register token: ${e.message}")
    }
}

actual suspend fun unregisterFcmToken() {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    try {
        // Don't hold up sign-out for long when offline.
        withTimeoutOrNull(3_000) {
            val token = FirebaseMessaging.getInstance().token.await()
            supabase.postgrest.from("device_tokens").delete {
                filter {
                    eq("fcm_token", token)
                    eq("user_id", userId)
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("FCM", "Failed to remove token on sign-out: ${e.message}")
    }
}
