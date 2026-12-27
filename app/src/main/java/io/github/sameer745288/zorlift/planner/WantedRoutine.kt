package io.github.sameer745288.zorlift.planner

import java.io.Serializable
import java.time.DayOfWeek

/** A day that gets the routine the user is making right now. */
internal data class WantedRoutine(
    val day: DayOfWeek,
    /** The routines there were before. */
    val known: Set<String>,
) : Serializable {
    fun madeIn(ids: List<String>): String? = ids.firstOrNull { it !in known }
}
