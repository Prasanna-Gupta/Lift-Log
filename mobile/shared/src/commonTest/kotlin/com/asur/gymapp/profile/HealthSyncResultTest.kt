package com.asur.gymapp.profile

import kotlin.test.Test
import kotlin.test.assertEquals

class HealthSyncResultTest {

    @Test
    fun groupsThousands() {
        assertEquals("0", formatThousands(0))
        assertEquals("999", formatThousands(999))
        assertEquals("6,240", formatThousands(6240))
        assertEquals("1,234,567", formatThousands(1234567))
    }

    @Test
    fun summarisesWhatWasSynced() {
        assertEquals(
            "Synced: 6,240 steps · 310 kcal active · 2 workouts",
            HealthSyncResult(steps = 6240, activeCalories = 310, sessionsSaved = 2).summary()
        )
        assertEquals("Synced: 0 steps", HealthSyncResult().summary())
        assertEquals(
            "Synced: 120 steps · 1 workout (1 couldn't be saved)",
            HealthSyncResult(steps = 120, activeCalories = 0, sessionsSaved = 1, sessionsFailed = 1).summary()
        )
    }

    @Test
    fun anErrorWinsOverCounts() {
        assertEquals("Sync failed: offline", HealthSyncResult(steps = 50, error = "offline").summary())
    }
}
