package io.github.sameer745288.zorlift.nutrition

import dagger.hilt.android.scopes.ActivityRetainedScoped
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

/** What was just added. */
data class Added(
    val ids: List<String>,
    val meal: Meal,
    /** Null when it is the whole meal of yesterday. */
    val name: String?,
)

/** Adds food to today. The screen that adds is gone by the time that the user can take it back. */
@ActivityRetainedScoped
class FoodLog
    @Inject
    constructor(
        private val diary: FoodDiaryRepository,
        private val clock: Clock,
    ) {
        private val mutableAdded = MutableStateFlow<Added?>(null)

        /** What can still be taken back. */
        val added: StateFlow<Added?> = mutableAdded.asStateFlow()

        /** Returns false when nothing was saved. */
        suspend fun add(
            food: Food,
            variant: FoodVariant,
            grams: Int,
            meal: Meal,
        ): Boolean {
            val now = clock.localTime()
            val entry =
                FoodEntry(
                    id = UUID.randomUUID().toString(),
                    date = now.toLocalDate(),
                    eatenAt = clock.instant(),
                    meal = meal,
                    name = food.name,
                    variantId = variant.id,
                    grams = grams,
                    nutrition = variant.nutrition.of(grams),
                )
            return save(listOf(entry), meal, food.name)
        }

        /** Eats the same again. Returns false when nothing was saved. */
        suspend fun copyToToday(
            entries: List<FoodEntry>,
            meal: Meal,
        ): Boolean {
            val today = clock.localTime().toLocalDate()
            val copies =
                entries.mapIndexed { index, entry ->
                    entry.copy(
                        id = UUID.randomUUID().toString(),
                        date = today,
                        // Keeps them in order.
                        eatenAt = clock.instant().plusMillis(index.toLong()),
                    )
                }
            return save(copies, meal, name = null)
        }

        /** Returns false when it is still there. */
        suspend fun undo(): Boolean {
            val ids = mutableAdded.value?.ids ?: return true
            return diary.delete(ids).also { if (it) mutableAdded.value = null }
        }

        fun forget() {
            mutableAdded.value = null
        }

        private suspend fun save(
            entries: List<FoodEntry>,
            meal: Meal,
            name: String?,
        ): Boolean =
            diary.save(entries).also {
                if (it) mutableAdded.value = Added(entries.map { entry -> entry.id }, meal, name)
            }
    }
