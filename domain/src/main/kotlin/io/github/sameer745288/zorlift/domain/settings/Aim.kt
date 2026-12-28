package io.github.sameer745288.zorlift.domain.settings

import java.io.Serializable

/** Both are stored by name. */
enum class Goal { BUILD_MUSCLE, GET_STRONGER, LOSE_FAT, STAY_ACTIVE }

enum class Experience { NEW, UNDER_A_YEAR, ONE_TO_THREE_YEARS, LONGER }

/** What the user trains for. Null is what they did not say. */
data class Aim(
    val goal: Goal? = null,
    val experience: Experience? = null,
) : Serializable
