package com.asur.gymapp.core

import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException

// Kept apart from BackendApi.kt so it can be tested without creating the HTTP client.

/** A food lookup that failed, with a message fit to show as is. */
class FoodServiceException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Plain words for what went wrong talking to the food proxy. */
fun foodServiceMessage(e: Throwable): String = when {
    e is HttpRequestTimeoutException -> "The food server is taking too long (it may be waking up). Try again."
    e is ResponseException && e.response.status.value == 429 -> "Too many searches. Wait a moment and try again."
    e is ResponseException && e.response.status.value == 404 -> "That food isn't in the database anymore."
    e is ResponseException -> "The food server had a problem. Try again in a minute."
    else -> "Couldn't reach the food server. Check your connection."
}
