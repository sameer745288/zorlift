package io.github.sameer745288.zorlift.workout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseKilogramsTest {
    @Test
    fun `reads a point and a comma`() {
        assertEquals(72_500, parseKilograms("72.5"))
        assertEquals(72_500, parseKilograms(" 72,5 "))
        assertEquals(100_000, parseKilograms("100"))
        assertEquals(1_250, parseKilograms("1.25"))
    }

    @Test
    fun `ignores what is not a weight`() {
        listOf("", ".", "-5", "abc", "99999999999999", "1e9").forEach { assertNull(it, parseKilograms(it)) }
    }
}
