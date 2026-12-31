package io.github.sameer745288.zorlift.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import java.time.Instant
import java.time.LocalDate

@Dao
interface FoodDao {
    @Upsert
    suspend fun save(source: FoodSourceEntity)

    @Upsert
    suspend fun save(food: FoodEntity)

    @Upsert
    suspend fun save(variant: FoodVariantEntity)

    @Insert
    suspend fun insertPortions(portions: List<FoodPortionEntity>)

    @Query("DELETE FROM food_portion WHERE food_variant_id = :variantId")
    suspend fun deletePortions(variantId: String)

    @Query("SELECT * FROM food_source")
    suspend fun sources(): List<FoodSourceEntity>

    /** Also the archived ones. */
    @Query("SELECT * FROM food WHERE is_built_in = 1")
    suspend fun builtIn(): List<FoodEntity>

    @Query("SELECT * FROM food WHERE archived_at IS NULL ORDER BY is_built_in, position, name")
    suspend fun library(): List<FoodEntity>

    @Query("SELECT * FROM food_variant")
    suspend fun variants(): List<FoodVariantEntity>

    @Query("SELECT * FROM food_portion ORDER BY food_variant_id, position")
    suspend fun portions(): List<FoodPortionEntity>

    @Query("SELECT * FROM food_entry WHERE local_date >= :date ORDER BY local_date, eaten_at, created_at")
    suspend fun entriesSince(date: LocalDate): List<FoodEntryEntity>

    @Query("SELECT created_at FROM food_entry WHERE id = :id")
    suspend fun createdAt(id: String): Instant?

    @Query("SELECT EXISTS (SELECT 1 FROM planned_meal WHERE id = :id)")
    suspend fun isPlanned(id: String): Boolean

    @Upsert
    suspend fun save(entry: FoodEntryEntity)

    /** Returns how many there were. */
    @Query("DELETE FROM food_entry WHERE id IN (:ids)")
    suspend fun deleteEntries(ids: List<String>): Int

    @Query("SELECT * FROM water_entry WHERE local_date >= :date ORDER BY local_date, drunk_at, created_at")
    suspend fun waterSince(date: LocalDate): List<WaterEntryEntity>

    @Query("SELECT created_at FROM water_entry WHERE id = :id")
    suspend fun waterCreatedAt(id: String): Instant?

    @Upsert
    suspend fun save(water: WaterEntryEntity)

    /** Returns how many there were. */
    @Query("DELETE FROM water_entry WHERE id = :id")
    suspend fun deleteWater(id: String): Int

    @Query("SELECT * FROM nutrition_target ORDER BY since_date")
    suspend fun targets(): List<NutritionTargetEntity>

    @Upsert
    suspend fun save(target: NutritionTargetEntity)

    @Query("SELECT * FROM food_price ORDER BY since_date, food_id")
    suspend fun prices(): List<FoodPriceEntity>

    @Upsert
    suspend fun save(prices: List<FoodPriceEntity>)

    /** Also the earlier ones. Returns how many there were. */
    @Query("DELETE FROM food_price WHERE food_id = :foodId")
    suspend fun deletePrices(foodId: String): Int

    @Query("SELECT * FROM food_budget ORDER BY since_date")
    suspend fun budgets(): List<FoodBudgetEntity>

    @Upsert
    suspend fun save(budget: FoodBudgetEntity)
}
