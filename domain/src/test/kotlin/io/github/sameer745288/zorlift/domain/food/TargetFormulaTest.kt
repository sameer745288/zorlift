package io.github.sameer745288.zorlift.domain.food

import io.github.sameer745288.zorlift.domain.settings.Goal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TargetFormulaTest {
    @Test
    fun `building muscle, with every step`() {
        val result = Man.workOut()
        assertEquals(1_690, result.kcalAtRest)
        assertEquals(148, result.dayHundredths)
        assertEquals(2_500, result.kcalNeeded)
        assertEquals(2_750, result.kcalForGoal)
        assertEquals(16, result.proteinTenths)
        assertNull(result.proteinWeightGrams)
        assertEquals(DailyTargets(2_750, proteinGrams = 115, fatGrams = 75, waterMillilitres = 2_000), result.targets)
        assertEquals(405, result.targets.carbsGrams)
    }

    @Test
    fun `a small person never gets less than the lowest`() {
        val woman = TargetInput(44_000, 1_480, 50, Formula.WOMAN, UsualDay.SITTING, 0, Goal.LOSE_FAT)
        val result = woman.workOut()
        assertEquals(1_350, result.kcalNeeded)
        assertEquals(1_150, result.kcalForGoal)
        assertEquals(DailyTargets(1_200, proteinGrams = 70, fatGrams = 35, waterMillilitres = 2_000), result.targets)
        assertEquals(150, result.targets.carbsGrams)
        assertEquals(
            1_500,
            woman
                .copy(formula = Formula.MAN)
                .workOut()
                .targets.kcal,
        )
    }

    @Test
    fun `no cut for someone who is already light`() {
        val woman = TargetInput(50_000, 1_720, 22, Formula.WOMAN, UsualDay.SITTING, 3, Goal.LOSE_FAT)
        val result = woman.workOut()
        assertTrue(result.isAlreadyLight)
        assertEquals(DailyTargets(1_900, proteinGrams = 80, fatGrams = 55, waterMillilitres = 2_000), result.targets)
        assertEquals(270, result.targets.carbsGrams)

        // A BMI of 18.5 at this height is 54.73 kg.
        assertTrue(woman.copy(weightGrams = 54_700).workOut().isAlreadyLight)
        assertFalse(woman.copy(weightGrams = 54_800).workOut().isAlreadyLight)
        assertFalse("Only a cut is in question", woman.copy(goal = Goal.BUILD_MUSCLE).workOut().isAlreadyLight)
    }

    @Test
    fun `a cut is never more than 500 kcal, and extra weight adds no protein`() {
        val result = TargetInput(130_000, 1_900, 30, Formula.MAN, UsualDay.HEAVY_WORK, 5, Goal.LOSE_FAT).workOut()
        assertEquals(4_450, result.kcalNeeded)
        assertEquals(3_950, result.targets.kcal)
        assertEquals(108_300, result.proteinWeightGrams)
        assertEquals(175, result.targets.proteinGrams)
    }

    @Test
    fun `without a goal the weight stays, and without a formula it is the middle`() {
        val result = TargetInput(70_000, 1_700, 30, Formula.MIDDLE, UsualDay.ON_FEET, 2, goal = null).workOut()
        assertEquals(result.kcalNeeded, result.targets.kcal)
        assertEquals(DailyTargets(2_500, proteinGrams = 100, fatGrams = 70, waterMillilitres = 2_000), result.targets)
        assertEquals(
            result.targets,
            Man.copy(70_000, 1_700, 30, Formula.MIDDLE, UsualDay.ON_FEET, 2, Goal.STAY_ACTIVE).workOut().targets,
        )
    }

    @Test
    fun `an age goes up a year after the answer, and not on new year`() {
        val age = Age(17, on = LocalDate.of(2026, 12, 29))
        assertEquals(17, age.yearsOn(LocalDate.of(2027, 1, 1)))
        assertEquals(17, age.yearsOn(LocalDate.of(2027, 12, 28)))
        assertEquals(18, age.yearsOn(LocalDate.of(2027, 12, 29)))
        assertEquals("After a wrong clock", 17, age.yearsOn(LocalDate.of(2020, 1, 1)))
    }

    private companion object {
        val Man = TargetInput(71_400, 1_750, 25, Formula.MAN, UsualDay.SITTING, 4, Goal.BUILD_MUSCLE)
    }
}
