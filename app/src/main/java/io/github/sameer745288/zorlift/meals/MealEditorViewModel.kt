package io.github.sameer745288.zorlift.meals

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.MealRepository
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.isEaten
import io.github.sameer745288.zorlift.nutrition.AddFoodContent
import io.github.sameer745288.zorlift.nutrition.AddFoodFilter
import io.github.sameer745288.zorlift.nutrition.Choice
import io.github.sameer745288.zorlift.nutrition.FoodLibrary
import io.github.sameer745288.zorlift.nutrition.MOST_GRAMS
import io.github.sameer745288.zorlift.nutrition.MOST_HALF_SERVINGS
import io.github.sameer745288.zorlift.nutrition.USUAL_DAYS
import io.github.sameer745288.zorlift.nutrition.browse
import io.github.sameer745288.zorlift.nutrition.localTime
import io.github.sameer745288.zorlift.nutrition.search
import io.github.sameer745288.zorlift.nutrition.usualGrams
import io.github.sameer745288.zorlift.nutrition.variantId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock
import java.util.UUID

/** Everything about a meal that is being edited. It survives the app being closed by Android. */
data class MealEdit(
    val draft: MealDraft,
    /** As it was when the user came. */
    val start: MealDraft,
    val page: Page = Page.Overview,
    /** It is in the list already, so it can be removed. */
    val isInList: Boolean = false,
) : Serializable {
    val isChanged: Boolean get() = draft != start

    sealed interface Page : Serializable {
        data object Overview : Page {
            private fun readResolve(): Any = Overview
        }

        data object Picker : Page {
            private fun readResolve(): Any = Picker
        }

        data class Amount(
            val part: PartDraft,
        ) : Page
    }
}

data class MealEditorState(
    val edit: MealEdit,
    /** What the draft adds up to. */
    val meal: SetMeal,
    val search: PartSearch,
    /** The food on the page about an amount. */
    val food: Food?,
    /** What that page adds. Null until it is known whether the food is raw or cooked. */
    val part: MealPart?,
    /** The coming days that have this meal. */
    val plannedDays: Int,
    val saveFailed: Boolean,
) {
    /** What keeps the user from saving. Null when nothing does. */
    @get:StringRes
    val missing: Int?
        get() =
            when {
                edit.draft.name.isBlank() -> R.string.routine_needs_name
                edit.draft.goodFor.isEmpty() -> R.string.meal_needs_time
                edit.draft.parts.isEmpty() -> R.string.meal_needs_part
                else -> null
            }
}

data class PartSearch(
    val query: String,
    val filter: AddFoodFilter,
    val content: AddFoodContent.Ready,
)

sealed interface MealEditorEnd {
    data object Saved : MealEditorEnd

    data object Removed : MealEditorEnd

    /** The meal is not there any more. */
    data object Gone : MealEditorEnd
}

