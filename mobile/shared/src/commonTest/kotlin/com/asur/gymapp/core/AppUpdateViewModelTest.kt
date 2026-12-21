package com.asur.gymapp.core

import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppUpdateViewModelTest : MainDispatcherTest() {

    private val newer = AppRelease("1.0.1", "https://x/KineZen-1.0.1.apk")

    private fun vm(
        current: String = "1.0.0",
        latest: suspend () -> AppRelease? = { newer },
        dismissed: String? = null,
        saved: MutableList<String> = mutableListOf(),
    ) = AppUpdateViewModel(
        currentVersion = { current },
        fetchLatest = latest,
        dismissedVersion = { dismissed },
        saveDismissed = { saved += it },
    )

    @Test
    fun offersANewerRelease() = runVmTest {
        val vm = vm()
        advanceUntilIdle()
        assertEquals(newer, vm.available.value)
    }

    @Test
    fun staysQuietWhenUpToDateOrAhead() = runVmTest {
        val same = vm(current = "1.0.1")
        val ahead = vm(current = "1.1.0")
        advanceUntilIdle()
        assertNull(same.available.value)
        assertNull(ahead.available.value)
    }

    @Test
    fun staysQuietWhenTheCheckFailsOrFindsNothing() = runVmTest {
        val failing = vm(latest = { error("offline") })
        val none = vm(latest = { null })
        advanceUntilIdle()
        assertNull(failing.available.value)
        assertNull(none.available.value)
    }

    @Test
    fun dismissHidesThatVersionAndRemembersIt() = runVmTest {
        val saved = mutableListOf<String>()
        val vm = vm(saved = saved)
        advanceUntilIdle()
        vm.dismiss()
        assertNull(vm.available.value)
        assertEquals(listOf("1.0.1"), saved)
    }

    @Test
    fun aDismissedVersionIsNotOfferedAgainButALaterOneIs() = runVmTest {
        val sameAgain = vm(dismissed = "1.0.1")
        val later = vm(dismissed = "1.0.0")
        advanceUntilIdle()
        assertNull(sameAgain.available.value)
        assertEquals(newer, later.available.value)
    }
}
