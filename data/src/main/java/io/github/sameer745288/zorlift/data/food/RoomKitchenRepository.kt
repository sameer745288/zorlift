package io.github.sameer745288.zorlift.data.food

import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.KitchenItemEntity
import io.github.sameer745288.zorlift.data.database.ShoppingFoodEntity
import io.github.sameer745288.zorlift.data.database.ShoppingItemEntity
import io.github.sameer745288.zorlift.data.database.ShoppingListEntity
import io.github.sameer745288.zorlift.data.database.ShoppingRecipeEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.ChosenFood
import io.github.sameer745288.zorlift.domain.food.ChosenRecipe
import io.github.sameer745288.zorlift.domain.food.Kitchen
import io.github.sameer745288.zorlift.domain.food.KitchenFood
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.ListedFood
import io.github.sameer745288.zorlift.domain.food.ShoppingChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomKitchenRepository(
    private val database: ZorliftDatabase,
) : KitchenRepository {
    private val dao = database.kitchen()

    override val kitchen: Flow<Kitchen> =
        database.invalidationTracker
            .createFlow("kitchen_item", "shopping_list", "shopping_recipe", "shopping_food", "shopping_item")
            .map { database.withReadTransaction { read() } }
            .distinctUntilChanged()

    override suspend fun change(change: (Kitchen) -> Kitchen): Boolean =
        try {
            // Reads in the same transaction, so that two quick ticks both count.
            database.withWriteTransaction {
                val before = read()
                val after = change(before)
                if (after.foods != before.foods) {
                    dao.deleteItems()
                    dao.insertItems(after.foods.map { KitchenItemEntity(it.foodId, it.status, it.since) })
                }
                if (after.list != before.list) write(after.list)
            }
            true
        } catch (_: SQLException) {
            false
        }

    private suspend fun read(): Kitchen {
        val foods = dao.items().map { KitchenFood(it.foodId, it.status, it.sinceDate) }
        val list = dao.list() ?: return Kitchen(foods)
        return Kitchen(
            foods = foods,
            list =
                ShoppingChoice(
                    madeAt = list.madeAt,
                    madeOn = list.localDate,
                    recipes =
                        dao.listRecipes().map { ChosenRecipe(it.recipeId, it.halfServings, it.plannedHalfServings) },
                    foods = dao.listFoods().map { ChosenFood(it.foodVariantId, it.plannedGrams, it.isWanted) },
                    items = dao.listItems().map { ListedFood(it.foodId, it.isAdded, it.tickedGrams) },
                ),
        )
    }

    private suspend fun write(list: ShoppingChoice?) {
        dao.deleteList()
        dao.deleteListRecipes()
        dao.deleteListFoods()
        dao.deleteListItems()
        if (list == null) return
        dao.insertList(ShoppingListEntity(list.madeAt, list.madeOn))
        dao.insertListRecipes(
            list.recipes.map { ShoppingRecipeEntity(it.recipeId, it.halfServings, it.plannedHalves) },
        )
        dao.insertListFoods(list.foods.map { ShoppingFoodEntity(it.variantId, it.plannedGrams, it.isWanted) })
        dao.insertListItems(list.items.map { ShoppingItemEntity(it.foodId, it.isAdded, it.tickedGrams) })
    }
}
