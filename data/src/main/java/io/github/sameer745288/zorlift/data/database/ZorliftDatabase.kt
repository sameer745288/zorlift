package io.github.sameer745288.zorlift.data.database

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL

@Database(
    version = ZorliftDatabase.VERSION,
    entities = [
        ExerciseEntity::class,
        ExerciseMuscleEntity::class,
        ExerciseNeedEntity::class,
        OwnedEquipmentEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        BodyMeasurementEntity::class,
        WorkoutSessionEntity::class,
        SessionExerciseEntity::class,
        SetEntryEntity::class,
        PlanEntity::class,
        PlanDayEntity::class,
        PlanChangeEntity::class,
        FoodSourceEntity::class,
        FoodEntity::class,
        FoodVariantEntity::class,
        FoodPortionEntity::class,
        FoodEntryEntity::class,
        NutritionTargetEntity::class,
        WaterEntryEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        RecipeStepEntity::class,
        MealEntity::class,
        MealItemEntity::class,
        PlannedMealEntity::class,
        KitchenItemEntity::class,
        ShoppingListEntity::class,
        ShoppingRecipeEntity::class,
        ShoppingFoodEntity::class,
        ShoppingItemEntity::class,
        FoodPriceEntity::class,
        FoodBudgetEntity::class,
    ],
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5, spec = SuggestMoreWeight::class),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9),
        AutoMigration(from = 9, to = 10),
        AutoMigration(from = 10, to = 11),
        AutoMigration(from = 11, to = 12),
    ],
)
@ColumnTypeConverters(Converters::class)
abstract class ZorliftDatabase : RoomDatabase() {
    abstract fun exercises(): ExerciseDao

    abstract fun routines(): RoutineDao

    abstract fun workouts(): WorkoutDao

    abstract fun body(): BodyDao

    abstract fun plans(): PlanDao

    abstract fun food(): FoodDao

    abstract fun recipes(): RecipeDao

    abstract fun meals(): MealDao

    abstract fun kitchen(): KitchenDao

    internal abstract fun everyRow(): EveryRowDao

    companion object {
        const val VERSION = 12
        const val FILE_NAME = "zorlift.db"

        /** Without a migration this fails instead of erasing data. Never add a destructive fallback. */
        fun open(context: Context): ZorliftDatabase =
            Room
                .databaseBuilder<ZorliftDatabase>(context, FILE_NAME)
                .setDriver(AndroidSQLiteDriver())
                .build()

        /** An empty database that is gone once it is closed. */
        internal fun inMemory(context: Context): ZorliftDatabase =
            Room
                .inMemoryDatabaseBuilder<ZorliftDatabase>(context)
                .setDriver(AndroidSQLiteDriver())
                .build()
    }
}

/** Until now nobody could choose a progression, so lifts with a weight start with the usual one. */
internal class SuggestMoreWeight : AutoMigrationSpec {
    override suspend fun onPostMigrate(connection: SQLiteConnection) =
        connection.execSQL(
            """
            UPDATE routine_exercise SET progression = 'ADD_WEIGHT' WHERE exercise_id IN (
                SELECT id FROM exercise WHERE log_type = 'WEIGHT_REPS' AND load_type = 'EXTERNAL'
            )
            """,
        )
}
