package com.asur.gymapp.profile

import com.asur.gymapp.core.appContext
import com.asur.gymapp.core.supabase

import kotlin.coroutines.cancellation.CancellationException
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CompletableDeferred
import android.content.Intent
import android.net.Uri
import android.content.Context
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

actual suspend fun openHealthConnectInstallPage() {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("market://details?id=com.google.android.apps.healthdata")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        appContext.startActivity(intent)
    } catch (e: Exception) {
        val fallback = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        appContext.startActivity(fallback)
    }
}

var pendingHealthConnectPermissionResult: CompletableDeferred<Boolean>? = null
var launchHealthConnectPermissionRequest: (() -> Unit)? = null

actual suspend fun requestHealthConnectPermissions(): Boolean {
    val launcher = launchHealthConnectPermissionRequest ?: return false
    val deferred = CompletableDeferred<Boolean>()
    pendingHealthConnectPermissionResult = deferred
    launcher()
    return deferred.await()
}

/** Needed for the sync to work at all; "Connected" means all of these are granted. */
val HEALTH_PERMISSIONS = setOf(
    HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    HealthPermission.getReadPermission(StepsRecord::class),
    HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
    HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
    // For the cardio detail screen. Adding them means people who connected
    // before tap Connect once more.
    HealthPermission.getReadPermission(DistanceRecord::class),
    HealthPermission.getReadPermission(HeartRateRecord::class),
)

/**
 * Lets the 15-minute WorkManager sync read while the app is closed. Without it
 * Health Connect refuses every background read. Only Android 14+ (Health
 * Connect built into the system) has it, so older phones are never asked.
 */
private const val BACKGROUND_READ_PERMISSION = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

/** What the Connect button asks for: the required set, plus background reads where they exist. */
val HEALTH_REQUEST_PERMISSIONS: Set<String>
    get() = if (Build.VERSION.SDK_INT >= 34) HEALTH_PERMISSIONS + BACKGROUND_READ_PERMISSION else HEALTH_PERMISSIONS

@Serializable
private data class CardioSessionInsert(
    val user_id: String,
    val external_id: String,
    val activity_type: String,
    val title: String? = null,
    val start_time: String,
    val end_time: String,
    val calories_burned: Int? = null,
    val distance_meters: Double? = null,
    val avg_heart_rate: Int? = null,
    val min_heart_rate: Int? = null,
    val max_heart_rate: Int? = null,
    val date: String
)

@Serializable
private data class DailyStepsInsert(
    val user_id: String,
    val date: String,
    val steps: Int,
    val active_calories: Int? = null,
)

actual suspend fun isHealthConnectAvailable(): Boolean {
    return try {
        val status = HealthConnectClient.getSdkStatus(appContext)
        Log.d("HealthConnect", "SDK status: $status (available=${HealthConnectClient.SDK_AVAILABLE}, unavailable=${HealthConnectClient.SDK_UNAVAILABLE}, update_required=${HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED})")
        status == HealthConnectClient.SDK_AVAILABLE
    } catch (e: Exception) {
        Log.e("HealthConnect", "getSdkStatus threw: ${e.message}")
        false
    }
}

actual suspend fun hasHealthConnectPermissions(): Boolean {
    if (!isHealthConnectAvailable()) return false
    val client = HealthConnectClient.getOrCreate(appContext)
    val granted = client.permissionController.getGrantedPermissions()
    return granted.containsAll(HEALTH_PERMISSIONS)
}

