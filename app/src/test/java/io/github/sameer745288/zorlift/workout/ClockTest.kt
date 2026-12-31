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
    fun `a countdown is read out in steps`() {
        assertEquals(90, steadyTimeLeft(90))
        assertEquals(90, steadyTimeLeft(81))
        assertEquals(10, steadyTimeLeft(1))
        assertEquals(0, steadyTimeLeft(0))
        assertEquals(300, steadyTimeLeft(300))
        assertEquals(360, steadyTimeLeft(301))
    }

    @Test
    fun `anything else is ignored`() {
        listOf("", ":", "abc", "-5", "12345").forEach { assertNull(it, parseClock(it)) }
    }
}
