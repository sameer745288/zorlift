package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Eaten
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
import kotlin.math.roundToInt

data class LoggedFoodState(
    /** As it is saved. */
    val logged: LoggedFood,
    /** With what is on screen and not saved yet. */
    val corrected: LoggedFood,
    val saveFailed: Boolean,
) {
    val canSave: Boolean
        get() =
            when (val eaten = corrected.entry.eaten) {
                is Eaten.OfFood -> eaten.grams > 0
                is Eaten.OfRecipe -> true
            }
}

/** What is on screen and not saved yet. It survives the app being closed by Android. */
data class LoggedFoodDraft(
    val variantId: String?,
    /** The grams of a food, or the half servings of a recipe. */
    val amount: Int,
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
                LoggedFoodState(logged, logged.copy(entry = logged.corrected(draft)), saveFailed)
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
                if (draft.value == null) {
                    val amount =
                        when (val eaten = entry.eaten) {
                            is Eaten.OfFood -> eaten.grams
                            is Eaten.OfRecipe -> eaten.halfServings
                        }
                    saved[DRAFT] = LoggedFoodDraft(entry.variantId, amount, entry.meal)
                }
                logged.value = LoggedFood(entry, list.withVariant(entry.variantId))
            }
        }

        /** The scale showed the same, so the amount stays. */
        fun choose(variant: FoodVariant) = edit { it.copy(variantId = variant.id) }

        fun change(grams: Int) = edit { it.copy(amount = grams.coerceIn(0, MOST_GRAMS)) }

        fun changeServings(halves: Int) = edit { it.copy(amount = halves.coerceIn(1, MOST_HALF_SERVINGS)) }

        fun choose(meal: Meal) = edit { it.copy(meal = meal) }

        private fun edit(change: (LoggedFoodDraft) -> LoggedFoodDraft) {
            saved[DRAFT] = change(draft.value ?: return)
        }

        fun save() {
            val now = draft.value?.takeIf { it.amount > 0 } ?: return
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

internal const val MOST_HALF_SERVINGS = 20

/** Another meal keeps the numbers. Another amount works them out again. */
private fun LoggedFood.corrected(draft: LoggedFoodDraft): FoodEntry {
    val moved = entry.copy(meal = draft.meal)
    return when (val eaten = entry.eaten) {
        is Eaten.OfFood -> {
            if (draft.variantId == eaten.variantId && draft.amount == eaten.grams) return moved
            val variant = food?.variants?.find { it.id == draft.variantId } ?: return moved
            val nutrition = variant.nutrition.of(draft.amount)
            moved.copy(
                eaten = Eaten.OfFood(variant.id, draft.amount),
                nutrition = nutrition,
                paise =
                    if (variant.id == eaten.variantId) {
                        entry.paise?.scaled(draft.amount, eaten.grams)
                    } else {
                        // Cooked food costs what it was made of, and that has the same energy.
                        entry.paise?.scaled(nutrition.kcalTenths, entry.nutrition.kcalTenths)
                    },
            )
        }

        // The recipe may have changed since, so this starts from what was in it then.
        is Eaten.OfRecipe -> {
            moved.copy(
                eaten = eaten.copy(halfServings = draft.amount),
                nutrition = entry.nutrition.parts(draft.amount, of = eaten.halfServings),
                paise = entry.paise?.scaled(draft.amount, eaten.halfServings),
            )
        }
    }
}

/** Keeps the prices of the day on which it was eaten. */
private fun Int.scaled(
    to: Int?,
    from: Int?,
): Int? = if (to == null || from == null || from == 0) null else (toDouble() * to / from).roundToInt()
