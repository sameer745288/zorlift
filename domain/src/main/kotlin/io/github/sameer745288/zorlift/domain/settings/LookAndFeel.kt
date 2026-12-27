package io.github.sameer745288.zorlift.domain.settings

enum class Look { LIGHT, DARK, MATCH_PHONE }

data class LookAndFeel(
    val look: Look = Look.MATCH_PHONE,
    val vibratesAfterRest: Boolean = true,
    /** Only during a workout, when the phone lies on the floor. */
    val largerNumbers: Boolean = false,
)
