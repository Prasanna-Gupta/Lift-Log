package com.asur.gymapp.core

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header

/** Public repo, so no token: GitHub allows 60 unauthenticated calls an hour per IP. */
private const val LATEST_RELEASE_URL = "https://api.github.com/repos/Prasanna-Gupta/Lift-Log/releases/latest"

// Kept out of AppUpdate.kt so tests of the parsing never build an HttpClient.
private val updateClient = HttpClient {
    expectSuccess = true
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        requestTimeoutMillis = 15_000
    }
}

/** The newest published release, or null when there is none (404) or it isn't usable. */
suspend fun fetchLatestRelease(): AppRelease? {
    val body: String = updateClient.get(LATEST_RELEASE_URL) {
        header("Accept", "application/vnd.github+json")
        header("User-Agent", "KineZen-Android")
    }.body()
    return parseLatestRelease(body)
}
