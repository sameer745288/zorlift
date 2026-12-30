package io.github.sameer745288.zorlift.domain.food

import java.time.Instant
import java.time.LocalDate

/** Water that the user drank at one time. */
data class Drink(
    val id: String,
    /** The date the user saw. */
    val date: LocalDate,
    val drunkAt: Instant,
    val millilitres: Int,
)
