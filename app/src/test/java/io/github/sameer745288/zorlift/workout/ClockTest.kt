package io.github.sameer745288.zorlift.workout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClockTest {
    @Test
    fun `a time can be typed with or without the colon`() {
        assertEquals(90, parseClock("1:30"))
        assertEquals(90, parseClock("130"))
        assertEquals(90, parseClock("90"))
        assertEquals(45, parseClock(" 45 "))
    }

    @Test
    fun `anything else is ignored`() {
        listOf("", ":", "abc", "-5", "12345").forEach { assertNull(it, parseClock(it)) }
    }
}
