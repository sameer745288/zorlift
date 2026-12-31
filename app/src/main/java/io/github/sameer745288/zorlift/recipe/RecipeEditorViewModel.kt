package io.github.sameer745288.zorlift.recipe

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
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.search
import io.github.sameer745288.zorlift.nutrition.MOST_GRAMS
import io.github.sameer745288.zorlift.nutrition.usualGrams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.util.UUID

/** Everything about a recipe that is being edited. It survives the app being closed by Android. */
data class RecipeEdit(
    val draft: RecipeDraft,
    /** As it was when the user came. */
    val start: RecipeDraft,
    val page: Page,
    /** The other half of the overview shows the ingredients. */
    val showsSteps: Boolean = false,
    /** It is in the list already, so it can be removed. */
    val isInList: Boolean = false,
) : Serializable {
    val isChanged: Boolean get() = draft != start

    /** A page holds what it is about until the user leaves it. */
    sealed interface Page : Serializable {
        data object Overview : Page {
            private fun readResolve(): Any = Overview
        }

        data class Details(
            /** A new recipe starts here. */
            val isFirst: Boolean = false,
        ) : Page

        data object Picker : Page {
            private fun readResolve(): Any = Picker
        }

        data class Amount(
            val ingredient: IngredientDraft,
        ) : Page

        data class Step(
            val step: StepDraft,
            /** Counted from 0. */
            val place: Int,
        ) : Page

        data class Weight(
            val grams: Int,
        ) : Page
    }
}

data class RecipeEditorState(
    val edit: RecipeEdit,
    /** What the draft adds up to. */
    val recipe: Recipe,
    /** What one serving costs. Null when it is not known. */
    val paise: Int?,
    val query: String,
    /** The foods that fit the query. */
    val foods: List<Food>,
    /** The one on the page about an amount. */
    val food: Food?,
    val saveFailed: Boolean,
) {
    /** What keeps the user from saving. Null when nothing does. */
    @get:StringRes
    val missing: Int?
        get() =
            when {
                edit.draft.name.isBlank() -> R.string.routine_needs_name
                edit.draft.ingredients.isEmpty() -> R.string.recipe_needs_ingredient
                else -> null
            }
}

sealed interface RecipeEditorEnd {
    data class Saved(
        val id: String,
    ) : RecipeEditorEnd

    data object Removed : RecipeEditorEnd

    /** The recipe is not there any more. */
    data object Gone : RecipeEditorEnd
}

