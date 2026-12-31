package io.github.sameer745288.zorlift.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.body.BodyScreen
import io.github.sameer745288.zorlift.budget.BudgetScreen
import io.github.sameer745288.zorlift.budget.DayScreen
import io.github.sameer745288.zorlift.budget.PriceScreen
import io.github.sameer745288.zorlift.budget.PricesScreen
import io.github.sameer745288.zorlift.designsystem.Page
import io.github.sameer745288.zorlift.designsystem.ZorliftTab
import io.github.sameer745288.zorlift.designsystem.ZorliftTabBar
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.equipment.EquipmentScreen
import io.github.sameer745288.zorlift.exercise.ExerciseFormScreen
import io.github.sameer745288.zorlift.exercise.ExerciseScreen
import io.github.sameer745288.zorlift.exercise.LibraryScreen
import io.github.sameer745288.zorlift.goal.GoalScreen
import io.github.sameer745288.zorlift.history.HistoryScreen
import io.github.sameer745288.zorlift.history.PastWorkoutScreen
import io.github.sameer745288.zorlift.home.HomeScreen
import io.github.sameer745288.zorlift.insights.InsightsScreen
import io.github.sameer745288.zorlift.licences.LicenceScreen
import io.github.sameer745288.zorlift.licences.LicencesScreen
import io.github.sameer745288.zorlift.licences.Work
import io.github.sameer745288.zorlift.meals.ChooseMealScreen
import io.github.sameer745288.zorlift.meals.MealEditorScreen
import io.github.sameer745288.zorlift.meals.MealWeekScreen
import io.github.sameer745288.zorlift.meals.PlanPlace
import io.github.sameer745288.zorlift.meals.PlannedMealScreen
import io.github.sameer745288.zorlift.nutrition.AddFoodScreen
import io.github.sameer745288.zorlift.nutrition.FoodAmountScreen
import io.github.sameer745288.zorlift.nutrition.FoodWeekScreen
import io.github.sameer745288.zorlift.nutrition.LoggedFoodScreen
import io.github.sameer745288.zorlift.nutrition.LoggedMealScreen
import io.github.sameer745288.zorlift.nutrition.NewFoodScreen
import io.github.sameer745288.zorlift.nutrition.NutritionScreen
import io.github.sameer745288.zorlift.nutrition.TargetsScreen
import io.github.sameer745288.zorlift.nutrition.WaterScreen
import io.github.sameer745288.zorlift.planner.FirstPlanScreen
import io.github.sameer745288.zorlift.planner.PlanBuilderScreen
import io.github.sameer745288.zorlift.planner.PlannerScreen
import io.github.sameer745288.zorlift.planner.PlansScreen
import io.github.sameer745288.zorlift.planner.WeeklyPlanScreen
import io.github.sameer745288.zorlift.profile.NameScreen
import io.github.sameer745288.zorlift.profile.ProfileScreen
import io.github.sameer745288.zorlift.profile.RestoreScreen
import io.github.sameer745288.zorlift.profile.SettingsScreen
import io.github.sameer745288.zorlift.profile.UnitsScreen
import io.github.sameer745288.zorlift.progress.ProgressScreen
import io.github.sameer745288.zorlift.progress.RecordsScreen
import io.github.sameer745288.zorlift.recipe.CookScreen
import io.github.sameer745288.zorlift.recipe.RecipeEditorScreen
import io.github.sameer745288.zorlift.recipe.RecipeScreen
import io.github.sameer745288.zorlift.recipe.RecipesScreen
import io.github.sameer745288.zorlift.reminders.AskAboutRemindersScreen
import io.github.sameer745288.zorlift.reminders.FoodMessagesScreen
import io.github.sameer745288.zorlift.reminders.RemindersScreen
import io.github.sameer745288.zorlift.reminders.TrainingMessagesScreen
import io.github.sameer745288.zorlift.routine.RoutineEditorState
import io.github.sameer745288.zorlift.routine.RoutineScreen
import io.github.sameer745288.zorlift.shopping.FindFoodFor
import io.github.sameer745288.zorlift.shopping.FindFoodScreen
import io.github.sameer745288.zorlift.shopping.KitchenScreen
import io.github.sameer745288.zorlift.shopping.ShoppingScreen
import io.github.sameer745288.zorlift.welcome.WelcomeScreen
import io.github.sameer745288.zorlift.workout.FinishedScreen
import io.github.sameer745288.zorlift.workout.LiveWorkoutScreen
import io.github.sameer745288.zorlift.workout.PickExerciseScreen
import io.github.sameer745288.zorlift.workout.RecoverScreen
import io.github.sameer745288.zorlift.workout.SwapScreen
import io.github.sameer745288.zorlift.workout.WorkoutHomeScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import io.github.sameer745288.zorlift.designsystem.R as DesignR

