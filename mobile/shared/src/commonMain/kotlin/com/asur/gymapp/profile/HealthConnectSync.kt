package com.asur.gymapp.profile

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** What one Health Connect sync found and saved. */
data class HealthSyncResult(
    /** Today's steps, as Health Connect counts them. */
    val steps: Int = 0,
    /** Today's active calories (movement only), or null when no app records them. */
    val activeCalories: Int? = null,
    /** Exercise sessions from the last 3 days that were saved. */
    val sessionsSaved: Int = 0,
    /** Sessions that couldn't be saved. */
    val sessionsFailed: Int = 0,
    /** Why the sync stopped, when it did. */
    val error: String? = null,
)

/** The line under "Health Connect" on Profile after a manual sync. */
fun HealthSyncResult.summary(): String {
    error?.let { return "Sync failed: $it" }
    val parts = buildList {
        add("${formatThousands(steps)} steps")
        activeCalories?.takeIf { it > 0 }?.let { add("$it kcal active") }
        if (sessionsSaved > 0) add(if (sessionsSaved == 1) "1 workout" else "$sessionsSaved workouts")
    }
    val failed = if (sessionsFailed > 0) " ($sessionsFailed couldn't be saved)" else ""
    return "Synced: ${parts.joinToString(" · ")}$failed"
}

/** 6240 -> "6,240". */
fun formatThousands(n: Int): String {
    val digits = kotlin.math.abs(n).toString()
    val grouped = digits.reversed().chunked(3).joinToString(",").reversed()
    return if (n < 0) "-$grouped" else grouped
}

/**
 * Fires after every sync that saved something, so screens already open (the
 * Home feed, Diet's "Burned") refetch instead of showing what they loaded
 * before the sync finished.
 */
object HealthSyncSignal {
    private val _synced = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val synced: SharedFlow<Unit> = _synced.asSharedFlow()

    fun notifySynced() {
        _synced.tryEmit(Unit)
    }
}

expect suspend fun syncHealthConnectData(): HealthSyncResult
expect suspend fun isHealthConnectAvailable(): Boolean
expect suspend fun hasHealthConnectPermissions(): Boolean
expect suspend fun requestHealthConnectPermissions(): Boolean
expect suspend fun openHealthConnectInstallPage()
