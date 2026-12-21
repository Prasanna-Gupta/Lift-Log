package com.asur.gymapp.core

import android.content.Context

actual fun appVersionName(): String =
    runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName }
        .getOrNull() ?: "0.0.0"

actual object LocalPrefs {
    private const val PREFS_NAME = "kinezen_prefs"

    private val prefs get() = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    actual fun getString(key: String): String? = prefs.getString(key, null)

    actual fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}
