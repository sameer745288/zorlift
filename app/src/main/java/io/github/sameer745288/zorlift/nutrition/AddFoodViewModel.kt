package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.mostEaten
import io.github.sameer745288.zorlift.domain.food.search
import io.github.sameer745288.zorlift.domain.food.total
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
    val filter: AddFoodFilter,
    val content: AddFoodContent,
    val copyFailed: Boolean,
    /** Yesterday's meal was added. */
    val isDone: Boolean,
)

/** What the page shows before the user types. A search looks through everything. */
enum class AddFoodFilter { RECENT, RECIPES, OWN }

sealed interface AddFoodContent {
    data object Loading : AddFoodContent

    data object Failed : AddFoodContent

    data class Ready(
        /** Null when there is nothing to copy. */
        val yesterday: YesterdaysMeal?,
        /** Those with something to show. Empty while searching. */
        val filters: List<AddFoodFilter>,
        /** What the user eats most. Empty while searching. */
        val usual: List<Choice>,
        val foods: List<Choice.OfFood>,
        val recipes: List<Choice.OfRecipe>,
    ) : AddFoodContent
}

data class YesterdaysMeal(
    val entries: List<FoodEntry>,
    val total: FoodTotal,
)

/** Something to add to the meal. */
sealed interface Choice {
    /** With an amount to show, which is the one of the last time if there was one. */
    data class OfFood(
        val food: Food,
        val variant: FoodVariant,
        val grams: Int,
    ) : Choice

    data class OfRecipe(
        val recipe: Recipe,
    ) : Choice
}

/** What a meal can be made of. */
internal class FoodLibrary(
    val foods: List<Food>,
    val recipes: List<Recipe>,
)

@HiltViewModel(assistedFactory = AddFoodViewModel.Factory::class)
class AddFoodViewModel
    @AssistedInject
    constructor(
        /** Null when the clock has to guess it. */
        @Assisted forMeal: Meal?,
        foods: FoodRepository,
        recipes: RecipeRepository,
        diary: FoodDiaryRepository,
        private val log: FoodLog,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        // The first guess stays, also when the next meal begins while the user is still searching.
        private val meal = saved.getStateFlow(MEAL, forMeal ?: Meal.at(clock.localTime().toLocalTime()))
        private val query = saved.getStateFlow(QUERY, "")
        private val filter = saved.getStateFlow(FILTER, AddFoodFilter.RECENT)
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
            attempt.flatMapLatest {
                combine(foods.all, recipes.all) { foods, recipes -> Result.success(FoodLibrary(foods, recipes)) }
                    .catch { emit(Result.failure(it)) }
            }

        private val content =
            combine(library, eaten, meal, query, filter) { library, (today, entries), meal, query, filter ->
                library.fold(
                    onSuccess = {
                        if (query.isBlank()) {
                            val yesterday = entries.filter { it.date == today.minusDays(1) && it.meal == meal }
                            it.browse(filter, entries).copy(
                                yesterday =
                                    yesterday
                                        .takeIf { it.isNotEmpty() && filter == AddFoodFilter.RECENT }
                                        ?.let { YesterdaysMeal(it, it.total()) },
                            )
                        } else {
                            it.search(query, entries)
                        }
                    },
                    onFailure = { AddFoodContent.Failed },
                )
            }

        val state: StateFlow<AddFoodState> =
            combine(
                content,
                combine(meal, query, filter, ::Triple),
                copyFailed,
                isDone,
            ) { content, (meal, query, filter), copyFailed, isDone ->
                AddFoodState(meal, query, filter, content, copyFailed, isDone)
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue =
                    AddFoodState(
                        meal = meal.value,
                        query = query.value,
                        filter = filter.value,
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

        fun choose(filter: AddFoodFilter) {
            saved[FILTER] = filter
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

        @AssistedFactory
        interface Factory {
            fun create(forMeal: Meal?): AddFoodViewModel
        }

        private companion object {
            const val MEAL = "meal"
            const val QUERY = "query"
            const val FILTER = "filter"
        }
    }

/** How far back Zorlift looks for what is usual. */
internal const val USUAL_DAYS = 60L

private const val MOST_USUAL = 8

/** What to show before the user types. */
internal fun FoodLibrary.browse(
    filter: AddFoodFilter,
    entries: List<FoodEntry>,
): AddFoodContent.Ready {
    val own = foods.filter { it.isOwn }
    val shown =
        when (filter) {
            AddFoodFilter.RECENT -> foods
            AddFoodFilter.RECIPES -> emptyList()
            AddFoodFilter.OWN -> own
        }
    val shownRecipes = if (filter == AddFoodFilter.OWN) emptyList() else recipes
    return AddFoodContent.Ready(
        yesterday = null,
        filters =
            AddFoodFilter.entries.filter {
                when (it) {
                    AddFoodFilter.RECENT -> true
                    AddFoodFilter.RECIPES -> recipes.isNotEmpty()
                    AddFoodFilter.OWN -> own.isNotEmpty()
                }
            },
        usual = entries.mostEaten().mapNotNull { it.choice(shown, shownRecipes) }.take(MOST_USUAL),
        foods = shown.choices(entries),
        recipes = shownRecipes.takeIf { filter == AddFoodFilter.RECIPES }.orEmpty().map(Choice::OfRecipe),
    )
}

internal fun FoodLibrary.search(
    text: String,
    entries: List<FoodEntry>,
) = AddFoodContent.Ready(
    yesterday = null,
    filters = emptyList(),
    usual = emptyList(),
    foods = foods.search(text).choices(entries),
    recipes = recipes.search(text).map(Choice::OfRecipe),
)

/** Null when it is not among them. */
private fun Eaten.choice(
    foods: List<Food>,
    recipes: List<Recipe>,
): Choice? =
    when (this) {
        is Eaten.OfFood -> {
            foods.firstNotNullOfOrNull { food ->
                food.variants.find { it.id == variantId }?.let { Choice.OfFood(food, it, grams) }
            }
        }

        is Eaten.OfRecipe -> {
            recipes.find { it.id == recipeId }?.let(Choice::OfRecipe)
        }
    }

/** The way it was eaten the last time, or otherwise cooked, because that is how most of it ends up on a plate. */
private fun List<Food>.choices(entries: List<FoodEntry>): List<Choice.OfFood> {
    val grams = entries.mostEaten().filterIsInstance<Eaten.OfFood>().associate { it.variantId to it.grams }
    return map { food ->
        val variant =
            food.variants.firstOrNull { it.id in grams } ?: food.variants.firstOrNull { it.form == FoodForm.COOKED }
                ?: food.variants.first()
        Choice.OfFood(food, variant, grams[variant.id] ?: variant.usualGrams)
    }
}

/** Before the user had any. */
internal val FoodVariant.usualGrams: Int get() = portions.firstOrNull()?.grams ?: 100
