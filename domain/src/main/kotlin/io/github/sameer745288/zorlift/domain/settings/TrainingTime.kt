package io.github.sameer745288.zorlift.domain.settings

import java.io.Serializable

/** How much time there is for training. Null is what the user did not say. */
data class TrainingTime(
    val daysAWeek: Int? = null,
    /** For one workout. */
    val minutes: Int? = null,
) : Serializable {
    companion object {
        /** What the user can choose from. */
        val DaysAWeek = 2..6
        val Minutes = listOf(30, 45, 60, 75)
    }
}
