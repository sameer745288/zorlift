package io.github.sameer745288.zorlift.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.sameer745288.zorlift.data.backup.BackupWriter
import io.github.sameer745288.zorlift.data.backup.FileBackupRepository
import io.github.sameer745288.zorlift.data.backup.FileExportRepository
import io.github.sameer745288.zorlift.data.body.RoomBodyRepository
import io.github.sameer745288.zorlift.data.catalogue.CataloguePlanRepository
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.food.RoomBudgetRepository
import io.github.sameer745288.zorlift.data.food.RoomFoodDiaryRepository
import io.github.sameer745288.zorlift.data.food.RoomFoodRepository
import io.github.sameer745288.zorlift.data.food.RoomKitchenRepository
import io.github.sameer745288.zorlift.data.food.RoomMealPlanRepository
import io.github.sameer745288.zorlift.data.food.RoomMealRepository
import io.github.sameer745288.zorlift.data.food.RoomPriceRepository
import io.github.sameer745288.zorlift.data.food.RoomRecipeRepository
import io.github.sameer745288.zorlift.data.food.RoomTargetRepository
import io.github.sameer745288.zorlift.data.food.RoomWaterRepository
import io.github.sameer745288.zorlift.data.planning.RoomPlanRepository
import io.github.sameer745288.zorlift.data.settings.DataStoreCookingRepository
import io.github.sameer745288.zorlift.data.settings.DataStoreReminderRepository
import io.github.sameer745288.zorlift.data.settings.DataStoreSettingsRepository
import io.github.sameer745288.zorlift.data.training.RoomEquipmentRepository
import io.github.sameer745288.zorlift.data.training.RoomExerciseRepository
import io.github.sameer745288.zorlift.data.training.RoomHistoryRepository
import io.github.sameer745288.zorlift.data.training.RoomNextStepRepository
import io.github.sameer745288.zorlift.data.training.RoomRoutineRepository
import io.github.sameer745288.zorlift.data.training.RoomWorkoutRepository
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.backup.ExportRepository
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.CookingRepository
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.MealRepository
import io.github.sameer745288.zorlift.domain.food.PriceRepository
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.WaterRepository
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.ReadyPlanRepository
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.NextStepRepository
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Singleton

