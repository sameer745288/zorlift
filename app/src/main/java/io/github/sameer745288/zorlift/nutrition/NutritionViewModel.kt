package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.total
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class NutritionState(
    val total: FoodTotal,
    /** The latest comes first. */
    val meals: List<EatenMeal>,
    /** What can still be taken back. */
    val added: Added?,
    val undoFailed: Boolean,
)

data class EatenMeal(
    val meal: Meal,
    val names: List<String>,
    val total: FoodTotal,
)

@HiltViewModel
class NutritionViewModel
    @Inject
    constructor(
        diary: FoodDiaryRepository,
        private val log: FoodLog,
        private val clock: Clock,
    ) : ViewModel() {
        private val undoFailed = MutableStateFlow(false)

        /** Looks at the clock each time that the screen comes back, because it may be another day. */
        private val eaten =
            flow {
                val today = clock.localTime().toLocalDate()
                emitAll(diary.since(today).map { entries -> entries.filter { it.date == today } })
            }

        /** Null until everything has been read. */
        val state: StateFlow<NutritionState?> =
            combine(
                eaten,
                log.added,
                undoFailed,
            ) { entries, added, undoFailed ->
                NutritionState(
                    total = entries.total(),
                    meals =
                        entries
                            .groupBy { it.meal }
                            .map { (meal, eaten) -> EatenMeal(meal, eaten.map { it.name }.distinct(), eaten.total()) }
                            .sortedByDescending { it.meal },
                    added = added,
                    undoFailed = undoFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun undo() {
            viewModelScope.launch { undoFailed.value = !log.undo() }
        }

        fun forgetAdded() = log.forget()
    }
