package io.github.sameer745288.zorlift.data.database

import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.KitchenStatus
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.domain.food.ShopSection
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Progression
import io.github.sameer745288.zorlift.domain.training.SetType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

internal val Now: Instant = Instant.parse("2026-12-26T18:00:00Z")

internal val BenchPress =
    ExerciseEntity(
        id = "bench-press",
        name = "Bench press",
        equipmentGroup = EquipmentGroup.BARBELL,
        muscleGroup = MuscleGroup.CHEST,
        logType = LogType.WEIGHT_REPS,
        loadType = LoadType.EXTERNAL,
        perHand = false,
        steps = "Lower the bar to your chest.\nPress it up.",
        tip = null,
        needsText = null,
        demoId = "bench-press",
        position = 0,
        isBuiltIn = true,
        copiedFromId = null,
        archivedAt = null,
        createdAt = Now,
        updatedAt = Now,
    )

internal val PushA =
    RoutineEntity(id = "push-a", name = "Push A", position = 0, archivedAt = null, createdAt = Now, updatedAt = Now)

internal val PushABench =
    RoutineExerciseEntity(
        id = "push-a-bench",
        routineId = PushA.id,
        exerciseId = BenchPress.id,
        position = 0,
        sets = 4,
        repsMin = 6,
        repsMax = 8,
        secondsTarget = null,
        restSeconds = 150,
        startWeightGrams = 72_500,
        supersetGroup = null,
        progression = Progression.ADD_WEIGHT,
        weightStepGrams = null,
        createdAt = Now,
        updatedAt = Now,
    )

internal suspend fun ZorliftDatabase.logFirstSet() {
    exercises().insert(BenchPress)
    routines().insert(PushA)
    routines().insert(PushABench)
    workouts().insert(Workout)
    workouts().insert(WorkoutBench)
    workouts().insert(FirstSet)
}

internal val Workout =
    WorkoutSessionEntity(
        id = "workout",
        routineId = PushA.id,
        routineName = PushA.name,
        startedAt = Now,
        endedAt = null,
        localDate = LocalDate.parse("2026-12-26"),
        restEndsAt = null,
        note = null,
        updatedAt = Now,
    )

internal val WorkoutBench =
    SessionExerciseEntity(
        id = "workout-bench",
        sessionId = Workout.id,
        exerciseId = BenchPress.id,
        position = 0,
        sets = 4,
        repsMin = 6,
        repsMax = 8,
        secondsTarget = null,
        restSeconds = 150,
        startWeightGrams = 72_500,
        supersetGroup = null,
        swappedFromId = null,
        stepAnswer = null,
    )

internal val FirstSet =
    SetEntryEntity(
        id = "set-1",
        sessionExerciseId = WorkoutBench.id,
        position = 0,
        type = SetType.WORKING,
        weightGrams = 72_500,
        reps = 8,
        seconds = null,
        repsLeft = null,
        bodyweightGrams = null,
        confirmedAt = Now,
        updatedAt = Now,
    )

internal val PushPlan =
    PlanEntity(
        id = "plan",
        name = "Push only",
        startDate = LocalDate.parse("2026-12-21"),
        weeks = 8,
        isActive = true,
        archivedAt = null,
        createdAt = Now,
        updatedAt = Now,
    )

internal val MondayPush = PlanDayEntity(PushPlan.id, DayOfWeek.MONDAY, PushA.id)

internal val MovedPush =
    PlanChangeEntity(
        id = "change",
        planId = PushPlan.id,
        originalDate = LocalDate.parse("2026-12-21"),
        action = PlanAction.MOVED,
        newDate = LocalDate.parse("2026-12-23"),
        updatedAt = Now,
    )

/** Needs [PushA]. */
internal suspend fun ZorliftDatabase.insertPlan() {
    plans().save(PushPlan)
    plans().insert(listOf(MondayPush))
    plans().save(MovedPush)
}

internal val Usda = FoodSourceEntity("usda", "USDA FoodData Central", "CC0 1.0")

internal val Rice =
    FoodEntity(
        id = "rice",
        name = "Rice",
        otherNames = "chawal",
        detail = "White",
        diet = Diet.VEG,
        shopSection = ShopSection.DRY_GOODS,
        madeFromId = null,
        soldBy = null,
        soldGrams = null,
        sourceId = Usda.id,
        position = 0,
        isBuiltIn = true,
        copiedFromId = null,
        archivedAt = null,
        createdAt = Now,
        updatedAt = Now,
    )

internal val CookedRice =
    FoodVariantEntity(
        "rice-cooked",
        Rice.id,
        FoodForm.COOKED,
        NutritionColumns(1_300, 2_690, 28_170, fatMilligrams = null),
    )

internal val Katori = FoodPortionEntity(CookedRice.id, position = 0, name = "katori", plural = "katori", grams = 100)

internal val RiceForLunch =
    FoodEntryEntity(
        id = "lunch",
        localDate = LocalDate.parse("2026-12-26"),
        eatenAt = Now,
        meal = Meal.LUNCH,
        name = Rice.name,
        foodVariantId = CookedRice.id,
        grams = 200,
        recipeId = null,
        halfServings = null,
        nutrition = NutritionColumns(2_600, 5_380, 56_340, fatMilligrams = null),
        plannedMealId = null,
        paise = null,
        createdAt = Now,
        updatedAt = Now,
    )

internal val MorningWater =
    WaterEntryEntity(
        id = "morning-water",
        localDate = LocalDate.parse("2026-12-26"),
        drunkAt = Now,
        millilitres = 250,
        createdAt = Now,
        updatedAt = Now,
    )