/** Nothing is stored before the user saves the whole meal. */
@HiltViewModel(assistedFactory = MealEditorViewModel.Factory::class)
class MealEditorViewModel
    @AssistedInject
    constructor(
        /** Null makes a new one, and a meal of the app an own version of it. */
        @Assisted mealId: String?,
        /** Where the user came from. A meal that was not in the list is planned there. */
        @Assisted private val place: PlanPlace,
        foods: FoodRepository,
        recipes: RecipeRepository,
        diary: FoodDiaryRepository,
        private val meals: MealRepository,
        private val plan: MealPlanRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val edit = saved.getStateFlow<MealEdit?>(EDIT, null)
        private val query = saved.getStateFlow(QUERY, "")
        private val filter = saved.getStateFlow(FILTER, AddFoodFilter.RECENT)
        private val saveFailed = MutableStateFlow(false)
        private val mutableEnd = MutableStateFlow<MealEditorEnd?>(null)
        private var isSaving = false

        val end: StateFlow<MealEditorEnd?> = mutableEnd.asStateFlow()

        /** What the user can add. */
        private val toChoose: Flow<FoodLibrary> =
            combine(foods.all.catch { emit(emptyList()) }, recipes.all.catch { emit(emptyList()) }, ::FoodLibrary)

        /** Also the recipes that are gone, as long as a meal still has them. */
        private val library: Flow<FoodLibrary> =
            combine(toChoose, meals.all.catch { emit(emptyList()) }) { toChoose, meals ->
                val used = meals.flatMap { it.parts }.filterIsInstance<MealPart.OfRecipe>().map { it.recipe }
                FoodLibrary(toChoose.foods, (toChoose.recipes + used).distinctBy { it.id })
            }

        private val entries: StateFlow<List<FoodEntry>> =
            diary
                .since(clock.localTime().toLocalDate().minusDays(USUAL_DAYS))
                .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

        private val partSearch =
            combine(toChoose, entries, query, filter) { library, entries, query, filter ->
                val content = if (query.isBlank()) library.browse(filter, entries) else library.search(query, entries)
                PartSearch(query, filter, content)
            }

        private val plannedDays =
            combine(edit, plan.now(diary, clock)) { edit, now ->
                now.planned
                    .filter { (it.dish as? SetMeal)?.id == edit?.draft?.id && !it.isEaten(now.entries) }
                    .distinctBy { it.date }
                    .size
            }

        /** Null until everything has been read. */
        val state: StateFlow<MealEditorState?> =
            combine(edit, library, partSearch, plannedDays, saveFailed) { edit, library, search, days, saveFailed ->
                if (edit == null) return@combine null
                val part = (edit.page as? MealEdit.Page.Amount)?.part
                MealEditorState(
                    edit = edit,
                    meal = edit.draft.toMeal(library),
                    search = search,
                    food = (part as? PartDraft.OfFood)?.let { row -> library.foods.find { it.id == row.foodId } },
                    part = part?.toPart(library),
                    plannedDays = days,
                    saveFailed = saveFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            if (edit.value == null) {
                viewModelScope.launch {
                    val meal = mealId?.let { id -> all().find { it.id == id } }
                    if (mealId != null && meal == null) {
                        mutableEnd.value = MealEditorEnd.Gone
                        return@launch
                    }
                    val start =
                        when {
                            meal == null -> MealDraft(newId(), goodFor = listOf(place.meal))
                            meal.isOwn -> meal.toDraft()
                            else -> meal.toCopy(::newId)
                        }
                    saved[EDIT] = MealEdit(start, start, isInList = meal?.isOwn == true)
                }
            }
        }

        private suspend fun all(): List<SetMeal> = meals.all.catch { emit(emptyList()) }.first()

        fun rename(name: String) = change { it.copy(name = name) }

        fun changeGoodFor(meal: Meal) = change { it.changeGoodFor(meal) }

        fun openPicker() {
            saved[QUERY] = ""
            open(MealEdit.Page.Picker)
        }

        fun search(text: String) {
            saved[QUERY] = text
        }

        fun choose(filter: AddFoodFilter) {
            saved[FILTER] = filter
        }

        /** Raw or cooked is what makes the biggest mistakes, so it is only chosen when it was eaten before. */
        fun pick(choice: Choice) {
            val part =
                when (choice) {
                    is Choice.OfRecipe -> {
                        PartDraft.OfRecipe(newId(), choice.recipe.id, halfServings = 2)
                    }

                    is Choice.OfFood -> {
                        val isKnown =
                            choice.food.variants.size == 1 ||
                                entries.value.any { it.variantId == choice.variant.id }
                        PartDraft.OfFood(
                            id = newId(),
                            foodId = choice.food.id,
                            variantId = choice.variant.id.takeIf { isKnown },
                            grams = if (isKnown) choice.grams else 0,
                        )
                    }
                }
            open(MealEdit.Page.Amount(part))
        }

        fun openPart(id: String) {
            val part =
                edit.value
                    ?.draft
                    ?.parts
                    ?.find { it.id == id } ?: return
            open(MealEdit.Page.Amount(part))
        }

        /** Another form of the same food keeps the grams, because the scale showed the same. */
        fun choose(variant: FoodVariant) =
            changePart {
                if (it !is PartDraft.OfFood) return@changePart it
                it.copy(
                    variantId = variant.id,
                    grams = if (it.variantId == null) variant.usualGrams else it.grams,
                )
            }

        fun changeGrams(grams: Int) =
            changePart { if (it is PartDraft.OfFood) it.copy(grams = grams.coerceIn(0, MOST_GRAMS)) else it }

        fun changeServings(halves: Int) =
            changePart {
                if (it is PartDraft.OfRecipe) it.copy(halfServings = halves.coerceIn(1, MOST_HALF_SERVINGS)) else it
            }

        /** What is not in the meal yet goes back to the search. */
        fun back() {
            val now = edit.value ?: return
            val new = (now.page as? MealEdit.Page.Amount)?.part
            val isNew = new != null && now.draft.parts.none { it.id == new.id }
            if (isNew) open(MealEdit.Page.Picker) else done()
        }

        /** Goes to the overview with what is on the page, unless that is not complete. */
        fun done() =
            update {
                val part = (it.page as? MealEdit.Page.Amount)?.part?.takeIf { part -> part.isComplete }
                it.copy(draft = part?.let(it.draft::with) ?: it.draft, page = MealEdit.Page.Overview)
            }

        fun removePart() =
            update {
                val part = (it.page as? MealEdit.Page.Amount)?.part ?: return@update it
                it.copy(draft = it.draft.without(part.id), page = MealEdit.Page.Overview)
            }

        fun save() {
            // The edit itself, because the screen can be a moment behind the last letter.
            val now = edit.value ?: return
            val draft = now.draft
            if (draft.name.isBlank() || draft.goodFor.isEmpty() || draft.parts.isEmpty()) return
            finish(MealEditorEnd.Saved) {
                val meal = draft.toMeal(library.first())
                // Without all of its foods a part of it would be lost.
                meal.parts.size == draft.parts.size &&
                    meals.save(meal) &&
                    // The days that have it follow by themselves.
                    (now.isInList || plan.plan(place.date, place.meal, meal))
            }
        }

        fun removeMeal() {
            val id = edit.value?.draft?.id ?: return
            finish(MealEditorEnd.Removed) { meals.remove(id, clock.localTime().toLocalDate()) }
        }

        private fun finish(
            end: MealEditorEnd,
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

        private fun open(page: MealEdit.Page) = update { it.copy(page = page) }

        private fun change(change: (MealDraft) -> MealDraft) = update { it.copy(draft = change(it.draft)) }

        private fun changePart(change: (PartDraft) -> PartDraft) =
            update { if (it.page is MealEdit.Page.Amount) it.copy(page = it.page.copy(change(it.page.part))) else it }

        private fun update(change: (MealEdit) -> MealEdit) {
            edit.value?.let { saved[EDIT] = change(it) }
        }

        private fun newId() = UUID.randomUUID().toString()

        @AssistedFactory
        interface Factory {
            fun create(
                mealId: String?,
                place: PlanPlace,
            ): MealEditorViewModel
        }

        private companion object {
            const val EDIT = "edit"
            const val QUERY = "query"
            const val FILTER = "filter"
        }
    }

private val PartDraft.isComplete: Boolean
    get() =
        when (this) {
            is PartDraft.OfFood -> variantId != null && grams > 0
            is PartDraft.OfRecipe -> true
        }
