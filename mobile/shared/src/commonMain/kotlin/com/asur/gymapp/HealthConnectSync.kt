package com.asur.gymapp

expect suspend fun syncHealthConnectData()
expect suspend fun isHealthConnectAvailable(): Boolean
expect suspend fun hasHealthConnectPermissions(): Boolean
expect suspend fun requestHealthConnectPermissions(): Boolean
expect suspend fun openHealthConnectInstallPage()