package io.github.sameer745288.zorlift.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class UnitsTest {
    @Test
    fun `every pound comes back as it was typed`() {
        for (pounds in 0..1_500) {
            val grams = WeightUnit.POUNDS.grams(BigDecimal(pounds))
            assertEquals("$pounds lb", pounds * 100, WeightUnit.POUNDS.hundredths(grams))
        }
    }

    @Test
    fun `every tenth of an inch comes back as it was typed`() {
        for (tenths in 0..1_000) {
            val inches = BigDecimal.valueOf(tenths.toLong(), 1)
            assertEquals(inches, LengthUnit.INCHES.numberOf(LengthUnit.INCHES.millimetres(inches)))
        }
    }

    @Test
    fun `many small steps do not drift`() {
        var grams = WeightUnit.POUNDS.barGrams
        repeat(50) { grams = WeightUnit.POUNDS.add(WeightUnit.POUNDS.step, grams) }
        assertEquals(295_00, WeightUnit.POUNDS.hundredths(grams))
        repeat(50) { grams = WeightUnit.POUNDS.add(-WeightUnit.POUNDS.step, grams) }
        assertEquals(WeightUnit.POUNDS.barGrams, grams)

        var millimetres = LengthUnit.INCHES.millimetres(BigDecimal(30))
        repeat(50) { millimetres = LengthUnit.INCHES.add(LengthUnit.INCHES.step, millimetres) }
        assertEquals(BigDecimal("40.0"), LengthUnit.INCHES.numberOf(millimetres))
    }

    @Test
    fun `kilograms and centimetres stay exact`() {
        assertEquals(72_500, WeightUnit.KILOGRAMS.grams(BigDecimal("72.5")))
        assertEquals(75_000, WeightUnit.KILOGRAMS.add(WeightUnit.KILOGRAMS.step, 72_500))
        assertEquals(815, LengthUnit.CENTIMETRES.add(LengthUnit.CENTIMETRES.step, 810))
    }

    @Test
    fun `a whole workout can be shown in pounds`() {
        assertEquals(BigDecimal(14_088), WeightUnit.POUNDS.numberOf(6_390_000, decimals = 0))
    }
}
