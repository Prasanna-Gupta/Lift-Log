package com.asur.gymapp

import kotlin.coroutines.cancellation.CancellationException
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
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

val HEALTH_PERMISSIONS = setOf(
    HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    HealthPermission.getReadPermission(StepsRecord::class),
    HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
)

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
    val date: String
)

@Serializable
private data class DailyStepsInsert(
    val user_id: String,
    val date: String,
    val steps: Int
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

actual suspend fun syncHealthConnectData() {
    if (!hasHealthConnectPermissions()) {
        Log.d("HealthConnect", "Permissions not granted, skipping sync")
        return
    }
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    val client = HealthConnectClient.getOrCreate(appContext)

    try {
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val startOfToday = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
        val rangeFilter = TimeRangeFilter.between(startOfToday.minus(3, ChronoUnit.DAYS), now)

        val sessions = client.readRecords(
            ReadRecordsRequest(ExerciseSessionRecord::class, timeRangeFilter = rangeFilter)
        ).records

        for (session in sessions) {
            val caloriesResult = try {
                client.aggregate(
                    AggregateRequest(
                        metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(session.startTime, session.endTime)
                    )
                )
            } catch (e: Exception) {
                null
            }
            val calories = caloriesResult?.get(TotalCaloriesBurnedRecord.ENERGY_TOTAL)?.inKilocalories?.toInt()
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
                        date = sessionDate
                    )
                ) { onConflict = "user_id, external_id" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // One failing session must not skip the other sessions or the steps sync below.
                Log.e("HealthConnect", "Session ${session.metadata.id} failed to sync: ${e.message}")
            }
        }

        val stepsAggregate = try {
            client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startOfToday, now)
                )
            )
        } catch (e: Exception) {
            Log.e("HealthConnect", "Steps aggregate failed: ${e.message}")
            null
        }
        val todaySteps = (stepsAggregate?.get(StepsRecord.COUNT_TOTAL) ?: 0L).toInt()
        val today = now.atZone(zone).toLocalDate().toString()

        if (todaySteps > 0) {
            supabase.postgrest.from("daily_steps").upsert(
                DailyStepsInsert(user_id = userId, date = today, steps = todaySteps)
            ) { onConflict = "user_id, date" }
        }
        Log.d("HealthConnect", "Synced $todaySteps steps for $today")

    } catch (e: Exception) {
        Log.e("HealthConnect", "Sync failed: ${e.message}", e)
    }
}

private fun exerciseTypeName(type: Int): String = when (type) {
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Running"
    ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Swimming"
    else -> "Cardio"
}

class HealthConnectSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            syncHealthConnectData()
            Result.success()
        } catch (e: Exception) {
            Log.e("HealthConnect", "Background sync failed: ${e.message}")
            Result.retry()
        }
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
