package io.github.sameer745288.zorlift.budget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodPortion
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.domain.food.gramsOf
import io.github.sameer745288.zorlift.domain.food.saleUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.LocalDate

data class PriceState(
    val today: LocalDate,
    val food: Food,
    val draft: PriceDraft,
    /** What counts until now. */
    val before: FoodPrice?,
    /** Null as long as something is missing. */
    val price: FoodPrice?,
    val example: PriceExample?,
    /** The food to go on with, when this one had no price yet. */
    val next: Food?,
    val isRemoved: Boolean,
    val saveFailed: Boolean,
) {
    val unit: SaleUnit get() = food.saleUnit

    val isChanged: Boolean
        get() = price != null && (price.paise != before?.paise || price.amount != before.amount)
}

/** What a usual amount of it costs then. */
data class PriceExample(
    val portion: FoodPortion,
    val variant: FoodVariant,
    val paise: Int,
)

/** What is on screen and not saved yet. It survives the app being closed by Android. */
data class PriceDraft(
    val paise: Int? = null,
    /** In the unit in which the food is sold. */
    val amount: Int? = null,
    /** The user types the amount. */
    val isOther: Boolean = false,
) : Serializable

/** The price is saved. */
data class PriceSaved(
    /** Null when the user is done. */
    val nextFoodId: String?,
)

@HiltViewModel(assistedFactory = PriceViewModel.Factory::class)
class PriceViewModel
    @AssistedInject
    constructor(
        @Assisted private val foodId: String,
        source: BudgetSource,
        private val book: PriceBook,
        private val savedState: SavedStateHandle,
        work: CoroutineDispatcher,
    ) : ViewModel() {
        private val draft = savedState.getStateFlow<PriceDraft?>(DRAFT, null)
        private val removed = MutableStateFlow<List<FoodPrice>?>(null)
        private val saveFailed = MutableStateFlow(false)
        private val mutableSaved = MutableStateFlow<PriceSaved?>(null)
        private var isSaving = false

        val saved: StateFlow<PriceSaved?> = mutableSaved.asStateFlow()

        /** Null until everything has been read. */
        val state: StateFlow<PriceState?> =
            combine(source.now, draft, removed, saveFailed) { now, draft, removed, saveFailed ->
                val food = now.foods.find { it.id == foodId } ?: return@combine null
                if (draft == null) return@combine null
                val before = now.prices.priceOf(foodId)
                val price = draft.toPrice(food, now.today)
                val after = price?.let(now::with)
                PriceState(
                    today = now.today,
                    food = food,
                    draft = draft,
                    before = before,
                    price = price,
                    example = after?.let { food.example(it) },
                    next =
                        (after ?: now)
                            .takeIf { before == null }
                            ?.toEnter
                            ?.missing
                            ?.firstOrNull { it.id != foodId },
                    isRemoved = removed != null,
                    saveFailed = saveFailed,
                )
            }.flowOn(work)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            if (draft.value == null) {
                viewModelScope.launch {
                    val now = source.now.first()
                    savedState[DRAFT] = now.prices.priceOf(foodId).toDraft()
                }
            }
        }

        /** Null when there is no number. */
        fun changePaid(paise: Int?) = edit { it.copy(paise = paise) }

        fun choose(amount: Int) = edit { it.copy(amount = amount, isOther = false) }

        /** Starts empty, because the amount is none of those to choose from. */
        fun chooseOther() = edit { if (it.isOther) it else it.copy(amount = null, isOther = true) }

        fun typeAmount(amount: Int?) = edit { if (it.isOther) it.copy(amount = amount) else it }

        fun save(goesOn: Boolean) {
            val now = state.value ?: return
            // The draft itself, because the screen can be a moment behind the last number.
            val price = draft.value?.toPrice(now.food, now.today) ?: return
            val end = PriceSaved(now.next?.id?.takeIf { goesOn })
            if (price.paise == now.before?.paise && price.amount == now.before.amount) {
                mutableSaved.value = end
                return
            }
            change {
                val isSaved = book.save(price)
                if (isSaved) mutableSaved.value = end
                isSaved
            }
        }

        /** The page stays, so that it can be taken back there. */
        fun remove() =
            change {
                val prices = book.remove(foodId)
                if (prices != null) {
                    removed.value = prices
                    savedState[DRAFT] = PriceDraft()
                }
                prices != null
            }

        fun undo() {
            val prices = removed.value ?: return
            change {
                val isSaved = book.putBack(prices)
                if (isSaved) {
                    removed.value = null
                    savedState[DRAFT] = prices.maxBy { it.since }.toDraft()
                }
                isSaved
            }
        }

        fun forgetRemoved() {
            removed.value = null
        }

        private fun change(change: suspend () -> Boolean) {
            if (isSaving || mutableSaved.value != null) return
            isSaving = true
            viewModelScope.launch {
                saveFailed.value = !change()
                isSaving = false
            }
        }

        private fun edit(change: (PriceDraft) -> PriceDraft) {
            draft.value?.let { savedState[DRAFT] = change(it) }
        }

        @AssistedFactory
        interface Factory {
            fun create(foodId: String): PriceViewModel
        }

        private companion object {
            const val DRAFT = "draft"
        }
    }

/** The amounts to choose from. Anything else has to be typed. */
internal val SaleUnit.usualAmounts: List<Int>
    get() =
        when (this) {
            SaleUnit.WEIGHT -> listOf(250, 500, 1_000)
            SaleUnit.LITRE -> listOf(500, 1_000)
            SaleUnit.PORTION -> listOf(1, 6, DOZEN, 30)
        }

private fun FoodPrice?.toDraft(): PriceDraft =
    if (this == null) PriceDraft() else PriceDraft(paise, amount, isOther = amount !in unit.usualAmounts)

/** Nothing is free here, and a price for nothing is none. */
private fun PriceDraft.toPrice(
    food: Food,
    today: LocalDate,
): FoodPrice? {
    if (paise == null || amount == null || paise !in 1..FoodPrice.MOST_PAISE) return null
    if (amount !in 1..FoodPrice.MOST_AMOUNT) return null
    return FoodPrice(food.id, today, paise, food.saleUnit, amount, food.gramsOf(amount))
}

/** Preferably a bowl of what is on the plate. What is sold by the piece says enough as it is. */
private fun Food.example(now: BudgetNow): PriceExample? {
    if (saleUnit == SaleUnit.PORTION) return null
    val inPortions = variants.filter { it.portions.isNotEmpty() }
    val variant =
        inPortions.find { it.form == FoodForm.COOKED && it.portions.first().name !in Sizes }
            ?: inPortions.firstOrNull()
            ?: return null
    val portion = variant.portions.first()
    return now.prices.costOf(this, variant, portion.grams)?.let { PriceExample(portion, variant, it) }
}
