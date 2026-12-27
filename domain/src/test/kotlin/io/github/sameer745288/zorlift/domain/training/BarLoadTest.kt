package io.github.sameer745288.zorlift.domain.training

import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BarLoadTest {
    @Test
    fun `72_5 kg on a 20 kg bar is 25 and 1_25 on each side`() {
        assertEquals(BarLoad(listOf(25_00, 1_25), leftover = 0), loadBar(72_500))
    }

    @Test
    fun `the bar alone needs no plates`() {
        assertEquals(BarLoad(emptyList(), leftover = 0), loadBar(20_000))
        assertEquals(BarLoad(emptyList(), leftover = 0), loadBar(WeightUnit.POUNDS.barGrams, WeightUnit.POUNDS))
    }

    @Test
    fun `a heavy plate can be used more than once`() {
        assertEquals(BarLoad(listOf(25_00, 25_00, 10_00), leftover = 0), loadBar(140_000))
    }

    @Test
    fun `weight the plates cannot make is reported for the whole bar`() {
        assertEquals(BarLoad(listOf(25_00, 1_25), leftover = 50), loadBar(73_000))
    }

    @Test
    fun `the smallest weight on the screen is not lost`() {
        assertEquals(BarLoad(emptyList(), leftover = 1), loadBar(20_010))
    }

    @Test
    fun `less than the bar cannot be loaded`() {
        assertNull(loadBar(17_500))
        assertNull(loadBar(20_000, WeightUnit.POUNDS))
    }

    @Test
    fun `135 pounds is one plate of 45 on each side`() {
        val grams = WeightUnit.POUNDS.grams(135_00)
        assertEquals(BarLoad(listOf(45_00), leftover = 0), loadBar(grams, WeightUnit.POUNDS))
    }

    @Test
    fun `kilograms on plates in pounds say what is left`() {
        assertEquals(BarLoad(listOf(35_00, 5_00, 2_50), leftover = 2_28), loadBar(60_000, WeightUnit.POUNDS))
    }

    @Test
    fun `every step from the empty bar up can be made exactly`() {
        WeightUnit.entries.forEach { unit ->
            for (total in unit.bar..unit.bar + 100 * unit.step step unit.step) {
                val load = checkNotNull(loadBar(unit.grams(total), unit))
                assertEquals("$total $unit", 0, load.leftover)
                assertEquals("$total $unit", total, unit.bar + 2 * load.platesPerSide.sum())
            }
        }
    }
}
