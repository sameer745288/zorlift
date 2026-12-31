package io.github.sameer745288.zorlift.nutrition

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.PriceBook
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.NewFood
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock

data class NewFoodState(
    val draft: NewFoodDraft,
    val saveFailed: Boolean,
    val isDone: Boolean,
) {
    /** More than 100 g in 100 g. */
    val isImpossible: Boolean get() = !draft.nutrition.fitsIn100Grams

    /** What keeps the user from saving. Null when nothing does. */
    @get:StringRes
    val missing: Int?
        get() =
            when {
                draft.name.isBlank() -> R.string.new_food_needs_name
                draft.diet == null -> R.string.new_food_needs_diet
                isImpossible -> R.string.new_food_check_numbers
                else -> null
            }
}

/** What is on screen and not saved yet. It survives the app being closed by Android. */
data class NewFoodDraft(
    val name: String,
    val diet: Diet? = null,
    /** Of 100 g. */
    val nutrition: Nutrition = Nutrition(),
    /** For 100 g too. Null when the user did not say it. */
    val paise: Int? = null,
) : Serializable

@HiltViewModel(assistedFactory = NewFoodViewModel.Factory::class)
class NewFoodViewModel
    @AssistedInject
    constructor(
        @Assisted name: String,
        private val foods: FoodRepository,
        private val book: PriceBook,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val draft = saved.getStateFlow(DRAFT, NewFoodDraft(name.replaceFirstChar { it.titlecase() }))
        private val saveFailed = MutableStateFlow(false)
        private val isDone = MutableStateFlow(false)
        private var isSaving = false

        /** It is saved already, but its price is not. */
        private var createdId: String? = null

        val state: StateFlow<NewFoodState> =
            combine(draft, saveFailed, isDone, ::NewFoodState)
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5_000),
                    NewFoodState(draft.value, saveFailed = false, isDone = false),
                )

        fun rename(name: String) = edit { it.copy(name = name) }

        fun choose(diet: Diet) = edit { it.copy(diet = diet) }

        /** A null is a number that the packet does not say. */
        fun change(change: (Nutrition) -> Nutrition) = edit { it.copy(nutrition = change(it.nutrition)) }

        /** Nothing is free, so 0 is the same as no price. */
        fun changePrice(paise: Int?) =
            edit { it.copy(paise = paise?.coerceAtMost(FoodPrice.MOST_PAISE)?.takeIf { typed -> typed > 0 }) }

        fun save() {
            // The draft itself, because the screen can be a moment behind the last letter.
            val now = draft.value
            if (isSaving || isDone.value) return
            if (NewFoodState(now, saveFailed = false, isDone = false).missing != null) return
            val food = NewFood(now.name, now.diet ?: return, now.nutrition)
            isSaving = true
            viewModelScope.launch {
                val id = createdId ?: foods.create(food)
                createdId = id
                val isSaved = id != null && (now.paise == null || book.save(priceOf100Grams(id, now.paise)))
                isSaving = false
                saveFailed.value = !isSaved
                isDone.value = isSaved
            }
        }

        private fun priceOf100Grams(
            foodId: String,
            paise: Int,
        ) = FoodPrice(
            foodId = foodId,
            since = clock.localTime().toLocalDate(),
            paise = paise,
            unit = SaleUnit.WEIGHT,
            amount = 100,
            grams = 100,
        )

        private fun edit(change: (NewFoodDraft) -> NewFoodDraft) {
            saved[DRAFT] = change(draft.value)
        }

        @AssistedFactory
        interface Factory {
            fun create(name: String): NewFoodViewModel
        }

        private companion object {
            const val DRAFT = "draft"
        }
    }
