package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.budget.BudgetNow
import io.github.sameer745288.zorlift.budget.BudgetSource
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeFilter
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.fitsTonight
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.search
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.nutrition.kcal
import io.github.sameer745288.zorlift.nutrition.localTime
import io.github.sameer745288.zorlift.nutrition.today
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Clock
import javax.inject.Inject

data class RecipesState(
    val query: String,
    val filter: RecipeFilter,
    val diet: DietFilter,
    val content: RecipesContent,
)

sealed interface RecipesContent {
    data object Loading : RecipesContent

    data object Failed : RecipesContent

    data class Ready(
        /** Null when nothing fits, and when it is too early to know what is left for the evening. */
        val tonight: Tonight?,
        val filters: List<RecipeFilter>,
        val recipes: List<Recipe>,
        /** What a serving costs, by the ID of the recipe. Without those that nobody knows. */
        val paise: Map<String, Int>,
    ) : RecipesContent
}

data class Tonight(
    val recipe: Recipe,
    val kcalLeft: Int,
    /** What a serving costs. Null when it is not known. */
    val paise: Int?,
    /** Null without a budget, and when something was eaten that has no price. */
    val paiseLeft: Int?,
)

@HiltViewModel
class RecipesViewModel
    @Inject
    constructor(
        recipes: RecipeRepository,
        diary: FoodDiaryRepository,
        source: BudgetSource,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val query = saved.getStateFlow(QUERY, "")
        private val filter = saved.getStateFlow(FILTER, RecipeFilter.ALL)
        private val diet = saved.getStateFlow(DIET, DietFilter.EVERYTHING)
        private val attempt = MutableStateFlow(0)

        @OptIn(ExperimentalCoroutinesApi::class)
        private val library =
            attempt.flatMapLatest { recipes.all.map { Result.success(it) }.catch { emit(Result.failure(it)) } }

        private val day =
            combine(diary.today(clock), source.now) { (_, entries), now -> entries to now }

        val state: StateFlow<RecipesState> =
            combine(library, day, query, filter, diet) { library, (entries, now), query, filter, diet ->
                val content =
                    library.fold(
                        onSuccess = { all ->
                            val paise =
                                all.mapNotNull { now.prices.costOf(it)?.let { cost -> it.id to cost } }.toMap()
                            RecipesContent.Ready(
                                tonight =
                                    tonight(all, entries, now, paise, diet)
                                        .takeIf { query.isBlank() && filter == RecipeFilter.ALL },
                                filters =
                                    RecipeFilter.entries.filter {
                                        when (it) {
                                            RecipeFilter.OWN -> all.any { recipe -> recipe.isOwn }
                                            RecipeFilter.CHEAP -> !now.prices.isEmpty
                                            else -> true
                                        }
                                    },
                                recipes =
                                    all
                                        .filter { filter.fits(it, paise[it.id]) && it.diet in diet.diets }
                                        .search(query),
                                paise = paise,
                            )
                        },
                        onFailure = { RecipesContent.Failed },
                    )
                RecipesState(query, filter, diet, content)
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = RecipesState(query.value, filter.value, diet.value, RecipesContent.Loading),
            )

        fun search(text: String) {
            saved[QUERY] = text
        }

        fun choose(filter: RecipeFilter) {
            saved[FILTER] = filter
        }

        fun choose(diet: DietFilter) {
            saved[DIET] = diet
        }

        fun tryAgain() = attempt.update { it + 1 }

        /** Before the evening there is more left than there will be for dinner. */
        private fun tonight(
            recipes: List<Recipe>,
            entries: List<FoodEntry>,
            now: BudgetNow,
            paise: Map<String, Int>,
            diet: DietFilter,
        ): Tonight? {
            val target = now.targets.on(now.today)?.kcal ?: return null
            if (clock.localTime().hour < EVENING || entries.any { it.meal == Meal.DINNER }) return null
            val eaten = entries.total().takeIf { it.withoutKcal == 0 } ?: return null
            val left = target - kcal(eaten.nutrition.kcalTenths ?: 0)
            val paiseLeft = now.paiseLeft(entries)
            return recipes
                .fitsTonight(left, diet, paiseLeft) { paise[it.id] }
                ?.let { Tonight(it, left, paise[it.id], paiseLeft) }
        }

        private companion object {
            const val QUERY = "query"
            const val FILTER = "filter"
            const val DIET = "diet"
            const val EVENING = 16
        }
    }
