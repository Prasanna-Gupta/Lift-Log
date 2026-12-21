package com.asur.gymapp.profile

actual suspend fun syncHealthConnectData(): HealthSyncResult =
    // Health Connect is Android-only.
    HealthSyncResult(error = "Health Connect isn't available on iOS")

actual suspend fun isHealthConnectAvailable(): Boolean = false

actual suspend fun hasHealthConnectPermissions(): Boolean = false
actual suspend fun requestHealthConnectPermissions(): Boolean = false
actual suspend fun openHealthConnectInstallPage() {}
