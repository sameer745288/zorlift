package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.UsualFood
import io.github.sameer745288.zorlift.domain.food.usualFoods
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock

data class FoodAmountState(
    val food: Food,
    /** Null until the user says whether it was weighed raw or cooked. */
    val variant: FoodVariant?,
    val grams: Int,
    val saveFailed: Boolean,
    val isDone: Boolean,
) {
    val nutrition: Nutrition? get() = variant?.nutrition?.of(grams)
    val canSave: Boolean get() = variant != null && grams > 0
}

/** What is on screen and not saved yet. It survives the app being closed by Android. */
data class AmountDraft(
    val variantId: String?,
    val grams: Int,
) : Serializable

@HiltViewModel(assistedFactory = FoodAmountViewModel.Factory::class)
class FoodAmountViewModel
    @AssistedInject
    constructor(
        @Assisted foodId: String,
        @Assisted private val meal: Meal,
        foods: FoodRepository,
        diary: FoodDiaryRepository,
        private val log: FoodLog,
        clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val food = MutableStateFlow<Food?>(null)
        private var usual = emptyList<UsualFood>()
        private val draft = saved.getStateFlow<AmountDraft?>(DRAFT, null)
        private val saveFailed = MutableStateFlow(false)
        private val isDone = MutableStateFlow(false)
        private var isSaving = false

        /** Null until everything has been read. */
        val state: StateFlow<FoodAmountState?> =
            combine(food, draft, saveFailed, isDone) { food, draft, failed, done ->
                if (food == null || draft == null) return@combine null
                FoodAmountState(food, food.variants.find { it.id == draft.variantId }, draft.grams, failed, done)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            viewModelScope.launch {
                val found = foods.all.first().find { it.id == foodId } ?: return@launch
                val since = clock.localTime().toLocalDate().minusDays(USUAL_DAYS)
                val ids = found.variants.map { it.id }
                val entries = diary.since(since).first().filter { it.variantId in ids }
                usual = entries.usualFoods()
                // Raw or cooked is what makes the biggest mistakes, so the first time nothing is chosen.
                val last = entries.lastOrNull()?.variantId ?: ids.singleOrNull()
                if (draft.value == null) saved[DRAFT] = draft(found.variants.find { it.id == last })
                food.value = found
            }
        }

        private fun draft(variant: FoodVariant?) =
            AmountDraft(
                variantId = variant?.id,
                grams = usual.find { it.variantId == variant?.id }?.grams ?: variant?.usualGrams ?: 0,
            )

        /** Raw and cooked have an amount of their own. */
        fun choose(variant: FoodVariant) {
            if (variant.id != draft.value?.variantId) saved[DRAFT] = draft(variant)
        }

        fun change(grams: Int) {
            val now = draft.value ?: return
            if (now.variantId != null) saved[DRAFT] = now.copy(grams = grams.coerceIn(0, MOST_GRAMS))
        }

        /** Smaller steps for smaller amounts, such as a spoon of ghee. */
        fun step(up: Boolean) {
            val grams = draft.value?.grams ?: return
            val from = if (up) grams else grams - 1
            val step =
                when {
                    from < 20 -> 1
                    from < 50 -> 5
                    else -> 10
                }
            change(if (up) (grams / step + 1) * step else from / step * step)
        }

        fun add() {
            // The draft itself, because the screen can be a moment behind the last change.
            val amount = draft.value?.takeIf { it.grams > 0 && !isSaving && !isDone.value } ?: return
            val food = food.value ?: return
            val variant = food.variants.find { it.id == amount.variantId } ?: return
            isSaving = true
            viewModelScope.launch {
                val isSaved = log.add(food, variant, amount.grams, meal)
                isSaving = false
                saveFailed.value = !isSaved
                isDone.value = isSaved
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(
                foodId: String,
                meal: Meal,
            ): FoodAmountViewModel
        }

        private companion object {
            const val DRAFT = "draft"
            const val MOST_GRAMS = 5_000
        }
    }
