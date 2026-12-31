package io.github.sameer745288.zorlift.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.sameer745288.zorlift.domain.food.Meal
import java.time.Instant
import java.time.LocalDate

@Dao
interface MealDao {
    @Upsert
    suspend fun save(meal: MealEntity)

    @Insert
    suspend fun insertItems(items: List<MealItemEntity>)

    @Query("DELETE FROM meal_item WHERE meal_id = :mealId")
    suspend fun deleteItems(mealId: String)

    @Query("SELECT * FROM meal WHERE id = :id")
    suspend fun byId(id: String): MealEntity?

    /** Also the archived ones. */
    @Query("SELECT * FROM meal ORDER BY is_built_in, position, name")
    suspend fun all(): List<MealEntity>

    @Query("SELECT * FROM meal_item ORDER BY meal_id, position")
    suspend fun items(): List<MealItemEntity>

    /** Only an own one. Returns how many there were. */
    @Query("UPDATE meal SET archived_at = :now, updated_at = :now WHERE id = :id AND is_built_in = 0")
    suspend fun archive(
        id: String,
        now: Instant,
    ): Int

    @Insert
    suspend fun insert(planned: PlannedMealEntity)

    @Query("SELECT * FROM planned_meal WHERE local_date >= :date ORDER BY local_date")
    suspend fun plannedSince(date: LocalDate): List<PlannedMealEntity>

    @Query("SELECT * FROM planned_meal WHERE local_date = :date AND slot = :slot")
    suspend fun plannedFor(
        date: LocalDate,
        slot: Meal,
    ): PlannedMealEntity?

    @Query("SELECT EXISTS (SELECT 1 FROM food_entry WHERE planned_meal_id = :plannedId)")
    suspend fun isEaten(plannedId: String): Boolean

    /** Not when it is eaten. Returns how many there were. */
    @Query(
        """
        DELETE FROM planned_meal
        WHERE id = :id AND id NOT IN (SELECT planned_meal_id FROM food_entry WHERE planned_meal_id IS NOT NULL)
        """,
    )
    suspend fun deletePlanned(id: String): Int

    /** Except where it was eaten. */
    @Query(
        """
        DELETE FROM planned_meal
        WHERE meal_id = :mealId AND local_date >= :date
            AND id NOT IN (SELECT planned_meal_id FROM food_entry WHERE planned_meal_id IS NOT NULL)
        """,
    )
    suspend fun takeOffPlan(
        mealId: String,
        date: LocalDate,
    )
}
