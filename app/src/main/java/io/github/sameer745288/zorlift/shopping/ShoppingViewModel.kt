package io.github.sameer745288.zorlift.shopping

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.ChosenRecipe
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Grocery
import io.github.sameer745288.zorlift.domain.food.Kitchen
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.ShoppingChoice
import io.github.sameer745288.zorlift.domain.food.ShoppingItem
import io.github.sameer745288.zorlift.domain.food.ShoppingItems
import io.github.sameer745288.zorlift.domain.food.addServings
import io.github.sameer745288.zorlift.domain.food.isOutdated
import io.github.sameer745288.zorlift.domain.food.madeAgain
import io.github.sameer745288.zorlift.domain.food.needs
import io.github.sameer745288.zorlift.domain.food.putAway
import io.github.sameer745288.zorlift.domain.food.restore
import io.github.sameer745288.zorlift.domain.food.runLow
import io.github.sameer745288.zorlift.domain.food.takeOffList
import io.github.sameer745288.zorlift.domain.food.tick
import io.github.sameer745288.zorlift.domain.food.totalCost
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock

sealed interface ShoppingState {
    val changeFailed: Boolean

    /** What to cook. Nothing is saved before the user makes a list of it. */
    data class Picking(
        /** How many planned meals are still to eat. */
        val plannedMeals: Int,
        val fromPlan: List<PickedRecipe>,
        /** What the planned meals have besides recipes. */
        val nextToThem: List<PickedFood>,
        val others: List<PickedRecipe>,
        val thingsToBuy: Int,
        /** Null before the user has entered a price. */
        val cost: CostTotal?,
        /** The user came from the list and can go back to it. */
        val hasList: Boolean,
        override val changeFailed: Boolean,
    ) : ShoppingState {
        val halfServings: Int get() = (fromPlan + others).sumOf { it.halfServings }

        val isNothingPicked: Boolean get() = halfServings == 0 && nextToThem.none { it.isWanted }
    }

    data class Listing(
        val recipes: Int,
        val halfServings: Int,
        /** Whether it is also for foods that planned meals have besides recipes. */
        val hasFoods: Boolean,
        /** The user has planned something else since. */
        val isOutdated: Boolean,
        val items: ShoppingItems,
        /** Null before the user has entered a price. */
        val cost: ListCost?,
        /** Null when there is nothing to take back. */
        val undoable: ListChange?,
        override val changeFailed: Boolean,
    ) : ShoppingState {
        val inTheBag: Int get() = items.toBuy.count { it.isTicked }
    }
}

data class ListCost(
    /** Of what is not in the bag yet. */
    val left: CostTotal,
    /** What is left to buy and has an amount, but no price. */
    val withoutPrice: List<Food>,
    /** In paise, by the ID of the food. Without those that nobody knows. */
    val ofFoods: Map<String, Int>,
)

/** What was just done and can still be taken back. */
sealed interface ListChange {
    data class PutAway(
        val foods: Int,
    ) : ListChange

    data class Added(
        val recipe: String,
    ) : ListChange
}

data class PickedRecipe(
    val recipe: Recipe,
    val halfServings: Int,
)

data class PickedFood(
    val food: Food,
    val variant: FoodVariant,
    val grams: Int,
    val isWanted: Boolean,
)

/** What the user changed on the page about recipes. It survives the app being closed by Android. */
private data class PickEdits(
    val halfServings: Map<String, Int> = emptyMap(),
    val wantedFoods: Map<String, Boolean> = emptyMap(),
) : Serializable

private enum class ShoppingPage {
    /** Without a list. */
    PICK,
    LIST,

    /** Picks something else for the list. */
    CHANGE,
}

