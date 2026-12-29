package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Nutrition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock

data class LoggedFoodState(
    /** As it is saved. */
    val logged: LoggedFood,
    val variant: FoodVariant?,
    val grams: Int,
    val meal: Meal,
    val nutrition: Nutrition,
    val saveFailed: Boolean,
)

/** What is on screen and not saved yet. It survives the app being closed by Android. */
data class LoggedFoodDraft(
    val variantId: String?,
    val grams: Int,
    val meal: Meal,
) : Serializable

/** Corrects or deletes something that was eaten today. */
@HiltViewModel(assistedFactory = LoggedFoodViewModel.Factory::class)
class LoggedFoodViewModel
    @AssistedInject
    constructor(
        @Assisted private val entryId: String,
        private val diary: FoodDiaryRepository,
        private val foods: FoodRepository,
        private val log: FoodLog,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val logged = MutableStateFlow<LoggedFood?>(null)
        private val draft = saved.getStateFlow<LoggedFoodDraft?>(DRAFT, null)
        private val saveFailed = MutableStateFlow(false)
        private val mutableIsDone = MutableStateFlow(false)
        private var isSaving = false

        /** Null until everything has been read. */
        val state: StateFlow<LoggedFoodState?> =
            combine(logged, draft, saveFailed) { logged, draft, saveFailed ->
                if (logged == null || draft == null) return@combine null
                val entry = logged.corrected(draft)
                LoggedFoodState(
                    logged = logged,
                    variant = logged.food?.variants?.find { it.id == entry.variantId },
                    grams = entry.grams,
                    meal = entry.meal,
                    nutrition = entry.nutrition,
                    saveFailed = saveFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        /** Also when there is nothing to correct, for example because midnight has passed. */
        val isDone: StateFlow<Boolean> = mutableIsDone

        init {
            viewModelScope.launch {
                val (_, entries) = diary.today(clock).first()
                val entry = entries.find { it.id == entryId }
                if (entry == null) {
                    mutableIsDone.value = true
                    return@launch
                }
                val list = foods.all.catch { emit(emptyList()) }.first()
                if (draft.value == null) saved[DRAFT] = LoggedFoodDraft(entry.variantId, entry.grams, entry.meal)
                logged.value = LoggedFood(entry, list.withVariant(entry.variantId))
            }
        }

        /** The scale showed the same, so the amount stays. */
        fun choose(variant: FoodVariant) = edit { it.copy(variantId = variant.id) }

        fun change(grams: Int) = edit { it.copy(grams = grams.coerceIn(0, MOST_GRAMS)) }

        fun choose(meal: Meal) = edit { it.copy(meal = meal) }

        private fun edit(change: (LoggedFoodDraft) -> LoggedFoodDraft) {
            saved[DRAFT] = change(draft.value ?: return)
        }

        fun save() {
            val now = draft.value?.takeIf { it.grams > 0 } ?: return
            finish { log.correct(it.corrected(now)) }
        }

        fun delete() = finish { log.delete(it.entry) }

        private fun finish(change: suspend (LoggedFood) -> Boolean) {
            val now = logged.value ?: return
            if (isSaving || mutableIsDone.value) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = change(now)
                isSaving = false
                saveFailed.value = !isSaved
                mutableIsDone.value = isSaved
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(entryId: String): LoggedFoodViewModel
        }

        private companion object {
            const val DRAFT = "draft"
        }
    }

/** Another meal keeps the numbers. Another amount works them out again. */
private fun LoggedFood.corrected(draft: LoggedFoodDraft): FoodEntry {
    val moved = entry.copy(meal = draft.meal)
    if (draft.variantId == entry.variantId && draft.grams == entry.grams) return moved
    val variant = food?.variants?.find { it.id == draft.variantId } ?: return moved
    return moved.copy(variantId = variant.id, grams = draft.grams, nutrition = variant.nutrition.of(draft.grams))
}