@Serializable
data object Home : NavKey

@Serializable
data object WorkoutHome : NavKey

@Serializable
data object Library : NavKey

@Serializable
data object CreateExercise : NavKey

@Serializable
data class EditExercise(
    val exerciseId: String,
) : NavKey

@Serializable
data object History : NavKey

@Serializable
data class PastWorkout(
    val id: String,
) : NavKey

@Serializable
data object Planner : NavKey

@Serializable
data class WeeklyPlan(
    /** What the week starts as, at the first start. */
    val readyPlanId: String? = null,
) : NavKey

@Serializable
data object Plans : NavKey

@Serializable
data class BuildPlan(
    /** Null makes a new one. */
    val planId: String? = null,
    /** What a new one starts as. */
    val readyPlanId: String? = null,
) : NavKey

@Serializable
data object Nutrition : NavKey

@Serializable
data object SetTargets : NavKey

@Serializable
data object WaterToday : NavKey

@Serializable
data object WeekInFood : NavKey

@Serializable
data object Recipes : NavKey

@Serializable
data class Shopping(
    /** Goes on the list. */
    val recipeId: String? = null,
    val servings: Int = 0,
) : NavKey

/** What is at home. */
@Serializable
data object YourKitchen : NavKey

@Serializable
data class FindFood(
    val purpose: FindFoodFor,
) : NavKey

@Serializable
data object Budget : NavKey

/** What a day could look like for that. */
@Serializable
data object BudgetDay : NavKey

/** What the user paid for food. */
@Serializable
data object FoodPrices : NavKey

@Serializable
data class PriceOf(
    val foodId: String,
) : NavKey

/** One serving of the chosen one goes on the plan. */
@Serializable
data class PlanRecipe(
    val place: PlanPlace,
) : NavKey

@Serializable
data class OpenRecipe(
    val id: String,
    /** Null when the user did not come from a meal. */
    val meal: Meal? = null,
    /** Null when it is not opened to plan it. */
    val planFor: PlanPlace? = null,
) : NavKey

@Serializable
data class EditRecipe(
    /** Null makes a new one, and a recipe of the app an own version of it. */
    val recipeId: String? = null,
    /** Null when the user did not come from a meal. */
    val meal: Meal? = null,
    /** Null when it is not made to plan it. */
    val planFor: PlanPlace? = null,
) : NavKey

@Serializable
data class Cook(
    val recipeId: String,
    val people: Int,
    val meal: Meal?,
) : NavKey

/** One meal of today. */
@Serializable
data class LoggedMeal(
    val meal: Meal,
) : NavKey

@Serializable
data object MealsThisWeek : NavKey

@Serializable
data class ChooseMeal(
    val place: PlanPlace,
) : NavKey

/** Nothing starts a new meal. */
@Serializable
data class EditMeal(
    /** Null when it is not made for a place on the plan. */
    val place: PlanPlace?,
    val mealId: String? = null,
) : NavKey

@Serializable
data class OpenPlannedMeal(
    val place: PlanPlace,
) : NavKey

/** Something in a meal of today. */
@Serializable
data class CorrectFood(
    val entryId: String,
) : NavKey

@Serializable
data class AddFood(
    /** Null when the clock has to guess it. */
    val meal: Meal? = null,
) : NavKey

@Serializable
data class FoodAmount(
    val foodId: String,
    val meal: Meal,
) : NavKey

@Serializable
data class CreateFood(
    /** What the user searched for. */
    val name: String,
) : NavKey

@Serializable
data object Profile : NavKey

@Serializable
data class Body(
    val startsAdding: Boolean = false,
) : NavKey

@Serializable
data object Licences : NavKey

@Serializable
data class LicenceOf(
    val work: Work,
) : NavKey

@Serializable
data object Welcome : NavKey

@Serializable
data object YourName : NavKey

@Serializable
data object Insights : NavKey

@Serializable
data object Records : NavKey

@Serializable
data class ChooseEquipment(
    val isFirstStart: Boolean = false,
) : NavKey

@Serializable
data object FirstPlan : NavKey

@Serializable
data class ChooseGoal(
    val isFirstStart: Boolean = false,
) : NavKey

@Serializable
data class Progress(
    val exerciseId: String,
    /** From the summary of a workout that is not saved yet. */
    val withOpenWorkout: Boolean = false,
) : NavKey

@Serializable
data class Settings(
    /** A backup to ask about, after another file could not be restored. */
    val backup: String? = null,
) : NavKey

@Serializable
data object ChooseReminders : NavKey

