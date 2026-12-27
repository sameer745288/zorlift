package io.github.sameer745288.zorlift

import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class UnitTextTest {
    @Test
    fun `leaves out decimals that say nothing`() {
        val written = { grams: Long -> WeightUnit.KILOGRAMS.numberOf(grams, decimals = 2).short() }
        assertEquals("0", written(0))
        assertEquals("20", written(20_000))
        assertEquals("72.5", written(72_500))
        assertEquals("1.25", written(1_250))
        assertEquals("71.44", written(71_435))
    }

    @Test
    fun `reads a point and a comma`() {
        assertEquals(BigDecimal("72.5"), parseNumber("72.5"))
        assertEquals(BigDecimal("72.5"), parseNumber(" 72,5 "))
        assertEquals(BigDecimal("100"), parseNumber("100"))
    }

    @Test
    fun `ignores what is not a number`() {
        listOf("", ".", "-5", "abc", "99999999999999", "1e9").forEach { assertNull(it, parseNumber(it)) }
    }
}
