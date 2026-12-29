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
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.search
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.domain.food.usualFoods
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class AddFoodState(
    val meal: Meal,
    val query: String,
    val onlyOwn: Boolean,
    val content: AddFoodContent,
    val copyFailed: Boolean,
    /** Yesterday's meal was added. */
    val isDone: Boolean,
)

sealed interface AddFoodContent {
    data object Loading : AddFoodContent

    data object Failed : AddFoodContent

    data class Ready(
        /** Null when there is nothing to copy. */
        val yesterday: YesterdaysMeal?,
        /** What the user eats most. Empty while searching. */
        val usual: List<FoodChoice>,
        /** What fits the search, or everything. */
        val foods: List<FoodChoice>,
        val hasOwn: Boolean,
    ) : AddFoodContent
}

data class YesterdaysMeal(
    val entries: List<FoodEntry>,
    val total: FoodTotal,
)

/** A food with an amount to show, which is the one of the last time if there was one. */
data class FoodChoice(
    val food: Food,
    val variant: FoodVariant,
    val grams: Int,
)

@HiltViewModel(assistedFactory = AddFoodViewModel.Factory::class)
class AddFoodViewModel
    @AssistedInject
    constructor(
        /** Null when the clock has to guess it. */
        @Assisted forMeal: Meal?,
        foods: FoodRepository,
        diary: FoodDiaryRepository,
        private val log: FoodLog,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        // The first guess stays, also when the next meal begins while the user is still searching.
        private val meal = saved.getStateFlow(MEAL, forMeal ?: Meal.at(clock.localTime().toLocalTime()))
        private val query = saved.getStateFlow(QUERY, "")
        private val onlyOwn = saved.getStateFlow(ONLY_OWN, false)
        private val attempt = MutableStateFlow(0)
        private val copyFailed = MutableStateFlow(false)
        private val isDone = MutableStateFlow(false)
        private var isSaving = false

        init {
            saved[MEAL] = meal.value
        }

        private val eaten =
            flow {
                val today = clock.localTime().toLocalDate()
                emitAll(diary.since(today.minusDays(USUAL_DAYS)).map { today to it })
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        private val library =
            attempt.flatMapLatest { foods.all.map { Result.success(it) }.catch { emit(Result.failure(it)) } }

        private val content =
            combine(library, eaten, meal, query, onlyOwn) { library, (today, entries), meal, query, onlyOwn ->
                library.fold(
                    onSuccess = { content(it, entries, today.minusDays(1), meal, query, onlyOwn) },
                    onFailure = { AddFoodContent.Failed },
                )
            }

        val state: StateFlow<AddFoodState> =
            combine(
                content,
                combine(meal, query, onlyOwn, ::Triple),
                copyFailed,
                isDone,
            ) { content, (meal, query, onlyOwn), copyFailed, isDone ->
                AddFoodState(meal, query, onlyOwn, content, copyFailed, isDone)
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue =
                    AddFoodState(
                        meal = meal.value,
                        query = query.value,
                        onlyOwn = onlyOwn.value,
                        content = AddFoodContent.Loading,
                        copyFailed = false,
                        isDone = false,
                    ),
            )

        fun choose(meal: Meal) {
            saved[MEAL] = meal
        }

        fun search(text: String) {
            saved[QUERY] = text
        }

        fun showOnlyOwn(onlyOwn: Boolean) {
            saved[ONLY_OWN] = onlyOwn
        }

        fun tryAgain() = attempt.update { it + 1 }

        fun copyYesterday() {
            val now = state.value
            val yesterday = (now.content as? AddFoodContent.Ready)?.yesterday ?: return
            if (isSaving || isDone.value) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = log.copyToToday(yesterday.entries, now.meal)
                isSaving = false
                copyFailed.value = !isSaved
                isDone.value = isSaved
            }
        }

        private fun content(
            library: List<Food>,
            entries: List<FoodEntry>,
            yesterday: LocalDate,
            meal: Meal,
            query: String,
            onlyOwn: Boolean,
        ): AddFoodContent.Ready {
            val offered = if (onlyOwn) library.filter { it.isOwn } else library
            val usual = entries.usualFoods()
            val grams = usual.associate { it.variantId to it.grams }
            val found = offered.search(query).map { it.choice(grams) }
            val isSearching = query.isNotBlank()
            val copied = entries.filter { it.date == yesterday && it.meal == meal }
            return AddFoodContent.Ready(
                yesterday =
                    copied.takeIf { it.isNotEmpty() && !isSearching && !onlyOwn }?.let {
                        YesterdaysMeal(
                            it,
                            it.total(),
                        )
                    },
                usual =
                    if (isSearching) {
                        emptyList()
                    } else {
                        usual
                            .mapNotNull { eaten ->
                                offered.firstNotNullOfOrNull { food ->
                                    food.variants
                                        .find { it.id == eaten.variantId }
                                        ?.let { FoodChoice(food, it, eaten.grams) }
                                }
                            }.take(MOST_USUAL)
                    },
                foods = found,
                hasOwn = library.any { it.isOwn },
            )
        }

        @AssistedFactory
        interface Factory {
            fun create(forMeal: Meal?): AddFoodViewModel
        }

        private companion object {
            const val MEAL = "meal"
            const val QUERY = "query"
            const val ONLY_OWN = "only_own"
            const val MOST_USUAL = 8
        }
    }

/** How far back Zorlift looks for what is usual. */
internal const val USUAL_DAYS = 60L

/** The way it was eaten the last time, or otherwise cooked, because that is how most of it ends up on a plate. */
private fun Food.choice(grams: Map<String, Int>): FoodChoice {
    val variant =
        variants.firstOrNull { it.id in grams } ?: variants.firstOrNull { it.form == FoodForm.COOKED }
            ?: variants.first()
    return FoodChoice(this, variant, grams[variant.id] ?: variant.usualGrams)
}

/** Before the user had any. */
internal val FoodVariant.usualGrams: Int get() = portions.firstOrNull()?.grams ?: 100