/** What the reminders look like. */
@Serializable
data object TrainingMessages : NavKey

@Serializable
data object FoodMessages : NavKey

@Serializable
data object AskAboutReminders : NavKey

@Serializable
data object ChooseUnits : NavKey

@Serializable
data class Restore(
    val backup: String,
) : NavKey

@Serializable
data class ExerciseDemo(
    val exerciseId: String,
    /** Not from within a routine or a workout, where a second routine would only confuse. */
    val canAddToRoutine: Boolean = false,
) : NavKey

@Serializable
data class EditRoutine(
    /** Null makes a new one. */
    val routineId: String?,
    /** An exercise to start with, or to add at the end. */
    val addingId: String? = null,
    /** Only changes the targets of this exercise, which is a place in the routine. */
    val targetsOf: String? = null,
    /** Only adds exercises. */
    val isPicking: Boolean = false,
) : NavKey

@Serializable
data object LiveWorkout : NavKey

@Serializable
data class PickExercise(
    /** Otherwise the exercise is added to the open workout. */
    val startsWorkout: Boolean,
) : NavKey

@Serializable
data class SwapExercise(
    /** The place in the workout, not the exercise in the library. */
    val id: String,
) : NavKey

@Serializable
data object FinishedWorkout : NavKey

@Serializable
data class Recover(
    val wasClosed: Boolean,
) : NavKey

@Composable
fun ZorliftNavigation(
    /** Only looked at when the app opens. */
    isNew: Boolean,
    /** Screens that something outside the app asks for, such as a reminder. */
    arrivals: Flow<NavKey>,
    modifier: Modifier = Modifier,
) {
    // One call for both, or the screens would start over as soon as the user is no longer new.
    val backStack = rememberNavBackStack(*if (isNew) arrayOf(Home, Welcome) else arrayOf(Home))
    LaunchedEffect(arrivals) {
        arrivals.collect {
            // On top of whatever is open, because that can hold something unsaved.
            backStack.remove(it)
            backStack.add(it)
        }
    }
    val tab = backStack.lastOrNull()?.tab
    // The colour behind the round corners of the tab bar.
    Surface(modifier) {
        Column {
            Screens(
                backStack = backStack,
                modifier =
                    Modifier.weight(1f).consumeWindowInsets(
                        if (tab == null) WindowInsets() else WindowInsets.navigationBars,
                    ),
            )
            if (tab != null) Tabs(tab, onSelect = backStack::switchTo)
        }
    }
}

private enum class Tab { HOME, WORKOUT, NUTRITION, PLANNER, PROFILE }

/** Null on a screen that needs the whole phone, such as a workout. */
private val NavKey.tab: Tab?
    get() =
        when (this) {
            Home -> Tab.HOME
            WorkoutHome, Library, History, Plans -> Tab.WORKOUT
            Nutrition -> Tab.NUTRITION
            Planner -> Tab.PLANNER
            Profile, Insights, Records, is Settings -> Tab.PROFILE
            else -> null
        }

@Composable
private fun Tabs(
    selected: Tab,
    onSelect: (Tab) -> Unit,
) = ZorliftTabBar(
    tabs =
        listOf(
            ZorliftTab(stringResource(R.string.home_title), DesignR.drawable.ic_tab_home),
            ZorliftTab(stringResource(R.string.workout_title), DesignR.drawable.ic_tab_workout),
            ZorliftTab(stringResource(R.string.nutrition_title), DesignR.drawable.ic_tab_nutrition),
            ZorliftTab(stringResource(R.string.planner_title), DesignR.drawable.ic_tab_planner),
            ZorliftTab(stringResource(R.string.profile_title), DesignR.drawable.ic_tab_profile),
        ),
    selected = selected.ordinal,
    onSelect = { onSelect(Tab.entries[it]) },
)

/** Home stays at the bottom, so that Back always leads there before it leaves the app. */
private fun NavBackStack<NavKey>.switchTo(tab: Tab) {
    while (size > 1) removeAt(lastIndex)
    when (tab) {
        Tab.HOME -> {}

        Tab.WORKOUT -> {
            add(WorkoutHome)
        }

        Tab.NUTRITION -> {
            add(Nutrition)
        }

        Tab.PLANNER -> {
            add(Planner)
        }

        Tab.PROFILE -> {
            add(Profile)
        }
    }
}

