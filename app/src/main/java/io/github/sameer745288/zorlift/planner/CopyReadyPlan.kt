package io.github.sameer745288.zorlift.planner

import io.github.sameer745288.zorlift.domain.planning.PlanCopy
import io.github.sameer745288.zorlift.domain.planning.ReadyPlanRepository
import io.github.sameer745288.zorlift.domain.planning.copied
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Makes the user's own version of a ready plan, for the time that they have. It is not saved yet. */
class CopyReadyPlan
    @Inject
    constructor(
        private val readyPlans: ReadyPlanRepository,
        private val routines: RoutineRepository,
        private val settings: SettingsRepository,
    ) {
        /** Null when there is no such plan. */
        suspend operator fun invoke(id: String): PlanCopy? =
            readyPlans
                .all()
                .firstOrNull { it.id == id }
                ?.within(settings.trainingTime.first().minutes)
                ?.copied(taken = routines.all.first().map { it.name })
    }

/** What a plan can be made of: the routines of a copy first, and then the others. A saved version is newer. */
internal fun <T> List<T>.after(
    copies: List<T>,
    id: (T) -> String,
): List<T> {
    val saved = associateBy(id)
    val copied = copies.map(id).toSet()
    return copies.map { saved[id(it)] ?: it } + filter { id(it) !in copied }
}
