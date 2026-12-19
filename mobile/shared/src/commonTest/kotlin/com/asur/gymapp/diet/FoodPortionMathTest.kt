package com.asur.gymapp.diet

import com.asur.gymapp.core.FoodDetail
import com.asur.gymapp.core.FoodPortion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * These functions turn "2 × medium banana" into the calories and macros that
 * are saved to the diet log. A scaling slip here is silently wrong in every
 * total, target bar and feed post that follows.
 */
class FoodPortionMathTest {

    private val rice = FoodDetail(
        fdcId = 1,
        description = "Rice, cooked",
        caloriesPer100g = 130.0,
        proteinPer100g = 2.7,
        fatPer100g = 0.3,
        fiberPer100g = 0.4,
    )

    @Test
    fun hundredGramsIsThePer100gValues() {
        val e = gramsDietEntry(rice, 100.0)
        assertEquals(130, e.calories)
        assertEquals(2.7, e.proteinG, 1e-9)
        assertEquals(0.3, e.fatG!!, 1e-9)
        assertEquals(0.4, e.fiberG!!, 1e-9)
        assertEquals("Rice, cooked (100g)", e.label)
    }

    @Test
    fun gramsScaleLinearly() {
        val e = gramsDietEntry(rice, 250.0)
        assertEquals(325, e.calories)
        assertEquals(6.75, e.proteinG, 1e-9)
    }

    @Test
    fun caloriesAreTruncatedNotRounded() {
        // 33.3 g → 130 * 0.333 = 43.29
        assertEquals(43, gramsDietEntry(rice, 33.3).calories)
    }

    @Test
    fun portionMultipliesGramsByQuantity() {
        val cup = FoodPortion("cup", 158.0)
        val e = portionDietEntry(rice, cup, 2.0)
        // 316 g → 130 * 3.16 = 410.8
        assertEquals(410, e.calories)
        assertEquals("Rice, cooked (2 × cup)", e.label)
    }

    @Test
    fun fractionalQuantityKeepsItsDecimalInTheLabel() {
        val e = portionDietEntry(rice, FoodPortion("cup", 158.0), 0.5)
        assertEquals("Rice, cooked (0.5 × cup)", e.label)
        assertEquals(102, e.calories) // 79 g → 102.7
    }

    @Test
    fun missingNutrientsCountAsZero() {
        val bare = FoodDetail(fdcId = 2, description = "Mystery")
        val e = gramsDietEntry(bare, 200.0)
        assertEquals(0, e.calories)
        assertEquals(0.0, e.proteinG)
        assertEquals(0.0, e.fatG)
        assertEquals(0.0, e.fiberG)
    }

    @Test
    fun parseAcceptsOnlyAmountsAboveZero() {
        assertEquals(1.5, parsePositiveAmount("1.5"))
        assertEquals(0.5, parsePositiveAmount(".5"))
        assertNull(parsePositiveAmount("0"))
        assertNull(parsePositiveAmount("0.0"))
        assertNull(parsePositiveAmount(""))
        assertNull(parsePositiveAmount("."))
    }

    @Test
    fun sanitizeKeepsDigitsAndOneDecimalPoint() {
        assertEquals("1.23", sanitizeAmount("1.2.3", maxLength = 5))
        assertEquals("150", sanitizeAmount("15a0g", maxLength = 6))
        assertEquals("12345", sanitizeAmount("1234567", maxLength = 5))
        assertEquals("", sanitizeAmount("-", maxLength = 5))
    }

    @Test
    fun formatDropsTrailingZeroOnlyForWholeNumbers() {
        assertEquals("2", formatAmount(2.0))
        assertEquals("1.5", formatAmount(1.5))
        assertEquals("150", formatAmount(150.0))
    }

    @Test
    fun entryLabelSplitsNameAndPortion() {
        assertEquals("Banana" to "2 × medium", splitEntryLabel("Banana (2 × medium)"))
        assertEquals("Rice, cooked" to "150g", splitEntryLabel("Rice, cooked (150g)"))
        assertEquals("Oats (rolled)" to "1 × cup", splitEntryLabel("Oats (rolled) (1 × cup)"))
        assertEquals("Protein shake" to null, splitEntryLabel("Protein shake"))
        assertEquals("Entry" to null, splitEntryLabel(null))
        assertEquals("Entry" to null, splitEntryLabel("  "))
    }

    @Test
    fun quantityStepperStepsByOneAndBottomsOutAtAHalf() {
        assertEquals(2.0, stepQuantity(1.0, up = true))
        assertEquals(1.0, stepQuantity(0.5, up = true))
        assertEquals(2.0, stepQuantity(1.5, up = true))
        assertEquals(1.0, stepQuantity(2.0, up = false))
        assertEquals(2.0, stepQuantity(2.5, up = false))
        assertEquals(0.5, stepQuantity(1.0, up = false))
        assertEquals(0.5, stepQuantity(0.5, up = false))
        assertEquals(2.0, stepQuantity(null, up = true))
    }
}
