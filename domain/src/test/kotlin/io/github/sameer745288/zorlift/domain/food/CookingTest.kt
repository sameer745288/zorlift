package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class CookingTest {
    private val now = Instant.parse("2026-12-30T13:30:00Z")

    @Test
    fun `a timer is only at 0 when the time is up`() {
        val timer = StepTimer.Running(endsAt = now + Duration.ofSeconds(60))
        val left = listOf(0L, 1L, 1_000L, 59_999L, 60_000L, 90_000L).map { timer.secondsLeft(now.plusMillis(it)) }
        assertEquals(listOf(60, 60, 59, 1, 0, 0), left)
        assertEquals(42, StepTimer.Paused(42).secondsLeft(now))
    }

    @Test
    fun `cooking ends with the last step or when it is forgotten`() {
        val cooking = Cooking("dal", people = 2, step = 3, timers = emptyMap(), changedAt = now)
        assertTrue(cooking.goesOn(steps = 4, now + Duration.ofHours(11)))
        assertFalse(cooking.goesOn(steps = 4, now + Duration.ofHours(13)))
        assertFalse(cooking.goesOn(steps = 3, now))
    }
}
