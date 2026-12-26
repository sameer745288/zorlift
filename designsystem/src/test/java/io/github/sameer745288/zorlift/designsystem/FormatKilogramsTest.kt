package io.github.sameer745288.zorlift.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatKilogramsTest {
    @Test
    fun `leaves out decimals that say nothing`() {
        assertEquals("0", formatKilograms(0))
        assertEquals("20", formatKilograms(20_000))
        assertEquals("72.5", formatKilograms(72_500))
        assertEquals("1.25", formatKilograms(1_250))
    }

    @Test
    fun `rounds to two decimals`() {
        assertEquals("71.44", formatKilograms(71_435))
    }
}
