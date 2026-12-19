package com.asur.gymapp.profile

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.Goal
import com.asur.gymapp.core.UserProfileRow

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileEditMathTest {

    @Test
    fun heightNeverShowsTwelveInches() {
        // 182 cm is 71.65 in: the old split gave 5' 12".
        assertEquals(FeetInches(6, 0), cmToFeetInches(182.0))
        assertEquals(FeetInches(5, 11), cmToFeetInches(180.0)) // 70.87 in → 71
        assertEquals(FeetInches(5, 7), cmToFeetInches(170.0))  // 66.93 in → 67
    }

    @Test
    fun feetAndInchesRoundTripToTheSameCentimetres() {
        for (cm in 150..210) {
            val fi = cmToFeetInches(cm.toDouble())
            val back = feetInchesToCm(fi.feet, fi.inches)
            assertTrue(kotlin.math.abs(back - cm) <= 1.27, "$cm cm came back as $back")
            assertTrue(fi.inches in 0..11)
        }
    }

    @Test
    fun editNeedsEveryFieldAndSensibleNumbers() {
        assertEquals("Fill in every field before saving", profileEditError(null, 180.0, ActivityLevel.LIGHT, Goal.CUT))
        assertEquals("Fill in every field before saving", profileEditError(80.0, 180.0, null, Goal.CUT))
        assertEquals("Those numbers look off — check weight and height", profileEditError(15.0, 180.0, ActivityLevel.LIGHT, Goal.CUT))
        assertEquals("Those numbers look off — check weight and height", profileEditError(80.0, 260.0, ActivityLevel.LIGHT, Goal.CUT))
        assertNull(profileEditError(80.0, 180.0, ActivityLevel.LIGHT, Goal.CUT))
    }

    @Test
    fun ageLabelSurvivesBadDates() {
        val today = LocalDate(2026, 12, 19)
        assertEquals("25", ageLabel("2001-06-01", today))
        assertEquals("—", ageLabel(null, today))
        assertEquals("—", ageLabel("01/06/2001", today))
    }

    @Test
    fun privacySwitchesReadAndWriteTheirOwnColumn() {
        val profile = UserProfileRow(id = "u", feed_visible_diet = false, show_on_leaderboard = null)
        assertFalse(PrivacySetting.DIET.isOn(profile))
        assertTrue(PrivacySetting.LEADERBOARD.isOn(profile), "unset counts as on")
        assertTrue(PrivacySetting.WORKOUTS.isOn(null), "no profile counts as on")

        val changed = PrivacySetting.CARDIO.applyTo(profile, false)
        assertFalse(PrivacySetting.CARDIO.isOn(changed))
        assertEquals(profile.copy(feed_visible_cardio = false), changed, "nothing else changes")
    }

    @Test
    fun initialsTakeFirstAndLastWord() {
        assertEquals("PG", initialsFor("Prasanna Gupta"))
        assertEquals("AB", initialsFor("  ana maria  bell "))
        assertEquals("P", initialsFor("prasanna"))
        assertEquals("?", initialsFor(null))
        assertEquals("?", initialsFor("   "))
    }

    @Test
    fun everyActivityAndGoalHasShortLabels() {
        ActivityLevel.entries.forEach {
            assertTrue(it.title().isNotBlank())
            assertTrue(it.detail().isNotBlank())
        }
        assertEquals(listOf("Cut", "Maintain", "Bulk"), Goal.entries.map { it.shortName() })
    }
}
