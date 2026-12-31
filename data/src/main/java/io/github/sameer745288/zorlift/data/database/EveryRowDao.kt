package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Query

/** Reads whole tables the way the app does, to find values that it could not show. */
internal data class RowCounts(
    val workouts: Int,
    val routines: Int,
    @ColumnInfo("weigh_ins") val weighIns: Int,
)

@Dao
internal interface EveryRowDao {
    @Query("SELECT * FROM exercise")
    suspend fun exercises(): List<ExerciseEntity>

    @Query("SELECT * FROM exercise_muscle")
    suspend fun exerciseMuscles(): List<ExerciseMuscleEntity>

    @Query("SELECT * FROM exercise_need")
    suspend fun exerciseNeeds(): List<ExerciseNeedEntity>

    @Query("SELECT * FROM owned_equipment")
    suspend fun ownedEquipment(): List<OwnedEquipmentEntity>

    @Query("SELECT * FROM routine")
    suspend fun routines(): List<RoutineEntity>

    @Query("SELECT * FROM routine_exercise")
    suspend fun routineExercises(): List<RoutineExerciseEntity>

    @Query("SELECT * FROM workout_session")
    suspend fun sessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM session_exercise")
    suspend fun sessionExercises(): List<SessionExerciseEntity>

    @Query("SELECT * FROM set_entry")
    suspend fun sets(): List<SetEntryEntity>

    @Query("SELECT * FROM body_measurement")
    suspend fun measurements(): List<BodyMeasurementEntity>

    @Query("SELECT * FROM `plan`")
    suspend fun plans(): List<PlanEntity>

    @Query("SELECT * FROM plan_day")
    suspend fun planDays(): List<PlanDayEntity>

    @Query("SELECT * FROM plan_change")
    suspend fun planChanges(): List<PlanChangeEntity>

    @Query("SELECT * FROM food_source")
    suspend fun foodSources(): List<FoodSourceEntity>

    @Query("SELECT * FROM food")
    suspend fun foods(): List<FoodEntity>

    @Query("SELECT * FROM food_variant")
    suspend fun foodVariants(): List<FoodVariantEntity>

    @Query("SELECT * FROM food_portion")
    suspend fun foodPortions(): List<FoodPortionEntity>

    @Query("SELECT * FROM food_entry")
    suspend fun foodEntries(): List<FoodEntryEntity>

    @Query("SELECT * FROM nutrition_target")
    suspend fun nutritionTargets(): List<NutritionTargetEntity>

    @Query("SELECT * FROM food_price")
    suspend fun foodPrices(): List<FoodPriceEntity>

    @Query("SELECT * FROM food_budget")
    suspend fun foodBudgets(): List<FoodBudgetEntity>

    @Query("SELECT * FROM water_entry")
    suspend fun water(): List<WaterEntryEntity>

    @Query("SELECT * FROM recipe")
    suspend fun recipes(): List<RecipeEntity>

    @Query("SELECT * FROM recipe_ingredient")
    suspend fun recipeIngredients(): List<RecipeIngredientEntity>

    @Query("SELECT * FROM recipe_step")
    suspend fun recipeSteps(): List<RecipeStepEntity>

    @Query("SELECT * FROM meal")
    suspend fun meals(): List<MealEntity>

    @Query("SELECT * FROM meal_item")
    suspend fun mealItems(): List<MealItemEntity>

    @Query("SELECT * FROM planned_meal")
    suspend fun plannedMeals(): List<PlannedMealEntity>

    @Query("SELECT * FROM kitchen_item")
    suspend fun kitchenItems(): List<KitchenItemEntity>

    @Query("SELECT * FROM shopping_list")
    suspend fun shoppingLists(): List<ShoppingListEntity>

    @Query("SELECT * FROM shopping_recipe")
    suspend fun shoppingRecipes(): List<ShoppingRecipeEntity>

    @Query("SELECT * FROM shopping_food")
    suspend fun shoppingFoods(): List<ShoppingFoodEntity>

    @Query("SELECT * FROM shopping_item")
    suspend fun shoppingItems(): List<ShoppingItemEntity>

    /** Counted the same way as in a backup. */
    @Query(
        """
        SELECT (SELECT COUNT(*) FROM workout_session WHERE ended_at IS NOT NULL) AS workouts,
            (SELECT COUNT(*) FROM routine WHERE archived_at IS NULL) AS routines,
            (SELECT COUNT(*) FROM body_measurement WHERE kind = 'WEIGHT') AS weigh_ins
        """,
    )
    suspend fun counts(): RowCounts
}
