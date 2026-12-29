package io.github.sameer745288.zorlift.domain.food

import java.time.Duration
import java.time.Instant

sealed interface StepTimer {
    data class Running(
        val endsAt: Instant,
    ) : StepTimer

    data class Paused(
        val secondsLeft: Int,
    ) : StepTimer

    /** Started seconds count as whole ones, so that 0 always means that the time is up. */
    fun secondsLeft(now: Instant): Int =
        when (this) {
            is Running -> ((Duration.between(now, endsAt).toMillis() + 999) / 1_000).coerceAtLeast(0).toInt()
            is Paused -> secondsLeft
        }
}

/** What is on the stove. It goes on while the app is closed. */
data class Cooking(
    val recipeId: String,
    val people: Int,
    /** The one on screen, counted from 0. After the last one it is the number of steps. */
    val step: Int,
    /** By step. The beans can cook on while the rice is rinsed. */
    val timers: Map<Int, StepTimer>,
    val changedAt: Instant,
) {
    /** Whether there is still something to do, unless the user has forgotten about it. */
    fun goesOn(
        steps: Int,
        now: Instant,
    ): Boolean = step < steps && now < changedAt + LongestBreak

    private companion object {
        val LongestBreak: Duration = Duration.ofHours(12)
    }
}