@HiltViewModel(assistedFactory = ShoppingViewModel.Factory::class)
class ShoppingViewModel
    @AssistedInject
    constructor(
        /** The recipe that the user wants to buy for. Null when they did not come from one. */
        @Assisted recipeId: String?,
        /** How many of it. */
        @Assisted servings: Int,
        private val source: ShoppingSource,
        private val kitchen: KitchenRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val page = saved.getStateFlow<ShoppingPage?>(PAGE, null)
        private val edits = saved.getStateFlow(EDITS, PickEdits())
        private val undoable = MutableStateFlow<Undoable?>(null)
        private val changeFailed = MutableStateFlow(false)
        private var isSaving = false

        /** Null until everything has been read. */
        val state: StateFlow<ShoppingState?> =
            combine(source.now, page, edits, undoable, changeFailed) { now, page, edits, undoable, changeFailed ->
                val list = now.kitchen.list
                when {
                    page == null -> null
                    page == ShoppingPage.LIST && list != null -> now.listing(list, undoable?.change, changeFailed)
                    else -> now.picking(edits, hasList = page == ShoppingPage.CHANGE, changeFailed)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            if (page.value == null) {
                viewModelScope.launch {
                    val now = source.now.first()
                    val isDoneWith = now.isListOver && now.itemsOf(now.kitchen).toBuy.isEmpty()
                    val hasList = now.kitchen.list != null && !isDoneWith
                    val recipe = now.recipes.find { it.id == recipeId }
                    when {
                        recipe == null -> {
                            saved[PAGE] = if (hasList) ShoppingPage.LIST else ShoppingPage.PICK
                        }

                        // A new week starts with a new list.
                        now.kitchen.list == null || now.isListOver -> {
                            val planned = now.choice(PickEdits()).recipes.find { it.recipeId == recipe.id }
                            pick(recipe, (planned?.halfServings ?: 0) + servings * 2)
                            saved[PAGE] = ShoppingPage.PICK
                        }

                        else -> {
                            add(recipe, servings * 2)
                            saved[PAGE] = ShoppingPage.LIST
                        }
                    }
                }
            }
        }

        private suspend fun add(
            recipe: Recipe,
            halfServings: Int,
        ) {
            val isSaved = kitchen.change { it.addServings(recipe.id, halfServings) }
            changeFailed.value = !isSaved
            if (isSaved) {
                undoable.value =
                    Undoable(ListChange.Added(recipe.name)) { it.addServings(recipe.id, -halfServings) }
            }
        }

        fun changeRecipes() {
            saved[EDITS] = PickEdits()
            saved[PAGE] = ShoppingPage.CHANGE
        }

        /** Without changing the list. */
        fun backToList() {
            saved[PAGE] = ShoppingPage.LIST
        }

        /** Whole servings, also when the plan has half of one. */
        fun more(picked: PickedRecipe) = pick(picked.recipe, (picked.halfServings / 2 + 1) * 2)

        fun fewer(picked: PickedRecipe) = pick(picked.recipe, (picked.halfServings - 1) / 2 * 2)

        private fun pick(
            recipe: Recipe,
            halfServings: Int,
        ) {
            val now = edits.value
            val halves = halfServings.coerceIn(0, MOST_SERVINGS * 2)
            saved[EDITS] = now.copy(halfServings = now.halfServings + (recipe.id to halves))
        }

        fun want(
            picked: PickedFood,
            isWanted: Boolean,
        ) {
            val now = edits.value
            saved[EDITS] = now.copy(wantedFoods = now.wantedFoods + (picked.variant.id to isWanted))
        }

        fun makeList() =
            change {
                saveList(edits.value).also { if (it) saved[PAGE] = ShoppingPage.LIST }
            }

        /** For the meals that are planned now. */
        fun updateList() = change { saveList(PickEdits()) }

        private suspend fun saveList(edits: PickEdits): Boolean {
            val now = source.now.first()
            return kitchen.change { it.copy(list = now.copy(kitchen = it).choice(edits)) }
        }

        fun tick(
            item: ShoppingItem,
            isTicked: Boolean,
        ) {
            // Not one after the other, because the user can be faster than the disk.
            viewModelScope.launch {
                changeFailed.value = !kitchen.change { it.tick(item.food.id, item.grams, isTicked) }
            }
        }

        fun takeOff(item: ShoppingItem) = change { kitchen.change { it.takeOffList(item.food.id) } }

        fun runsLow(item: ShoppingItem) =
            change {
                val today = source.now.first().today
                // Taking that back would also take this back.
                if (undoable.value?.change is ListChange.PutAway) forgetUndo()
                kitchen.change { it.runLow(item.food.id, today) }
            }

        fun putInKitchen() =
            change {
                val now = source.now.first()
                val ticked =
                    now
                        .itemsOf(now.kitchen)
                        .toBuy
                        .filter { it.isTicked }
                        .map { it.food.id }
                        .toSet()
                if (ticked.isEmpty()) return@change true
                var before = now.kitchen
                kitchen
                    .change {
                        before = it
                        it.putAway(ticked, now.today)
                    }.also { isSaved ->
                        if (isSaved) {
                            undoable.value =
                                Undoable(ListChange.PutAway(ticked.size)) { it.restore(before, ticked) }
                        }
                    }
            }

        fun undo() =
            change {
                val last = undoable.value ?: return@change true
                kitchen.change(last.takeBack).also { if (it) forgetUndo() }
            }

        fun forgetUndo() {
            undoable.value = null
        }

        private fun change(save: suspend () -> Boolean) {
            if (isSaving) return
            isSaving = true
            viewModelScope.launch {
                changeFailed.value = !save()
                isSaving = false
            }
        }

        /** The planned meals, with what the user has changed about them. */
        private fun ShoppingNow.choice(edits: PickEdits): ShoppingChoice {
            val start = kitchen.list.madeAgain(stillToEat.needs(), clock.instant(), today, startsOver = isListOver)
            val chosen = start.recipes.associateBy { it.recipeId }
            return start.copy(
                recipes =
                    recipes.mapNotNull { recipe ->
                        val old = chosen[recipe.id] ?: ChosenRecipe(recipe.id, halfServings = 0)
                        old
                            .copy(halfServings = edits.halfServings[recipe.id] ?: old.halfServings)
                            .takeIf { it.halfServings > 0 || it.plannedHalves > 0 }
                    },
                foods = start.foods.map { it.copy(isWanted = edits.wantedFoods[it.variantId] ?: it.isWanted) },
            )
        }

        private fun ShoppingNow.picking(
            edits: PickEdits,
            hasList: Boolean,
            changeFailed: Boolean,
        ): ShoppingState.Picking {
            val choice = choice(edits)
            val chosen = choice.recipes.associateBy { it.recipeId }
            // In the order in which they will be cooked.
            val inPlan =
                stillToEat
                    .needs()
                    .recipes.keys
                    .toList()
            val picked = recipes.map { PickedRecipe(it, chosen[it.id]?.halfServings ?: 0) }
            val (fromPlan, others) = picked.partition { it.recipe.id in inPlan }
            val toBuy = itemsOf(kitchen.copy(list = choice)).toBuy
            val variants = foods.flatMap { food -> food.variants.map { it.id to (food to it) } }.toMap()
            return ShoppingState.Picking(
                plannedMeals = stillToEat.size,
                fromPlan = fromPlan.sortedBy { inPlan.indexOf(it.recipe.id) },
                nextToThem =
                    choice.foods.mapNotNull { next ->
                        variants[next.variantId]?.let { (food, variant) ->
                            PickedFood(food, variant, next.plannedGrams, next.isWanted)
                        }
                    },
                others = others,
                thingsToBuy = toBuy.size,
                cost = costOf(toBuy)?.left,
                hasList = hasList,
                changeFailed = changeFailed,
            )
        }

        private fun ShoppingNow.listing(
            list: ShoppingChoice,
            undoable: ListChange?,
            changeFailed: Boolean,
        ): ShoppingState.Listing {
            val known = recipes.map { it.id }.toSet()
            val chosen = list.recipes.filter { it.halfServings > 0 && it.recipeId in known }
            val items = itemsOf(kitchen)
            return ShoppingState.Listing(
                recipes = chosen.size,
                halfServings = chosen.sumOf { it.halfServings },
                hasFoods = list.foods.any { it.isWanted },
                isOutdated = list.isOutdated(planned, entries),
                items = items,
                cost = costOf(items.toBuy),
                undoable = undoable,
                changeFailed = changeFailed,
            )
        }

        private fun ShoppingNow.costOf(items: List<ShoppingItem>): ListCost? {
            if (prices.isEmpty) return null
            val costs =
                items.mapNotNull { item ->
                    item.grams?.let { item to prices.costOf(Grocery(item.food, item.variant, it.toDouble())) }
                }
            val left = costs.filterNot { (item, _) -> item.isTicked }
            return ListCost(
                left = left.map { (_, paise) -> paise }.totalCost(),
                withoutPrice = left.filter { (_, paise) -> paise == null }.map { (item, _) -> item.food },
                ofFoods = costs.mapNotNull { (item, paise) -> paise?.let { item.food.id to it } }.toMap(),
            )
        }

        private class Undoable(
            val change: ListChange,
            val takeBack: (Kitchen) -> Kitchen,
        )

        @AssistedFactory
        interface Factory {
            fun create(
                recipeId: String?,
                servings: Int,
            ): ShoppingViewModel
        }

        companion object {
            private const val PAGE = "page"
            private const val EDITS = "edits"

            /** A week of lunch and dinner for two. */
            const val MOST_SERVINGS = 28
        }
    }
