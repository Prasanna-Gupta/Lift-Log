package com.asur.gymapp.profile

actual suspend fun syncHealthConnectData() {
    // Health Connect is Android-only — no-op on iOS.
}

actual suspend fun isHealthConnectAvailable(): Boolean = false

actual suspend fun hasHealthConnectPermissions(): Boolean = false
actual suspend fun requestHealthConnectPermissions(): Boolean = false
actual suspend fun openHealthConnectInstallPage() {}
