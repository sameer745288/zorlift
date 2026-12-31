package io.github.sameer745288.zorlift.shopping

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
import io.github.sameer745288.zorlift.domain.food.Groceries
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.putAway
import io.github.sameer745288.zorlift.domain.food.putOnList
import io.github.sameer745288.zorlift.nutrition.AddFoodFilter
import io.github.sameer745288.zorlift.nutrition.FoodLibrary
import io.github.sameer745288.zorlift.nutrition.FoodSearch
import io.github.sameer745288.zorlift.nutrition.USUAL_DAYS
import io.github.sameer745288.zorlift.nutrition.browse
import io.github.sameer745288.zorlift.nutrition.localTime
import io.github.sameer745288.zorlift.nutrition.search
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock

/** What a food is looked for. */
enum class FindFoodFor { KITCHEN, SHOPPING_LIST, PRICE }

@HiltViewModel(assistedFactory = FindFoodViewModel.Factory::class)
class FindFoodViewModel
    @AssistedInject
    constructor(
        @Assisted private val purpose: FindFoodFor,
        private val foods: FoodRepository,
        diary: FoodDiaryRepository,
        private val kitchen: KitchenRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val query = saved.getStateFlow(QUERY, "")
        private val filter = saved.getStateFlow(FILTER, AddFoodFilter.RECENT)
        private val mutableSaveFailed = MutableStateFlow(false)
        private val mutableIsDone = MutableStateFlow(false)
        private val mutablePriceOf = MutableStateFlow<String?>(null)
        private var isSaving = false

        val saveFailed: StateFlow<Boolean> = mutableSaveFailed.asStateFlow()

        val isDone: StateFlow<Boolean> = mutableIsDone.asStateFlow()

        /** The food whose price the user wants to enter. */
        val priceOf: StateFlow<String?> = mutablePriceOf.asStateFlow()

        private val eaten =
            flow { emitAll(diary.since(clock.localTime().toLocalDate().minusDays(USUAL_DAYS))) }

        /** Null until the foods have been read. */
        val search: StateFlow<FoodSearch?> =
            combine(foods.all.catch { emit(emptyList()) }, eaten, query, filter) { foods, eaten, query, filter ->
                val library = FoodLibrary(foods, recipes = emptyList())
                val content = if (query.isBlank()) library.browse(filter, eaten) else library.search(query, eaten)
                FoodSearch(query, filter, content)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun search(text: String) {
            saved[QUERY] = text
        }

        fun choose(filter: AddFoodFilter) {
            saved[FILTER] = filter
        }

        fun pick(food: Food) {
            if (isSaving || isDone.value || priceOf.value != null) return
            isSaving = true
            viewModelScope.launch {
                if (purpose == FindFoodFor.PRICE) {
                    // Roti has the price of its flour.
                    val bought = Groceries(foods.all.first()).of(food, food.variants.first(), grams = 1.0)
                    mutablePriceOf.value = bought.food.id
                    return@launch
                }
                val today = clock.localTime().toLocalDate()
                val isSaved =
                    kitchen.change {
                        if (purpose ==
                            FindFoodFor.SHOPPING_LIST
                        ) {
                            it.putOnList(food.id)
                        } else {
                            it.putAway(setOf(food.id), today)
                        }
                    }
                isSaving = false
                mutableSaveFailed.value = !isSaved
                mutableIsDone.value = isSaved
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(purpose: FindFoodFor): FindFoodViewModel
        }

        private companion object {
            const val QUERY = "query"
            const val FILTER = "filter"
        }
    }
