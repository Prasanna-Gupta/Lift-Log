package com.asur.gymapp.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * calculateTargets drives every calorie and macro number the user sees, and it
 * is written once at onboarding and then trusted everywhere. The expected
 * values below were computed from the Mifflin-St Jeor equation independently
 * of the implementation, so they check the formula rather than echo the code.
 *
 * Note that the production code truncates with toInt() rather than rounding,
 * so a target of 2797.75 kcal is reported as 2797. These tests encode that.
 */
class TargetCalculatorTest {

    @Test
    fun maleModerateMaintain() {
        // BMR = 10(80) + 6.25(180) - 5(25) + 5 = 1805
        // maintenance = 1805 * 1.55 = 2797.75
        val t = calculateTargets(
            weightKg = 80.0, heightCm = 180.0, age = 25, isMale = true,
            activityLevel = ActivityLevel.MODERATE, goal = Goal.MAINTAIN
        )
        assertEquals(2797, t.maintenanceCalories)
        assertEquals(2797, t.targetCalories, "maintain must not adjust calories")
        assertEquals(144, t.targetProteinG, "80kg at 1.8 g/kg")
        assertEquals(77, t.targetFatG, "25% of calories at 9 kcal/g")
        assertEquals(39, t.targetFiberG, "14 g per 1000 kcal")
    }

    @Test
    fun femaleSedentaryCut() {
        // BMR = 10(60) + 6.25(165) - 5(30) - 161 = 1320.25
        // maintenance = 1320.25 * 1.2 = 1584.3 ; cut = 1584.3 * 0.8 = 1267.44
        val t = calculateTargets(
            weightKg = 60.0, heightCm = 165.0, age = 30, isMale = false,
            activityLevel = ActivityLevel.SEDENTARY, goal = Goal.CUT
        )
        assertEquals(1584, t.maintenanceCalories)
        assertEquals(1267, t.targetCalories, "a cut is 20% below maintenance")
        assertEquals(132, t.targetProteinG, "a cut raises protein to 2.2 g/kg")
        assertEquals(35, t.targetFatG)
        assertEquals(17, t.targetFiberG)
    }

    @Test
    fun maleActiveBulk() {
        // BMR = 10(70) + 6.25(175) - 5(22) + 5 = 1688.75
        // maintenance = 1688.75 * 1.725 = 2913.09375 ; bulk = * 1.15 = 3350.06...
        val t = calculateTargets(
            weightKg = 70.0, heightCm = 175.0, age = 22, isMale = true,
            activityLevel = ActivityLevel.ACTIVE, goal = Goal.BULK
        )
        assertEquals(2913, t.maintenanceCalories)
        assertEquals(3350, t.targetCalories, "a bulk is 15% above maintenance")
        assertEquals(126, t.targetProteinG, "a bulk stays at 1.8 g/kg")
    }

    @Test
    fun femaleVeryActiveMaintain() {
        // BMR = 10(55) + 6.25(160) - 5(40) - 161 = 1189
        val t = calculateTargets(
            weightKg = 55.0, heightCm = 160.0, age = 40, isMale = false,
            activityLevel = ActivityLevel.VERY_ACTIVE, goal = Goal.MAINTAIN
        )
        assertEquals(2259, t.maintenanceCalories)
        assertEquals(2259, t.targetCalories)
        assertEquals(99, t.targetProteinG)
    }

    @Test
    fun sexChangesBmrByExactly166() {
        // The only difference between the two Mifflin-St Jeor forms is
        // +5 for men and -161 for women.
        fun maintenanceFor(male: Boolean) = calculateTargets(
            weightKg = 70.0, heightCm = 175.0, age = 30, isMale = male,
            activityLevel = ActivityLevel.SEDENTARY, goal = Goal.MAINTAIN
        ).maintenanceCalories
        val delta = maintenanceFor(true) - maintenanceFor(false)
        // 166 kcal of BMR scaled by the 1.2 sedentary multiplier.
        assertEquals((166 * 1.2).toInt(), delta)
    }

    @Test
    fun cutIsBelowMaintainIsBelowBulk() {
        fun targetFor(goal: Goal) = calculateTargets(
            weightKg = 75.0, heightCm = 178.0, age = 28, isMale = true,
            activityLevel = ActivityLevel.MODERATE, goal = goal
        ).targetCalories
        assertTrue(
            targetFor(Goal.CUT) < targetFor(Goal.MAINTAIN),
            "a cut must come in under maintenance"
        )
        assertTrue(
            targetFor(Goal.MAINTAIN) < targetFor(Goal.BULK),
            "a bulk must come in over maintenance"
        )
    }

    @Test
    fun maintenanceRisesWithActivity() {
        val ordered = listOf(
            ActivityLevel.SEDENTARY, ActivityLevel.LIGHT, ActivityLevel.MODERATE,
            ActivityLevel.ACTIVE, ActivityLevel.VERY_ACTIVE
        ).map { level ->
            calculateTargets(
                weightKg = 70.0, heightCm = 175.0, age = 30, isMale = true,
                activityLevel = level, goal = Goal.MAINTAIN
            ).maintenanceCalories
        }
        assertEquals(
            ordered.sorted(), ordered,
            "each activity level must raise maintenance above the one below it"
        )
        assertEquals(ordered.distinct().size, ordered.size, "no two levels may tie")
    }

    @Test
    fun onlyACutRaisesProteinPerKg() {
        // Protein depends solely on body weight and goal, not on activity.
        fun proteinFor(goal: Goal, activity: ActivityLevel) = calculateTargets(
            weightKg = 80.0, heightCm = 180.0, age = 25, isMale = true,
            activityLevel = activity, goal = goal
        ).targetProteinG
        assertEquals(176, proteinFor(Goal.CUT, ActivityLevel.SEDENTARY), "80kg at 2.2")
        assertEquals(144, proteinFor(Goal.MAINTAIN, ActivityLevel.SEDENTARY))
        assertEquals(144, proteinFor(Goal.BULK, ActivityLevel.SEDENTARY))
        assertEquals(
            proteinFor(Goal.CUT, ActivityLevel.SEDENTARY),
            proteinFor(Goal.CUT, ActivityLevel.VERY_ACTIVE),
            "activity level must not move protein"
        )
    }

    // -- unit conversions ----------------------------------------------------

    @Test
    fun weightConversionsAreInverse() {
        for (kg in listOf(0.0, 55.0, 72.5, 80.0, 140.0)) {
            assertEquals(kg, lbToKg(kgToLb(kg)), 1e-9, "round trip at $kg kg")
        }
        // A known reference point rather than only self-consistency.
        assertEquals(220.462, kgToLb(100.0), 1e-3)
    }

    @Test
    fun heightConversionsAreInverse() {
        for (cm in listOf(0.0, 160.0, 165.5, 180.0, 200.0)) {
            // Not exact: 165.5 cm round-trips to 165.49999999999997.
            assertTrue(
                abs(cm - inToCm(cmToIn(cm))) < 1e-9,
                "round trip at $cm cm drifted too far"
            )
        }
        assertEquals(70.866, cmToIn(180.0), 1e-3)
        assertEquals(5.0 * 12 + 10.0, cmToIn(177.8), 1e-6, "177.8 cm is exactly 5'10\"")
    }
}
