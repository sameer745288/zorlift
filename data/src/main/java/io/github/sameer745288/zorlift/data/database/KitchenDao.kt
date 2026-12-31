package io.github.sameer745288.zorlift.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

@Dao
interface KitchenDao {
    @Query("SELECT * FROM kitchen_item ORDER BY food_id")
    suspend fun items(): List<KitchenItemEntity>

    @Query("DELETE FROM kitchen_item")
    suspend fun deleteItems()

    @Insert
    suspend fun insertItems(rows: List<KitchenItemEntity>)

    @Query("SELECT * FROM shopping_list")
    suspend fun list(): ShoppingListEntity?

    @Query("DELETE FROM shopping_list")
    suspend fun deleteList()

    @Insert
    suspend fun insertList(list: ShoppingListEntity)

    @Query("SELECT * FROM shopping_recipe ORDER BY recipe_id")
    suspend fun listRecipes(): List<ShoppingRecipeEntity>

    @Query("DELETE FROM shopping_recipe")
    suspend fun deleteListRecipes()

    @Insert
    suspend fun insertListRecipes(rows: List<ShoppingRecipeEntity>)

    @Query("SELECT * FROM shopping_food ORDER BY food_variant_id")
    suspend fun listFoods(): List<ShoppingFoodEntity>

    @Query("DELETE FROM shopping_food")
    suspend fun deleteListFoods()

    @Insert
    suspend fun insertListFoods(rows: List<ShoppingFoodEntity>)

    @Query("SELECT * FROM shopping_item ORDER BY food_id")
    suspend fun listItems(): List<ShoppingItemEntity>

    @Query("DELETE FROM shopping_item")
    suspend fun deleteListItems()

    @Insert
    suspend fun insertListItems(rows: List<ShoppingItemEntity>)
}
