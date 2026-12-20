package com.asur.gymapp.core

import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals

class FoodServiceMessageTest {

    @Test
    fun timeoutsSayTheServerMayBeWakingUp() {
        assertEquals(
            "The food server is taking too long (it may be waking up). Try again.",
            foodServiceMessage(HttpRequestTimeoutException("https://example/food/search", 70_000))
        )
    }

    @Test
    fun anythingElseIsAConnectionProblem() {
        assertEquals(
            "Couldn't reach the food server. Check your connection.",
            foodServiceMessage(IllegalStateException("Unable to resolve host"))
        )
    }
}