actual suspend fun syncHealthConnectData(): HealthSyncResult {
    if (!hasHealthConnectPermissions()) {
        Log.d("HealthConnect", "Permissions not granted, skipping sync")
        return HealthSyncResult(error = "Health Connect permissions are off. Tap Connect again.")
    }
    val userId = supabase.auth.currentUserOrNull()?.id
        ?: return HealthSyncResult(error = "Not signed in")
    val client = HealthConnectClient.getOrCreate(appContext)

    return try {
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val startOfToday = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
        val rangeFilter = TimeRangeFilter.between(startOfToday.minus(3, ChronoUnit.DAYS), now)

        val sessions = client.readRecords(
            ReadRecordsRequest(ExerciseSessionRecord::class, timeRangeFilter = rangeFilter)
        ).records
        Log.d("HealthConnect", "Read ${sessions.size} exercise sessions: ${sessions.map { "${it.exerciseType}@${it.metadata.dataOrigin.packageName}" }}")

        var saved = 0
        var failed = 0
        for (session in sessions) {
            // One request for every number the detail screen shows. A band that
            // records no distance or heart rate just leaves those out (null).
            val totals = try {
                client.aggregate(
                    AggregateRequest(
                        metrics = setOf(
                            TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                            DistanceRecord.DISTANCE_TOTAL,
                            HeartRateRecord.BPM_AVG,
                            HeartRateRecord.BPM_MIN,
                            HeartRateRecord.BPM_MAX,
                        ),
                        timeRangeFilter = TimeRangeFilter.between(session.startTime, session.endTime)
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HealthConnect", "Session ${session.metadata.id} totals failed: ${e.message}")
                null
            }
            val calories = totals?.get(TotalCaloriesBurnedRecord.ENERGY_TOTAL)?.inKilocalories?.toInt()
            val distanceMeters = totals?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters?.takeIf { it > 0.0 }
            val sessionDate = session.startTime.atZone(zone).toLocalDate().toString()

            try {
                supabase.postgrest.from("cardio_sessions").upsert(
                    CardioSessionInsert(
                        user_id = userId,
                        external_id = session.metadata.id,
                        activity_type = exerciseTypeName(session.exerciseType),
                        title = session.title,
                        start_time = session.startTime.toString(),
                        end_time = session.endTime.toString(),
                        calories_burned = calories,
                        distance_meters = distanceMeters,
                        avg_heart_rate = totals?.get(HeartRateRecord.BPM_AVG)?.toInt(),
                        min_heart_rate = totals?.get(HeartRateRecord.BPM_MIN)?.toInt(),
                        max_heart_rate = totals?.get(HeartRateRecord.BPM_MAX)?.toInt(),
                        date = sessionDate
                    )
                ) { onConflict = "user_id, external_id" }
                saved++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // One failing session must not skip the other sessions or the steps sync below.
                failed++
                Log.e("HealthConnect", "Session ${session.metadata.id} failed to sync: ${e.message}")
            }
        }

        val today = TimeRangeFilter.between(startOfToday, now)
        val todaySteps = client.aggregate(
            AggregateRequest(metrics = setOf(StepsRecord.COUNT_TOTAL), timeRangeFilter = today)
        ).get(StepsRecord.COUNT_TOTAL)?.toInt() ?: 0
        // Movement calories only. Many bands write just the total (which
        // includes resting energy), so this can be missing.
        val activeCalories = try {
            client.aggregate(
                AggregateRequest(metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL), timeRangeFilter = today)
            ).get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories?.toInt()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("HealthConnect", "Active calories aggregate failed: ${e.message}")
            null
        }
        val todayDate = now.atZone(zone).toLocalDate().toString()

        if (todaySteps > 0 || (activeCalories ?: 0) > 0) {
            supabase.postgrest.from("daily_steps").upsert(
                DailyStepsInsert(user_id = userId, date = todayDate, steps = todaySteps, active_calories = activeCalories)
            ) { onConflict = "user_id, date" }
        }
        Log.d("HealthConnect", "Synced $todaySteps steps, $activeCalories active kcal, $saved sessions ($failed failed) for $todayDate")
        if (saved > 0 || todaySteps > 0 || (activeCalories ?: 0) > 0) HealthSyncSignal.notifySynced()
        HealthSyncResult(
            steps = todaySteps,
            activeCalories = activeCalories,
            sessionsSaved = saved,
            sessionsFailed = failed,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: SecurityException) {
        // Health Connect refuses reads from the background without the
        // background permission, and after permissions are revoked.
        Log.e("HealthConnect", "Sync refused: ${e.message}")
        HealthSyncResult(error = "Health Connect refused access. Check its permissions for KineZen.")
    } catch (e: Exception) {
        Log.e("HealthConnect", "Sync failed: ${e.message}", e)
        HealthSyncResult(error = e.message ?: "Unknown error")
    }
}

private fun exerciseTypeName(type: Int): String = when (type) {
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Running"
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill"
    ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
    ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Indoor cycling"
    ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
    ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
    ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing"
    ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
    ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> "Stair climbing"
    ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
    ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
    ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
    ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Strength training"
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Swimming"
    else -> "Cardio"
}

class HealthConnectSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val result = syncHealthConnectData()
        // A refusal (no background permission) won't fix itself by retrying;
        // the next 15-minute run tries again anyway.
        result.error?.let { Log.d("HealthConnect", "Background sync: $it") }
        return Result.success()
    }
}

fun scheduleHealthConnectBackgroundSync(context: Context) {
    val request = PeriodicWorkRequestBuilder<HealthConnectSyncWorker>(
        15, TimeUnit.MINUTES
    ).build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "health_connect_sync",
        ExistingPeriodicWorkPolicy.KEEP,
        request
    )
}
