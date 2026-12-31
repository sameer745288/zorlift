package io.github.sameer745288.zorlift.meals

import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.nutrition.localTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.LocalDate

data class PlanNow(
    val today: LocalDate,
    /** From today on. */
    val planned: List<PlannedMeal>,
    /** What was eaten today. */
    val entries: List<FoodEntry>,
)

/** Looks at the clock each time that a screen comes back, because it may be another day. */
internal fun MealPlanRepository.now(
    diary: FoodDiaryRepository,
    clock: Clock,
): Flow<PlanNow> =
    flow {
        val today = clock.localTime().toLocalDate()
        emitAll(
            combine(since(today), diary.since(today)) { planned, entries ->
                PlanNow(today, planned, entries.filter { it.date == today })
            },
        )
    }