/** Nothing is stored before the user saves the whole recipe. */
@HiltViewModel(assistedFactory = RecipeEditorViewModel.Factory::class)
class RecipeEditorViewModel
    @AssistedInject
    constructor(
        /** Null makes a new one, and a recipe of the app an own version of it. */
        @Assisted recipeId: String?,
        private val foods: FoodRepository,
        private val recipes: RecipeRepository,
        book: PriceBook,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val edit = saved.getStateFlow<RecipeEdit?>(EDIT, null)
        private val query = saved.getStateFlow(QUERY, "")
        private val saveFailed = MutableStateFlow(false)
        private val mutableEnd = MutableStateFlow<RecipeEditorEnd?>(null)
        private var isSaving = false

        val end: StateFlow<RecipeEditorEnd?> = mutableEnd

        /** Null until everything has been read. */
        val state: StateFlow<RecipeEditorState?> =
            combine(
                edit,
                foods.all.catch { emit(emptyList()) },
                book.now,
                query,
                saveFailed,
            ) { edit, foods, prices, query, saveFailed ->
                if (edit == null) return@combine null
                val recipe = edit.draft.toRecipe(foods)
                RecipeEditorState(
                    edit = edit,
                    recipe = recipe,
                    paise = prices.costOf(recipe),
                    query = query,
                    foods = if (edit.page == RecipeEdit.Page.Picker) foods.search(query) else emptyList(),
                    food =
                        (edit.page as? RecipeEdit.Page.Amount)?.let { page ->
                            foods.find { it.id == page.ingredient.foodId }
                        },
                    saveFailed = saveFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            if (edit.value == null) {
                viewModelScope.launch {
                    val recipe =
                        recipeId?.let { id ->
                            recipes.all.catch { emit(emptyList()) }.first().find {
                                it.id ==
                                    id
                            }
                        }
                    if (recipeId != null && recipe == null) {
                        mutableEnd.value = RecipeEditorEnd.Gone
                        return@launch
                    }
                    val start =
                        when {
                            recipe == null -> RecipeDraft(newId())
                            recipe.isOwn -> recipe.toDraft(::newId)
                            else -> recipe.toCopy(::newId)
                        }
                    saved[EDIT] =
                        RecipeEdit(
                            draft = start,
                            start = start,
                            page =
                                if (recipe ==
                                    null
                                ) {
                                    RecipeEdit.Page.Details(isFirst = true)
                                } else {
                                    RecipeEdit.Page.Overview
                                },
                            isInList = recipe?.isOwn == true,
                        )
                }
            }
        }

        fun showSteps(showsSteps: Boolean) = update { it.copy(showsSteps = showsSteps) }

        fun openDetails() = open(RecipeEdit.Page.Details())

        fun openWeight() = update { it.copy(page = RecipeEdit.Page.Weight(it.draft.cookedGrams ?: 0)) }

        fun openPicker() {
            saved[QUERY] = ""
            open(RecipeEdit.Page.Picker)
        }

        fun search(text: String) {
            saved[QUERY] = text
        }

        /** Raw or cooked is what makes the biggest mistakes, so nothing is chosen when there are both. */
        fun pick(food: Food) {
            val variant = food.variants.singleOrNull()
            open(
                RecipeEdit.Page.Amount(
                    IngredientDraft(newId(), food.id, variant?.id, grams = variant?.usualGrams ?: 0),
                ),
            )
        }

        fun openIngredient(id: String) =
            update { now ->
                val ingredient = now.draft.ingredients.find { it.id == id } ?: return@update now
                now.copy(page = RecipeEdit.Page.Amount(ingredient))
            }

        /** Null adds one at the end. */
        fun openStep(id: String?) =
            update { now ->
                val place =
                    now.draft.steps
                        .indexOfFirst { it.id == id }
                        .takeIf { it >= 0 } ?: now.draft.steps.size
                val step = now.draft.steps.getOrNull(place) ?: StepDraft(newId())
                now.copy(page = RecipeEdit.Page.Step(step, place))
            }

        fun rename(name: String) = change { it.copy(name = name) }

        fun change(change: (RecipeDraft) -> RecipeDraft) = update { it.copy(draft = change(it.draft)) }

        fun changeGoodFor(meal: Meal) =
            change { it.copy(goodFor = if (meal in it.goodFor) it.goodFor - meal else it.goodFor + meal) }

        /** Another form of the same food keeps the grams, because the scale showed the same. */
        fun choose(variant: FoodVariant) =
            updateIngredient {
                it.copy(
                    variantId = variant.id,
                    grams = if (it.variantId == null) variant.usualGrams else it.grams,
                    soaksOvernight = it.soaksOvernight && variant.form == FoodForm.RAW,
                )
            }

        fun changeGrams(grams: Int) = updateIngredient { it.copy(grams = grams.coerceIn(0, MOST_GRAMS)) }

        fun changeSoaking(soaks: Boolean) = updateIngredient { it.copy(soaksOvernight = soaks) }

        fun changeStep(change: (StepDraft) -> StepDraft) =
            updatePage { if (it is RecipeEdit.Page.Step) it.copy(step = change(it.step)) else it }

        fun moveStep(by: Int) = updatePage { if (it is RecipeEdit.Page.Step) it.copy(place = it.place + by) else it }

        fun changeWeight(grams: Int) =
            updatePage {
                if (it is RecipeEdit.Page.Weight) it.copy(grams = grams.coerceIn(0, MOST_POT_GRAMS)) else it
            }

        /** An ingredient that is not in the recipe yet goes back to the search. Everything else is kept. */
        fun back() {
            val now = edit.value ?: return
            val new = (now.page as? RecipeEdit.Page.Amount)?.ingredient
            if (new != null && now.draft.ingredients.none { it.id == new.id }) open(RecipeEdit.Page.Picker) else done()
        }

        /** Goes to the overview with what is on the page, unless that is not complete. */
        fun done() =
            update {
                val draft =
                    when (val page = it.page) {
                        is RecipeEdit.Page.Amount -> {
                            if (page.ingredient.isComplete) it.draft.with(page.ingredient) else it.draft
                        }

                        is RecipeEdit.Page.Step -> {
                            if (page.step.text.isBlank()) it.draft else it.draft.with(page.step, page.place)
                        }

                        is RecipeEdit.Page.Weight -> {
                            if (page.grams > 0) it.draft.copy(cookedGrams = page.grams) else it.draft
                        }

                        is RecipeEdit.Page.Details, RecipeEdit.Page.Overview, RecipeEdit.Page.Picker -> {
                            it.draft
                        }
                    }
                it.copy(draft = draft, page = RecipeEdit.Page.Overview)
            }

        /** Takes what the page is about out of the recipe. */
        fun removeFromRecipe() =
            update {
                val draft =
                    when (val page = it.page) {
                        is RecipeEdit.Page.Amount -> {
                            it.draft.without(page.ingredient.id)
                        }

                        is RecipeEdit.Page.Step -> {
                            it.draft.copy(
                                steps =
                                    it.draft.steps.filter { s ->
                                        s.id !=
                                            page.step.id
                                    },
                            )
                        }

                        is RecipeEdit.Page.Weight -> {
                            it.draft.copy(cookedGrams = null)
                        }

                        is RecipeEdit.Page.Details, RecipeEdit.Page.Overview, RecipeEdit.Page.Picker -> {
                            it.draft
                        }
                    }
                it.copy(draft = draft, page = RecipeEdit.Page.Overview)
            }

        fun save() {
            // The draft itself, because the screen can be a moment behind the last letter.
            val draft = edit.value?.draft ?: return
            if (draft.name.isBlank() || draft.ingredients.isEmpty()) return
            finish(RecipeEditorEnd.Saved(draft.id)) {
                val recipe = draft.toRecipe(foods.all.catch { emit(emptyList()) }.first())
                // Without all of its foods a part of it would be lost.
                recipe.ingredients.size == draft.ingredients.size && recipes.save(recipe)
            }
        }

        fun removeRecipe() {
            val id = edit.value?.draft?.id ?: return
            finish(RecipeEditorEnd.Removed) { recipes.remove(id) }
        }

        private fun finish(
            end: RecipeEditorEnd,
            save: suspend () -> Boolean,
        ) {
            if (isSaving || mutableEnd.value != null) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = save()
                isSaving = false
                saveFailed.value = !isSaved
                if (isSaved) mutableEnd.value = end
            }
        }

        private fun open(page: RecipeEdit.Page) = update { it.copy(page = page) }

        private fun updatePage(change: (RecipeEdit.Page) -> RecipeEdit.Page) =
            update { it.copy(page = change(it.page)) }

        private fun updateIngredient(change: (IngredientDraft) -> IngredientDraft) =
            updatePage { if (it is RecipeEdit.Page.Amount) it.copy(ingredient = change(it.ingredient)) else it }

        private fun update(change: (RecipeEdit) -> RecipeEdit) {
            edit.value?.let { saved[EDIT] = change(it) }
        }

        private fun newId() = UUID.randomUUID().toString()

        @AssistedFactory
        interface Factory {
            fun create(recipeId: String?): RecipeEditorViewModel
        }

        private companion object {
            const val EDIT = "edit"
            const val QUERY = "query"

            /** A pot for eight. */
            const val MOST_POT_GRAMS = 20_000
        }
    }