/** Such as "0.1.0". */
data class AppVersion(
    val name: String,
)

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    /** For what takes longer than a frame. */
    @Provides
    fun work(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    fun clock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): ZorliftDatabase = ZorliftDatabase.open(context)

    @Provides
    @Singleton
    fun backups(
        @ApplicationContext context: Context,
        database: ZorliftDatabase,
        clock: Clock,
        version: AppVersion,
        exercises: RoomExerciseRepository,
        foods: RoomFoodRepository,
        recipes: RoomRecipeRepository,
        meals: RoomMealRepository,
    ): BackupRepository =
        FileBackupRepository(context, database, BackupWriter(database, version.name, clock)) {
            exercises.updateAgain()
            foods.updateAgain()
            recipes.updateAgain()
            meals.updateAgain()
        }

    @Provides
    fun exports(
        @ApplicationContext context: Context,
        database: ZorliftDatabase,
    ): ExportRepository = FileExportRepository(context, database)

    @Provides
    @Singleton
    fun settings(
        @ApplicationContext context: Context,
    ): SettingsRepository = DataStoreSettingsRepository(context)

    @Provides
    @Singleton
    fun reminders(
        @ApplicationContext context: Context,
    ): ReminderRepository = DataStoreReminderRepository(context)

    @Provides
    fun version(
        @ApplicationContext context: Context,
    ): AppVersion =
        AppVersion(
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
                .orEmpty(),
        )

    @Provides
    @Singleton
    fun workouts(
        database: ZorliftDatabase,
        clock: Clock,
    ): WorkoutRepository = RoomWorkoutRepository(database, clock)

    @Provides
    @Singleton
    fun body(
        database: ZorliftDatabase,
        clock: Clock,
    ): BodyRepository = RoomBodyRepository(database, clock)

    @Provides
    @Singleton
    fun roomFoods(
        @ApplicationContext context: Context,
        database: ZorliftDatabase,
        clock: Clock,
    ): RoomFoodRepository = RoomFoodRepository(context, database, clock)

    @Provides
    fun foods(room: RoomFoodRepository): FoodRepository = room

    @Provides
    @Singleton
    fun roomRecipes(
        @ApplicationContext context: Context,
        database: ZorliftDatabase,
        clock: Clock,
        foods: RoomFoodRepository,
    ): RoomRecipeRepository = RoomRecipeRepository(context, database, clock, foods)

    @Provides
    fun recipes(room: RoomRecipeRepository): RecipeRepository = room

    @Provides
    @Singleton
    fun roomMeals(
        @ApplicationContext context: Context,
        database: ZorliftDatabase,
        clock: Clock,
        foods: RoomFoodRepository,
        recipes: RoomRecipeRepository,
    ): RoomMealRepository = RoomMealRepository(context, database, clock, foods, recipes)

    @Provides
    fun meals(room: RoomMealRepository): MealRepository = room

    @Provides
    @Singleton
    fun mealPlan(
        database: ZorliftDatabase,
        clock: Clock,
        meals: RoomMealRepository,
        recipes: RoomRecipeRepository,
    ): MealPlanRepository = RoomMealPlanRepository(database, clock, meals, recipes)

    @Provides
    @Singleton
    fun kitchen(database: ZorliftDatabase): KitchenRepository = RoomKitchenRepository(database)

    @Provides
    @Singleton
    fun cooking(
        @ApplicationContext context: Context,
    ): CookingRepository = DataStoreCookingRepository(context)

    @Provides
    @Singleton
    fun foodDiary(
        database: ZorliftDatabase,
        clock: Clock,
    ): FoodDiaryRepository = RoomFoodDiaryRepository(database, clock)

    @Provides
    @Singleton
    fun water(
        database: ZorliftDatabase,
        clock: Clock,
    ): WaterRepository = RoomWaterRepository(database, clock)

    @Provides
    @Singleton
    fun prices(
        database: ZorliftDatabase,
        clock: Clock,
    ): PriceRepository = RoomPriceRepository(database, clock)

    @Provides
    @Singleton
    fun budget(
        database: ZorliftDatabase,
        clock: Clock,
    ): BudgetRepository = RoomBudgetRepository(database, clock)

    @Provides
    @Singleton
    fun targets(
        database: ZorliftDatabase,
        clock: Clock,
    ): TargetRepository = RoomTargetRepository(database, clock)

    @Provides
    @Singleton
    fun history(
        database: ZorliftDatabase,
        clock: Clock,
    ): HistoryRepository = RoomHistoryRepository(database, clock)

    @Provides
    @Singleton
    fun nextSteps(
        database: ZorliftDatabase,
        clock: Clock,
        settings: SettingsRepository,
    ): NextStepRepository = RoomNextStepRepository(database, clock, settings.units)

    @Provides
    @Singleton
    fun plans(
        database: ZorliftDatabase,
        clock: Clock,
    ): PlanRepository = RoomPlanRepository(database, clock)

    @Provides
    fun readyPlans(
        @ApplicationContext context: Context,
        exercises: ExerciseRepository,
    ): ReadyPlanRepository = CataloguePlanRepository(context, exercises)

    @Provides
    @Singleton
    fun routines(
        database: ZorliftDatabase,
        clock: Clock,
    ): RoutineRepository = RoomRoutineRepository(database, clock)

    @Provides
    @Singleton
    fun equipment(database: ZorliftDatabase): EquipmentRepository = RoomEquipmentRepository(database)

    @Provides
    @Singleton
    fun roomExercises(
        @ApplicationContext context: Context,
        database: ZorliftDatabase,
        clock: Clock,
    ): RoomExerciseRepository = RoomExerciseRepository(context, database, clock)

    @Provides
    fun exercises(room: RoomExerciseRepository): ExerciseRepository = room
}
