package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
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
    /** Null when there are none. */
    val targets: DailyTargets?,
    val total: FoodTotal,
    /** The latest comes first. */
    val meals: List<EatenMeal>,
    /** Not to someone who is too young for them. */
    val offersTargets: Boolean,
    val undoable: FoodChange?,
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
        targets: TargetRepository,
        settings: SettingsRepository,
        private val log: FoodLog,
        clock: Clock,
    ) : ViewModel() {
        private val undoFailed = MutableStateFlow(false)

        /** Null until everything has been read. */
        val state: StateFlow<NutritionState?> =
            combine(
                diary.today(clock),
                targets.all,
                settings.bodyAnswers,
                log.undoable,
                undoFailed,
            ) { (today, entries), targets, answers, undoable, undoFailed ->
                val now = targets.on(today)
                val age = answers.age?.yearsOn(today)
                NutritionState(
                    targets = now,
                    total = entries.total(),
                    meals =
                        entries
                            .groupBy { it.meal }
                            .map { (meal, eaten) -> EatenMeal(meal, eaten.map { it.name }.distinct(), eaten.total()) }
                            .sortedByDescending { it.meal },
                    offersTargets = now == null && (age == null || age >= DailyTargets.LOWEST_AGE),
                    undoable = undoable,
                    undoFailed = undoFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun undo() {
            viewModelScope.launch { undoFailed.value = !log.undo() }
        }

        fun forgetUndo() = log.forget()
    }