@Composable
private fun Screens(
    backStack: NavBackStack<NavKey>,
    modifier: Modifier,
) {
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { backStack.removeLastOrNull() },
        // Each screen keeps its scroll position and its view model for as long as it is on the stack.
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
                remember { NavEntryDecorator<NavKey> { entry -> Page { entry.Content() } } },
            ),
        entryProvider =
            entryProvider {
                entry<Home> { key ->
                    HomeScreen(
                        onWorkout = { backStack.open(LiveWorkout, from = key) },
                        onAskAboutOpen = { wasClosed -> backStack.open(Recover(wasClosed), from = key) },
                        onNewRoutine = { backStack.open(EditRoutine(routineId = null), from = key) },
                        onEmptyWorkout = { backStack.open(PickExercise(startsWorkout = true), from = key) },
                        onChooseWorkout = { backStack.switchTo(Tab.WORKOUT) },
                        onAddWeight = { backStack.open(Body(startsAdding = true), from = key) },
                        onBody = { backStack.open(Body(), from = key) },
                        onName = { backStack.open(YourName, from = key) },
                        onRecords = { backStack.open(Records, from = key) },
                        onEquipment = { backStack.open(ChooseEquipment(), from = key) },
                        onBudget = { backStack.open(Budget, from = key) },
                        onAddFood = { backStack.open(AddFood(), from = key) },
                        onFood = { backStack.switchTo(Tab.NUTRITION) },
                        onWater = { backStack.open(WaterToday, from = key) },
                    )
                }
                entry<Welcome> { key ->
                    WelcomeScreen(
                        onStart = {
                            if (backStack.remove(key)) backStack.add(ChooseGoal(isFirstStart = true))
                        },
                        onBackup = { backup -> backStack.open(Restore(backup), from = key) },
                    )
                }
                entry<YourName> { key ->
                    NameScreen(onClose = { backStack.remove(key) })
                }
                entry<ChooseGoal> { key ->
                    GoalScreen(
                        isFirstStart = key.isFirstStart,
                        onBack = { backStack.remove(key) },
                        onDone = {
                            // The user can still come back from the next question.
                            if (key.isFirstStart) {
                                backStack.open(ChooseEquipment(isFirstStart = true), from = key)
                            } else {
                                backStack.remove(key)
                            }
                        },
                    )
                }
                entry<ChooseEquipment> { key ->
                    EquipmentScreen(
                        isFirstStart = key.isFirstStart,
                        onBack = { backStack.remove(key) },
                        onSaved = { if (key.isFirstStart) backStack.goHome() else backStack.remove(key) },
                        onPlan = { backStack.open(FirstPlan, from = key) },
                    )
                }
                entry<FirstPlan> { key ->
                    FirstPlanScreen(
                        onBack = { backStack.remove(key) },
                        onStarted = { backStack.goHome() },
                        onChange = { id -> backStack.open(WeeklyPlan(readyPlanId = id), from = key) },
                        onBuild = { backStack.open(BuildPlan(), from = key) },
                    )
                }
                entry<WorkoutHome> { key ->
                    WorkoutHomeScreen(
                        onWorkout = { backStack.open(LiveWorkout, from = key) },
                        onAskAboutOpen = { backStack.open(Recover(wasClosed = false), from = key) },
                        onNewRoutine = { backStack.open(EditRoutine(routineId = null), from = key) },
                        onEmptyWorkout = { backStack.open(PickExercise(startsWorkout = true), from = key) },
                        onRoutine = { id -> backStack.open(EditRoutine(id), from = key) },
                        onExercises = { backStack.open(Library, from = key) },
                        onHistory = { backStack.open(History, from = key) },
                        onPlans = { backStack.open(Plans, from = key) },
                    )
                }
                entry<Nutrition> { key ->
                    NutritionScreen(
                        onAddFood = { backStack.open(AddFood(), from = key) },
                        onMeal = { backStack.open(LoggedMeal(it), from = key) },
                        onTargets = { backStack.open(SetTargets, from = key) },
                        onRecipes = { backStack.open(Recipes, from = key) },
                        onWeek = { backStack.open(WeekInFood, from = key) },
                        onBudgetDay = { backStack.open(BudgetDay, from = key) },
                    )
                }
                entry<WaterToday> { key ->
                    WaterScreen(onBack = { backStack.remove(key) })
                }
                entry<WeekInFood> { key ->
                    FoodWeekScreen(onBack = { backStack.remove(key) })
                }
                entry<Recipes> { key ->
                    RecipesScreen(
                        onBack = { backStack.remove(key) },
                        onRecipe = { backStack.open(OpenRecipe(it), from = key) },
                        onNewRecipe = { backStack.open(EditRecipe(), from = key) },
                        onShopping = { backStack.open(Shopping(), from = key) },
                    )
                }
                entry<Shopping> { key ->
                    ShoppingScreen(
                        recipeId = key.recipeId,
                        servings = key.servings,
                        onBack = { backStack.remove(key) },
                        onRecipes = {
                            backStack.removeAll { it is Shopping || it is OpenRecipe }
                            if (backStack.lastOrNull() != Recipes) backStack.add(Recipes)
                        },
                        onAddFood = { backStack.open(FindFood(FindFoodFor.SHOPPING_LIST), from = key) },
                        onKitchen = { backStack.open(YourKitchen, from = key) },
                        onPrice = { backStack.open(PriceOf(it), from = key) },
                        onPrices = { backStack.open(FoodPrices, from = key) },
                    )
                }
                entry<YourKitchen> { key ->
                    KitchenScreen(
                        onBack = { backStack.remove(key) },
                        onAddFood = { backStack.open(FindFood(FindFoodFor.KITCHEN), from = key) },
                    )
                }
                entry<FindFood> { key ->
                    FindFoodScreen(
                        purpose = key.purpose,
                        onNewFood = { backStack.open(CreateFood(it), from = key) },
                        onPrice = { backStack.replace(key, PriceOf(it)) },
                        onBack = { backStack.remove(key) },
                    )
                }
                entry<Budget> { key ->
                    BudgetScreen(
                        onBack = { backStack.remove(key) },
                        onPrice = { backStack.open(PriceOf(it), from = key) },
                        onPrices = { backStack.open(FoodPrices, from = key) },
                        onAddFood = { backStack.open(FindFood(FindFoodFor.KITCHEN), from = key) },
                        onKitchen = { backStack.open(YourKitchen, from = key) },
                        onPlan = { backStack.open(BudgetDay, from = key) },
                    )
                }
                entry<BudgetDay> { key ->
                    DayScreen(
                        onBack = { backStack.remove(key) },
                        onPrices = { backStack.open(FoodPrices, from = key) },
                        onTargets = { backStack.open(SetTargets, from = key) },
                        onNewMeal = { backStack.open(EditMeal(place = null), from = key) },
                        onWeek = {
                            backStack.removeAll { it == key || it == Budget || it == MealsThisWeek }
                            backStack.add(MealsThisWeek)
                        },
                    )
                }
                entry<FoodPrices> { key ->
                    PricesScreen(
                        onBack = { backStack.remove(key) },
                        onPrice = { backStack.open(PriceOf(it), from = key) },
                        onAddFood = { backStack.open(FindFood(FindFoodFor.PRICE), from = key) },
                    )
                }
                entry<PriceOf> { key ->
                    PriceScreen(
                        foodId = key.foodId,
                        onClose = { backStack.remove(key) },
                        onNext = { backStack.replace(key, PriceOf(it)) },
                    )
                }
                entry<PlanRecipe> { key ->
                    RecipesScreen(
                        onBack = { backStack.remove(key) },
                        onRecipe = { backStack.open(OpenRecipe(it, planFor = key.place), from = key) },
                        onNewRecipe = { backStack.open(EditRecipe(planFor = key.place), from = key) },
                        onShopping = null,
                        offersTonight = false,
                    )
                }
                entry<OpenRecipe> { key ->
                    RecipeScreen(
                        id = key.id,
                        meal = key.meal,
                        planFor = key.planFor,
                        onBack = { backStack.remove(key) },
                        onCook = { people -> backStack.open(Cook(key.id, people, key.meal), from = key) },
                        onEdit = { backStack.open(EditRecipe(key.id, key.meal, key.planFor), from = key) },
                        onAdded = {
                            if (key.planFor ==
                                null
                            ) {
                                backStack.closeAddFood()
                            } else {
                                backStack.closeChooseMeal()
                            }
                        },
                        onShop = { servings -> backStack.open(Shopping(key.id, servings), from = key) },
                    )
                }
                entry<EditRecipe> { key ->
                    RecipeEditorScreen(
                        recipeId = key.recipeId,
                        onClose = { backStack.remove(key) },
                        onSaved = { id ->
                            // An own version takes the place of the recipe that it started as.
                            backStack.removeAll { it == key || it is OpenRecipe }
                            backStack.add(OpenRecipe(id, key.meal, key.planFor))
                        },
                        onRemoved = { backStack.removeAll { it == key || it is OpenRecipe } },
                        onNewFood = { backStack.open(CreateFood(it), from = key) },
                    )
                }
                entry<Cook> { key ->
                    CookScreen(
                        id = key.recipeId,
                        people = key.people,
                        meal = key.meal,
                        onBack = { backStack.remove(key) },
                        onAdded = { backStack.closeAddFood() },
                    )
                }
                entry<SetTargets> { key ->
                    TargetsScreen(
                        onClose = { backStack.remove(key) },
                        onGoal = { backStack.open(ChooseGoal(), from = key) },
                    )
                }
                entry<LoggedMeal> { key ->
                    LoggedMealScreen(
                        meal = key.meal,
                        onBack = { backStack.remove(key) },
                        onAddFood = { backStack.open(AddFood(key.meal), from = key) },
                        onFood = { backStack.open(CorrectFood(it), from = key) },
                    )
                }
                entry<CorrectFood> { key ->
                    LoggedFoodScreen(entryId = key.entryId, onClose = { backStack.remove(key) })
                }
                entry<AddFood> { key ->
                    AddFoodScreen(
                        meal = key.meal,
                        onBack = { backStack.remove(key) },
                        onFood = { id, meal -> backStack.open(FoodAmount(id, meal), from = key) },
                        onRecipe = { id, meal -> backStack.open(OpenRecipe(id, meal), from = key) },
                        onNewFood = { backStack.open(CreateFood(it), from = key) },
                        onNewRecipe = { meal -> backStack.open(EditRecipe(meal = meal), from = key) },
                        onDone = { backStack.closeAddFood() },
                    )
                }
                entry<FoodAmount> { key ->
                    FoodAmountScreen(
                        foodId = key.foodId,
                        meal = key.meal,
                        onBack = { backStack.remove(key) },
                        onDone = { backStack.closeAddFood() },
                    )
                }
                entry<CreateFood> { key ->
                    NewFoodScreen(name = key.name, onClose = { backStack.remove(key) })
                }
                entry<Planner> { key ->
                    PlannerScreen(
                        onMakePlan = { backStack.open(WeeklyPlan(), from = key) },
                        onEditPlan = { backStack.open(BuildPlan(it), from = key) },
                        onAllPlans = { backStack.open(Plans, from = key) },
                        onMeals = { backStack.open(MealsThisWeek, from = key) },
                        onAskAboutReminders = { backStack.open(AskAboutReminders, from = key) },
                    )
                }
                entry<MealsThisWeek> { key ->
                    MealWeekScreen(
                        onBack = { backStack.remove(key) },
                        onChoose = { backStack.open(ChooseMeal(it), from = key) },
                        onPlanned = { backStack.open(OpenPlannedMeal(it), from = key) },
                        onEaten = { backStack.open(LoggedMeal(it), from = key) },
                        onReminders = { backStack.open(ChooseReminders, from = key) },
                        onShopping = { backStack.open(Shopping(), from = key) },
                        onTargets = { backStack.open(SetTargets, from = key) },
                        onBudget = { backStack.open(Budget, from = key) },
                    )
                }
                entry<ChooseMeal> { key ->
                    ChooseMealScreen(
                        place = key.place,
                        onBack = { backStack.remove(key) },
                        onAllRecipes = { backStack.open(PlanRecipe(key.place), from = key) },
                        onNewMeal = { backStack.open(EditMeal(key.place), from = key) },
                        onDone = { backStack.closeChooseMeal() },
                    )
                }
                entry<EditMeal> { key ->
                    MealEditorScreen(
                        mealId = key.mealId,
                        place = key.place,
                        onClose = { backStack.remove(key) },
                        onSaved = {
                            val isForPlan = key.mealId == null && key.place != null
                            if (isForPlan) backStack.closeChooseMeal() else backStack.remove(key)
                        },
                        onRemoved = { backStack.closeChooseMeal() },
                        onNewFood = { backStack.open(CreateFood(it), from = key) },
                    )
                }
                entry<OpenPlannedMeal> { key ->
                    PlannedMealScreen(
                        place = key.place,
                        onBack = { backStack.remove(key) },
                        onRecipe = { backStack.open(OpenRecipe(it), from = key) },
                        onChange = { backStack.open(EditMeal(key.place, it), from = key) },
                        onChooseAnother = { backStack.open(ChooseMeal(key.place), from = key) },
                    )
                }
                entry<AskAboutReminders> { key ->
                    AskAboutRemindersScreen(
                        onYes = {
                            backStack.open(ChooseReminders, from = key)
                            backStack.remove(key)
                        },
                        onNo = { backStack.remove(key) },
                    )
                }
                entry<ChooseReminders> { key ->
                    RemindersScreen(
                        onBack = { backStack.remove(key) },
                        onMessages = { backStack.open(TrainingMessages, from = key) },
                    )
                }
                entry<TrainingMessages> { key ->
                    TrainingMessagesScreen(
                        onBack = { backStack.remove(key) },
                        onOthers = { backStack.open(FoodMessages, from = key) },
                    )
                }
                entry<FoodMessages> { key ->
                    FoodMessagesScreen(onBack = { backStack.remove(key) })
                }
                entry<Plans> { key ->
                    PlansScreen(
                        onBack = { backStack.remove(key) },
                        onEdit = { backStack.open(BuildPlan(it), from = key) },
                        onWeek = { backStack.switchTo(Tab.PLANNER) },
                        onBuild = { backStack.open(BuildPlan(), from = key) },
                        onReadyPlan = { backStack.open(BuildPlan(readyPlanId = it), from = key) },
                    )
                }
                entry<BuildPlan> { key ->
                    PlanBuilderScreen(
                        planId = key.planId,
                        readyPlanId = key.readyPlanId,
                        onClose = { backStack.remove(key) },
                        onStarted = { backStack.switchTo(Tab.PLANNER) },
                        onNewRoutine = { backStack.open(EditRoutine(routineId = null), from = key) },
                        onAddExercises = { backStack.open(EditRoutine(it, isPicking = true), from = key) },
                        onTargets = { routine, id ->
                            backStack.open(EditRoutine(routine, targetsOf = id), from = key)
                        },
                    )
                }
                entry<WeeklyPlan> { key ->
                    WeeklyPlanScreen(
                        readyPlanId = key.readyPlanId,
                        onBack = { backStack.remove(key) },
                        onSaved = { if (key.readyPlanId == null) backStack.remove(key) else backStack.goHome() },
                        onNewRoutine = { backStack.open(EditRoutine(routineId = null), from = key) },
                    )
                }
                entry<Library> { key ->
                    LibraryScreen(
                        onBack = { backStack.remove(key) },
                        onExercise = { id ->
                            backStack.open(ExerciseDemo(id, canAddToRoutine = true), from = key)
                        },
                        onCreate = { backStack.open(CreateExercise, from = key) },
                    )
                }
                entry<CreateExercise> { key ->
                    ExerciseFormScreen(
                        exerciseId = null,
                        onClose = { backStack.remove(key) },
                        onRemoved = {},
                    )
                }
                entry<EditExercise> { key ->
                    ExerciseFormScreen(
                        exerciseId = key.exerciseId,
                        onClose = { backStack.remove(key) },
                        // Its page has nothing to show any more.
                        onRemoved = {
                            backStack.removeAll { it == key || (it as? ExerciseDemo)?.exerciseId == key.exerciseId }
                        },
                    )
                }
                entry<History> { key ->
                    HistoryScreen(
                        onBack = { backStack.remove(key) },
                        onWorkout = { id -> backStack.open(PastWorkout(id), from = key) },
                    )
                }
                entry<PastWorkout> { key ->
                    PastWorkoutScreen(id = key.id, onClose = { backStack.remove(key) })
                }
                entry<Profile> { key ->
                    ProfileScreen(
                        onName = { backStack.open(YourName, from = key) },
                        onInsights = { backStack.open(Insights, from = key) },
                        onGoal = { backStack.open(ChooseGoal(), from = key) },
                        onRecords = { backStack.open(Records, from = key) },
                        onEquipment = { backStack.open(ChooseEquipment(), from = key) },
                        onBody = { backStack.open(Body(), from = key) },
                        onBudget = { backStack.open(Budget, from = key) },
                        onReminders = { backStack.open(ChooseReminders, from = key) },
                        onSettings = { backStack.open(Settings(), from = key) },
                    )
                }
                entry<Body> { key ->
                    BodyScreen(startsAdding = key.startsAdding, onBack = { backStack.remove(key) })
                }
                entry<Settings> { key ->
                    SettingsScreen(
                        source = key.backup,
                        onUnits = { backStack.open(ChooseUnits, from = key) },
                        onLicences = { backStack.open(Licences, from = key) },
                        onBack = { backStack.remove(key) },
                        onRestore = { backup -> backStack.open(Restore(backup), from = key) },
                        onDeleted = {
                            backStack.removeAll { it != Home }
                            backStack.add(Welcome)
                        },
                    )
                }
                entry<ChooseUnits> { key ->
                    UnitsScreen(onBack = { backStack.remove(key) })
                }
                entry<Licences> { key ->
                    LicencesScreen(
                        onBack = { backStack.remove(key) },
                        onWork = { backStack.open(LicenceOf(it), from = key) },
                    )
                }
                entry<LicenceOf> { key ->
                    LicenceScreen(key.work, onBack = { backStack.remove(key) })
                }
                entry<Restore> { key ->
                    RestoreScreen(
                        source = key.backup,
                        onClose = { backStack.remove(key) },
                        onOtherFile = { backup ->
                            backStack.removeAll { it is Restore || it is Settings }
                            // There is nothing to lose yet, so nothing to ask.
                            backStack.add(if (Welcome in backStack) Restore(backup) else Settings(backup))
                        },
                        onDone = { backStack.goHome() },
                    )
                }
                entry<ExerciseDemo> { key ->
                    ExerciseScreen(
                        exerciseId = key.exerciseId,
                        onBack = { backStack.remove(key) },
                        onProgress = { backStack.open(Progress(key.exerciseId), from = key) },
                        onAddToRoutine =
                            { routineId: String? ->
                                backStack.open(EditRoutine(routineId, addingId = key.exerciseId), from = key)
                            }.takeIf { key.canAddToRoutine },
                        onEdit = { backStack.open(EditExercise(key.exerciseId), from = key) },
                    )
                }
                entry<Progress> { key ->
                    ProgressScreen(
                        exerciseId = key.exerciseId,
                        withOpenWorkout = key.withOpenWorkout,
                        onBack = { backStack.remove(key) },
                    )
                }
                entry<Insights> { key ->
                    InsightsScreen(
                        onBack = { backStack.remove(key) },
                        onRoutine = { id -> backStack.open(EditRoutine(id), from = key) },
                        onPlan = { id -> backStack.open(BuildPlan(id), from = key) },
                        onMakePlan = { backStack.open(WeeklyPlan(), from = key) },
                    )
                }
                entry<Records> { key ->
                    RecordsScreen(
                        onBack = { backStack.remove(key) },
                        onExercise = { id -> backStack.open(Progress(id), from = key) },
                    )
                }
                entry<EditRoutine> { key ->
                    RoutineScreen(
                        routineId = key.routineId,
                        addingId = key.addingId,
                        onlyPage =
                            when {
                                key.targetsOf != null -> RoutineEditorState.Page.ForTargets(key.targetsOf)
                                key.isPicking -> RoutineEditorState.Page.Picker
                                else -> null
                            },
                        onClose = { backStack.remove(key) },
                        onDemo = { id -> backStack.open(ExerciseDemo(id), from = key) },
                    )
                }
                entry<LiveWorkout> { key ->
                    LiveWorkoutScreen(
                        onBack = { backStack.remove(key) },
                        onDemo = { id -> backStack.open(ExerciseDemo(id), from = key) },
                        onSwap = { id -> backStack.open(SwapExercise(id), from = key) },
                        onAddExercise = { backStack.open(PickExercise(startsWorkout = false), from = key) },
                        onFinish = { backStack.open(FinishedWorkout, from = key) },
                        onNoWorkout = { backStack.remove(key) },
                    )
                }
                entry<PickExercise> { key ->
                    PickExerciseScreen(
                        startsWorkout = key.startsWorkout,
                        onBack = { backStack.remove(key) },
                        onPicked = {
                            if (key.startsWorkout) backStack.open(LiveWorkout, from = key)
                            backStack.remove(key)
                        },
                        onAskAboutOpen = {
                            backStack.open(Recover(wasClosed = false), from = key)
                            backStack.remove(key)
                        },
                    )
                }
                entry<SwapExercise> { key ->
                    SwapScreen(id = key.id, onClose = { backStack.remove(key) })
                }
                entry<FinishedWorkout> { key ->
                    FinishedScreen(
                        onDone = { backStack.goHome() },
                        onExercise = { id -> backStack.open(Progress(id, withOpenWorkout = true), from = key) },
                    )
                }
                entry<Recover> { key ->
                    RecoverScreen(
                        wasClosed = key.wasClosed,
                        onContinue = {
                            backStack.open(LiveWorkout, from = key)
                            backStack.remove(key)
                        },
                        onFinish = { backStack.open(FinishedWorkout, from = key) },
                        onNoWorkout = { backStack.remove(key) },
                    )
                }
            },
    )
}

private fun NavBackStack<NavKey>.goHome() {
    removeAll { it != Home }
}

/** Goes back to the day or the meal that the food was added to. */
private fun NavBackStack<NavKey>.closeAddFood() {
    removeAll { it is AddFood || it is FoodAmount || it is Recipes || it is OpenRecipe || it is Cook }
}

/** Goes back to the week of meals. */
private fun NavBackStack<NavKey>.closeChooseMeal() {
    removeAll {
        it is ChooseMeal || it is OpenPlannedMeal || it is EditMeal || it is PlanRecipe || it is OpenRecipe
    }
}

/** Only from the screen on top, so that a double tap opens one screen. */
private fun NavBackStack<NavKey>.open(
    key: NavKey,
    from: NavKey,
) {
    if (lastOrNull() == from) add(key)
}

/** Goes on from the screen on top, without a way back to it. */
private fun NavBackStack<NavKey>.replace(
    key: NavKey,
    next: NavKey,
) {
    if (lastOrNull() == key) set(lastIndex, next)
}