internal val FirstTarget =
    NutritionTargetEntity(
        sinceDate = LocalDate.parse("2026-12-26"),
        kcal = 2_750,
        proteinGrams = 115,
        fatGrams = 75,
        waterMillilitres = null,
        updatedAt = Now,
    )

internal suspend fun ZorliftDatabase.insertFood() {
    food().save(Usda)
    food().save(Rice)
    food().save(CookedRice)
    food().insertPortions(listOf(Katori))
    food().save(RiceForLunch)
    food().save(FirstTarget)
}

internal val RicePrice =
    FoodPriceEntity(
        foodId = Rice.id,
        sinceDate = LocalDate.parse("2026-12-26"),
        paise = 6_000,
        unit = SaleUnit.WEIGHT,
        amount = 1_000,
        grams = 1_000,
        updatedAt = Now,
    )

internal val FirstBudget =
    FoodBudgetEntity(LocalDate.parse("2026-12-26"), rupeesAMonth = 3_600, DietFilter.VEGETARIAN, updatedAt = Now)

/** Needs [Rice]. */
internal suspend fun ZorliftDatabase.insertPrices() {
    food().save(listOf(RicePrice))
    food().save(FirstBudget)
}

internal val CurdRice =
    RecipeEntity(
        id = "curd-rice",
        name = "Curd rice",
        diet = Diet.VEG,
        servings = 2,
        minutes = 20,
        goodFor = listOf(Meal.LUNCH, Meal.DINNER),
        toTaste = "Salt",
        cookedGrams = null,
        position = 0,
        isSaved = true,
        isBuiltIn = true,
        copiedFromId = null,
        archivedAt = null,
        createdAt = Now,
        updatedAt = Now,
    )

internal val RiceInCurdRice =
    RecipeIngredientEntity(
        id = "curd-rice/rice-cooked",
        recipeId = CurdRice.id,
        position = 0,
        foodVariantId = CookedRice.id,
        grams = 400,
        soaksOvernight = false,
    )

internal val MashTheRice =
    RecipeStepEntity(CurdRice.id, position = 0, text = "Mash the rice.", minutes = null, uses = RiceInCurdRice.id)

internal val CurdRiceForDinner =
    RiceForLunch.copy(
        id = "dinner",
        meal = Meal.DINNER,
        name = CurdRice.name,
        foodVariantId = null,
        grams = null,
        recipeId = CurdRice.id,
        halfServings = 3,
    )

/** Needs [CookedRice]. */
internal suspend fun ZorliftDatabase.insertRecipe() {
    recipes().save(CurdRice)
    recipes().insertIngredients(listOf(RiceInCurdRice))
    recipes().insertSteps(listOf(MashTheRice))
    food().save(CurdRiceForDinner)
}

internal val RiceTwice =
    MealEntity(
        id = "rice-twice",
        name = "Rice and curd rice",
        goodFor = listOf(Meal.LUNCH, Meal.DINNER),
        position = 0,
        isBuiltIn = false,
        copiedFromId = null,
        archivedAt = null,
        createdAt = Now,
        updatedAt = Now,
    )

internal val RiceItem =
    MealItemEntity(
        id = "rice-twice/1",
        mealId = RiceTwice.id,
        position = 0,
        foodVariantId = CookedRice.id,
        grams = 100,
        recipeId = null,
        halfServings = null,
    )

internal val CurdRiceItem =
    MealItemEntity(
        id = "rice-twice/2",
        mealId = RiceTwice.id,
        position = 1,
        foodVariantId = null,
        grams = null,
        recipeId = CurdRice.id,
        halfServings = 1,
    )

internal val PlannedLunch =
    PlannedMealEntity(
        id = "planned-lunch",
        localDate = LocalDate.parse("2026-12-26"),
        slot = Meal.LUNCH,
        mealId = RiceTwice.id,
        recipeId = null,
        createdAt = Now,
        updatedAt = Now,
    )

internal val PlannedCurdRice =
    PlannedLunch.copy(
        id = "planned-dinner",
        localDate = LocalDate.parse("2026-12-27"),
        slot = Meal.DINNER,
        mealId = null,
        recipeId = CurdRice.id,
    )

/** Needs [CookedRice] and [CurdRice]. The lunch is eaten. */
internal suspend fun ZorliftDatabase.insertMeals() {
    meals().save(RiceTwice)
    meals().insertItems(listOf(RiceItem, CurdRiceItem))
    meals().insert(PlannedLunch)
    meals().insert(PlannedCurdRice)
    food().save(RiceForLunch.copy(plannedMealId = PlannedLunch.id))
}

internal val RiceAtHome = KitchenItemEntity(Rice.id, KitchenStatus.RUNNING_LOW, LocalDate.parse("2026-12-26"))

internal val ShoppingList = ShoppingListEntity(madeAt = Now, localDate = LocalDate.parse("2026-12-26"))

internal val BuyCurdRice = ShoppingRecipeEntity(CurdRice.id, halfServings = 4, plannedHalfServings = 2)

internal val BuyCookedRice = ShoppingFoodEntity(CookedRice.id, plannedGrams = 100, isWanted = true)

internal val RiceInTheBag = ShoppingItemEntity(Rice.id, isAdded = false, tickedGrams = 400)

/** Needs [CookedRice] and [CurdRice]. */
internal suspend fun ZorliftDatabase.insertKitchen() {
    kitchen().insertItems(listOf(RiceAtHome))
    kitchen().insertList(ShoppingList)
    kitchen().insertListRecipes(listOf(BuyCurdRice))
    kitchen().insertListFoods(listOf(BuyCookedRice))
    kitchen().insertListItems(listOf(RiceInTheBag))
}
