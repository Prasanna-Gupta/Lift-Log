package com.asur.gymapp.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

/**
 * Base for ViewModel tests. viewModelScope runs on Dispatchers.Main, which
 * host tests don't have, so it's swapped for a test dispatcher. Launched work
 * then waits until the test calls advanceUntilIdle() (or runCurrent()), which
 * lets a test look at the state while a request is still in flight.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class MainDispatcherTest {
    protected val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setMainDispatcher() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    protected fun runVmTest(body: suspend TestScope.() -> Unit): TestResult = runTest(dispatcher) { body() }
}
