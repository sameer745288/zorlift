package io.github.sameer745288.zorlift.domain.training

/** The heaviest working set, or the longest one. Null when more weight can mean less work, as with an assisted dip. */
fun LiveExercise.best(): LoggedSet? {
    if (usesWeight && !needsWeight) return null
    return logged
        .filter { it.type == SetType.WORKING }
        .maxWithOrNull(compareBy({ it.weightGrams ?: 0 }, { it.seconds ?: 0 }, { it.reps ?: 0 }))
}
