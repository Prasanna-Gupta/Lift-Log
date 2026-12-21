package com.asur.gymapp.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * KineZen is shared as an APK, not through a store, so the app looks for new
 * builds itself: the latest GitHub release of the repo, tagged with the
 * versionName (v1.0.1 or 1.0.1) and carrying the APK as an asset.
 */
data class AppRelease(
    val versionName: String,
    /** The APK asset, or the release page when no APK is attached. */
    val downloadUrl: String,
)

/** The versionName this build was made with (mobile/version.properties). */
expect fun appVersionName(): String

/** Small key-value store that survives restarts (SharedPreferences on Android). */
expect object LocalPrefs {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

/** "v1.2.3", "1.2.3" or "1.2" to [1, 2, 3] / [1, 2, 0]; null for anything else. */
fun parseVersion(raw: String): List<Int>? {
    val parts = raw.trim().removePrefix("v").removePrefix("V").split(".")
    if (parts.size !in 2..3) return null
    val numbers = parts.map { it.toIntOrNull()?.takeIf { n -> n >= 0 } ?: return null }
    return numbers + List(3 - numbers.size) { 0 }
}

/** True only when both parse and [latest] is strictly higher than [current]. */
fun isNewerVersion(latest: String, current: String): Boolean {
    val a = parseVersion(latest) ?: return false
    val b = parseVersion(current) ?: return false
    for (i in 0 until 3) {
        if (a[i] != b[i]) return a[i] > b[i]
    }
    return false
}

private val releaseJson = Json { ignoreUnknownKeys = true }

/**
 * Reads GitHub's "latest release" response. Drafts and pre-releases are
 * skipped, and so is a tag that isn't a version, so a stray release can't
 * prompt anyone to update.
 */
fun parseLatestRelease(body: String): AppRelease? {
    val obj = runCatching { releaseJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
    if (obj.flag("draft") || obj.flag("prerelease")) return null
    val tag = obj.text("tag_name") ?: return null
    val version = parseVersion(tag) ?: return null
    val apk = runCatching { obj["assets"]?.jsonArray }.getOrNull().orEmpty()
        .mapNotNull { runCatching { it.jsonObject }.getOrNull() }
        .firstOrNull { it.text("name")?.endsWith(".apk", ignoreCase = true) == true }
        ?.text("browser_download_url")
    val url = apk ?: obj.text("html_url") ?: return null
    return AppRelease(versionName = version.joinToString("."), downloadUrl = url)
}

private fun JsonObject.text(key: String): String? =
    runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()

private fun JsonObject.flag(key: String): Boolean =
    runCatching { this[key]?.jsonPrimitive?.booleanOrNull }.getOrNull() == true
