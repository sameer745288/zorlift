package io.github.sameer745288.zorlift

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.workout.DOUBLE_TAP_MS
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Uses the real application, so this also proves that Hilt, Room and Compose work together. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
open class MainActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var app: ActivityScenario<MainActivity>

    @Before
    fun start() {
        open()
        // The settings outlive a test, so only the first one is welcomed.
        val welcome = hasText("Get started")
        compose.waitUntilAtLeastOneExists(welcome or hasText("Welcome", substring = true), WAIT_MS)
        if (compose.onAllNodes(welcome).fetchSemanticsNodes().isEmpty()) return
        tap("Get started")
        waitFor("What brings you here?")
        tap("Next")
        waitFor("What can you train with?")
        tap("Back")
        waitFor("What brings you here?")
        tap("Back")
    }

    private fun open() {
        app = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun close() = app.close()

    @Test
    fun `filters the library, opens an exercise and comes back`() {
        tap("Workout")
        tap("Exercises")
        waitFor("Push-up")
        tap("Barbell")
        waitFor("Bench press")
        compose.onNodeWithText("Push-up").assertDoesNotExist()

        openDemo("Bench press", waitFor = "Works chest, triceps")
        compose.onNodeWithContentDescription("Animated figure doing the bench press").assertIsDisplayed()
        compose.onNodeWithText("Top").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithContentDescription("Bench press, top position").assertIsDisplayed()
        compose.mainClock.autoAdvance = true

        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("7 exercises")
    }

    @Test
    fun `makes a routine, trains with it and picks it up again`() {
        tap("New routine")
        waitFor("Give it a name first")
        compose.onNode(hasSetTextAction()).performTextInput("Push A")
        waitFor("Add an exercise first")
        compose.onNodeWithText("Add an exercise first").assertIsNotEnabled()

        tap("Add exercise")
        waitFor("Add to Push A")
        waitFor("Push-up")
        tap("Barbell")
        tap("Bench press")
        tap("Add 1 exercise")
        waitFor("3 sets of 8 to 12")
        tap("Bench press")
        compose.onNodeWithContentDescription("More, sets").performClick()
        compose.onNodeWithContentDescription("More, start at, kg").performScrollTo().performClick()
        tap("Save targets")
        waitFor("4 sets of 8 to 12")
        tap("Save routine")

        waitFor("Your first workout")
        tap("Start workout")
        waitFor("Log set 1")
        waitFor("Empty bar")
        tap("Log set 1")
        waitFor("Take a breather")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Rest 15 seconds more")
        waitFor(" left", substring = true)

        app.close()
        open()
        waitFor("Pick up where you left off?")
        waitFor("1 of 4")
        tap("Continue Push A")
        waitFor("Take a breather")
        app.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("1 set logged")
        tap("Workout")
        tap("Finish it here")
        waitFor("Push A is still open. The set you logged is safe.")
        tap("Finish it here")
        waitFor("Nice work")
        waitFor("240")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Save workout")
        waitFor("One workout in this week. Nice going.")

        tap("Workout")
        waitFor("Last done today")
        tap("History")
        waitFor("This week")
        tap("1 min, 1 set")
        waitFor("Bench press")
        compose.onNodeWithContentDescription("Set 1, 20 kilograms", substring = true).performClick()
        tap("Delete this set")
        waitFor("Set 1 of Bench press deleted")
        tap("Undo")
        waitFor("Tap a set to correct it.")

        tap("Back")
        waitFor("This week")
        tap("Workout")
        tap("Exercises")
        tap("Barbell")
        openDemo("Bench press", waitFor = "Your progress")
        compose.onNodeWithText("Your progress").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.mainClock.autoAdvance = true
        waitFor("kg estimated one-rep max")
        waitFor("One more workout with this exercise, and your line starts here.")
    }

    @Test
    fun `a lift that got easy goes up when the user agrees`() {
        tap("New routine")
        waitFor("Give it a name first")
        compose.onNode(hasSetTextAction()).performTextInput("Push A")
        tap("Add exercise")
        waitFor("Push-up")
        tap("Barbell")
        tap("Bench press")
        tap("Add 1 exercise")
        waitFor("3 sets of 8 to 12")
        tap("Bench press")
        waitFor("Save targets")
        repeat(2) { compose.onNodeWithContentDescription("Less, sets").performClick() }
        scrollAndTap("I’ll decide")
        waitFor("Zorlift shows your last numbers and leaves the next step to you.")
        scrollAndTap("Add weight")
        waitFor("When you get 12 reps on every set, Zorlift suggests 2.5 kg more.")
        tap("Save targets")
        tap("Save routine")

        tap("Start workout")
        tap("Log set 1")
        waitFor("Finish workout")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Finish workout")
        waitFor("Bench press is ready for 22.5 kg")
        scrollAndTap("See why, and choose")
        waitFor("Ready for 22.5 kg?")
        scrollAndTap("Use 22.5 kg")
        waitFor("Next time you start at 22.5 kg")
        app.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("Bench press starts at 22.5 kg next time")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Save workout")
        waitFor("One workout in this week. Nice going.")

        tap("Workout")
        tap("Start")
        waitFor("Log set 1")
        waitFor("22.5")
    }

    @Test
    fun `trains without a routine`() {
        tap("Start an empty workout")
        waitFor("What are you starting with?")
        scrollTo("Bench press")
        tap("Bench press")
        waitFor("Set 1.")
        tap("Back")
        tap("Start an empty workout")
        scrollTo("Bench press")
        tap("Bench press")
        tap("Log set 1")
        waitFor("Next, set 2")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Skip rest")
        waitFor("Log set 2")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Done with bench press")
        waitFor("What’s next?")
        waitFor("1 set, best 20 kilograms, 12 reps")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Add exercise")
        scrollTo("Push-up")
        tap("Push-up")
        waitFor("Set 1.")
        tap("Done with push-up")
        waitFor("1 set in 1 minute so far.")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Finish workout")
        waitFor("Nice work")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Save workout")
        tap("Workout")
        tap("History")
        waitFor("Quick workout")

        tap("Profile")
        scrollAndTap("Records")
        waitFor("No records yet")
        waitFor("10 workouts, 9 to go")
        waitFor("40 kg bench, 20 kg to go")
    }

    @Test
    fun `times a plank, swaps it and shows weights in pounds`() {
        tap("Start an empty workout")
        scrollTo("Plank")
        tap("Plank")
        waitFor("Start set 1")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Start set 1")
        waitFor("Keep going")
        Thread.sleep(DOUBLE_TAP_MS)
        tap("Stop")
        waitFor("Log set 1")
        tap("Swap")
        waitFor("Instead of Plank")
        tap("Back")
        waitFor("Log set 1")
        tap("Back")

        tap("Profile")
        scrollAndTap("Settings and backup")
        scrollAndTap("Weight in kilograms")
        waitFor("Body measurements")
        compose.onAllNodesWithText("Pounds")[0].performClick()
        tap("Back")
        waitFor("Weight in pounds")
        deleteEverything()
    }

    @Test
    fun `plans a week with a new routine and follows it`() {
        tap("Workout")
        scrollAndTap("Start with a ready plan")
        waitFor("Or adapt a ready plan")
        tap("Planner")
        tap("Make a weekly plan")
        waitFor("Choose a routine for a day first")
        val today = LocalDate.now()
        scrollAndTap(today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
        waitFor("No workout on this day")
        tap("New routine")
        waitFor("Give it a name first")
        compose.onNode(hasSetTextAction()).performTextInput("Push A")
        tap("Add exercise")
        scrollTo("Push-up")
        tap("Push-up")
        tap("Add 1 exercise")
        tap("Save routine")
        waitFor("Push A")
        tap("Save plan")
        tap("Yes, remind me")
        waitFor("About 45 minutes before", substring = true)
        scrollAndTap("Weigh-in")
        app.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("0 of 1 workout done")
        tap("Month")
        waitFor("0 workouts so far")
        waitFor("Coming up")

        tap("Week")
        scrollAndTap("Edit plan")
        waitFor("are a little low", substring = true)
        scrollAndTap("Add exercises")
        scrollTo("Plank")
        tap("Plank")
        tap("Add 1 exercise")
        waitFor("6 sets", substring = true)
        tap("Review")
        waitFor("Good recovery")
        scrollAndTap("For 8 weeks")
        scrollAndTap("Save plan")
        waitFor("0 of 1 workout done")

        scrollAndTap("All plans")
        waitFor("Your plan now, week 1 of 8")
        scrollAndTap("Build my own")
        waitFor("Nothing planned")
        tap("Push A")
        tap("Review")
        scrollAndTap("Today")
        waitFor("Weekly plan ends when this one starts.")
        scrollAndTap("Start this plan")
        waitFor("0 of 1 workout done")

        tap("Home")
        waitFor("Push A")
        tap("Start workout")
        tap("Log set 1")
        waitFor("Take a breather")
        app.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("1 set logged")

        tap("Profile")
        tap("Insights")
        waitFor("arms are getting the least work", substring = true)
        scrollAndTap("Change the plan")
        waitFor("Review")
    }

    @Test
    fun `a new user answers a few questions and gets a plan`() {
        deleteEverything()
        tap("Get started")
        tap("Next")
        tap("No equipment")
        waitFor("Pick your days first")
        compose.onNodeWithContentDescription("3 days").performScrollTo().performClick()
        waitFor("Pick your time first")
        scrollAndTap("45 minutes")
        tap("Build my plan")
        waitFor("Three days, up to 45 minutes each, without equipment.")
        waitFor("It has fewer sets than usual", substring = true)

        tap("Change something")
        waitFor("Floor B")
        tap("Back")
        tap("Use this plan")
        waitFor("Your plan is ready when you are.")
        waitFor("Your first workout")
        tap("Planner")
        tap("Not now")
        waitFor("This week")

        scrollAndTap("All plans")
        scrollAndTap("Upper and lower")
        waitFor("Bench press")
        tap("Review")
        waitFor("Good recovery")
        scrollAndTap("Today")
        waitFor("No equipment ends when this one starts.")
        scrollAndTap("Start this plan")
        waitFor("This week")
        tap("Workout")
        waitFor("Lower B")
        // The answers would outlive this test.
        deleteEverything()
    }

    private fun deleteEverything() {
        tap("Profile")
        scrollAndTap("Settings and backup")
        scrollAndTap("Delete all my data")
        tap("Go on without a backup")
        tap("Delete everything")
        waitFor("Get started")
    }

    @Test
    fun `makes an exercise and trains with it`() {
        tap("Workout")
        tap("Exercises")
        tap("Create")
        waitFor("Give it a name first")
        compose.onNode(hasSetTextAction()).performTextInput("Landmine press")
        waitFor("Choose a muscle first")
        scrollAndTap("Shoulders")
        scrollAndTap("Barbell")
        waitFor("Choose what you log first")
        scrollAndTap("Weight and reps")
        waitFor("Counts towards your records and weekly volume.")
        tap("Save exercise")
        scrollTo("Landmine press")
        tap("Landmine press")
        waitFor("Works shoulders")
        tap("Back")
        tap("Workout")
        scrollAndTap("Start an empty workout")
        scrollTo("Landmine press")
        tap("Landmine press")
        waitFor("Log set 1")
        waitFor("Swap")
        compose.onNodeWithText("Demo").assertDoesNotExist()
        tap("Back")

        scrollAndTap("Exercises")
        scrollTo("Landmine press")
        tap("Landmine press")
        tap("Edit")
        waitFor("Edit exercise")
        compose.onNode(hasSetTextAction()).performTextInput(" with one arm")
        tap("Save changes")
        waitFor("Landmine press with one arm")
        tap("Edit")
        tap("Remove from the library")
        waitFor("It leaves the library. Past workouts, records and routines that use it stay as they are.")
        tap("Remove it")
        waitFor("Planner")
        compose.waitUntilDoesNotExist(hasText("Landmine press with one arm"), WAIT_MS)
    }

    @Test
    fun `greets by name once there is one`() {
        waitFor("Welcome")
        scrollAndTap("Add your name")
        waitFor("What should we call you?")
        compose.onNode(hasSetTextAction()).performTextInput("Asha")
        tap("Continue")
        waitFor("Welcome, Asha")
        compose.onNodeWithText("Add your name").assertDoesNotExist()

        scrollAndTap("Add today’s weight")
        waitFor("Tap the number to type your weight.")
    }

    @Test
    fun `a goal shows in the profile and can be changed`() {
        tap("Profile")
        scrollAndTap("Your goal")
        waitFor("What brings you here?")
        tap("Get stronger")
        scrollAndTap("1 to 3 years")
        tap("Save")
        waitFor("Get stronger, 1 to 3 years")
        waitFor("Getting stronger")

        tap("Insights")
        waitFor("Your lifts need a few more workouts")
        tap("Make a weekly plan")
        waitFor("Repeats every week until you change it.")
    }

    @Test
    fun `works out targets, logs a food and takes it back`() {
        tap("Nutrition")
        waitFor("Nothing logged today")
        tap("Set daily targets")
        waitFor("Add your weight first")
        setTargets()
        waitFor("0 of 2,250 kcal eaten")

        tap("Home")
        scrollAndTap("Add 250 ml of water")
        waitFor("0.25 L of water added")
        scrollAndTap("Add 250 ml of water")
        waitFor("0.5 L of water added")
        waitFor("of 2 L")
        scrollAndTap("Undo")
        waitFor("0 L")

        scrollAndTap("Water")
        waitFor("No water logged today")
        tap("Bottle, 0.5 L")
        waitFor("What you drank")
        tap("Remove 0.5 L from", substring = true)
        waitFor("0.5 L removed")
        tap("Undo")
        waitFor("What you drank")
        tap("Back")
        waitFor("0.5 L")
        scrollAndTap("kcal left")

        tap("Add food")
        waitFor("All foods")
        type("Search foods", "chaval")
        compose.waitUntilDoesNotExist(hasText("Roti"), WAIT_MS)
        tap("Rice")
        waitFor("Choose raw or cooked first")
        tap("Cooked")
        tap("2 katori")
        waitFor("260")
        tap("Add to", substring = true)
        waitFor("260 of 2,250 kcal eaten")
        waitFor("Rice added to", substring = true)
        tap("Undo")
        waitFor("Nothing logged today")

        tap("Add food")
        type("Search foods", "roti")
        tap("Roti")
        tap("Add to", substring = true)
        waitFor("Roti added to", substring = true)
        // Its meal depends on the clock.
        compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        compose.onNode(hasText("Roti") and hasClickAction()).performClick()
        waitFor("Today")
        compose.onNode(hasText("Roti") and hasClickAction()).performClick()
        waitFor("Which meal was it?")
        tap("1 large")
        tap("Save")
        compose.waitUntilDoesNotExist(hasText("Which meal was it?"), WAIT_MS)
        waitFor("1 large")
        compose.onNode(hasText("Roti") and hasClickAction()).performClick()
        tap("Delete from", substring = true)
        waitFor("Roti deleted")
        waitFor("Nothing logged today")
        // To the end of the page, where the undo bar leaves room.
        compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        tap("Your week")
        waitFor("Nothing logged in these seven days")
        tap("Back")

        scrollAndTap("Add food")
        type("Search foods", "soya chaap")
        tap("Create soya chaap")
        tap("Veg")
        type("Protein, g", "14")
        tap("Save food")
        // The page that closes shows the name too, but no amount.
        val soyaChaap = hasText("Soya chaap") and hasText("100 g", substring = true)
        compose.waitUntilAtLeastOneExists(soyaChaap, WAIT_MS)
        compose.onNode(soyaChaap).performClick()
        waitFor("A dash means that the value is missing.")
        // The answers would outlive this test.
        tap("Back")
        tap("Back")
        deleteEverything()
    }

    @Test
    fun `a recipe is saved, and one serving of it is added to a meal`() {
        tap("Nutrition")
        scrollAndTap("Recipes")
        type("Search recipes", "dahi")
        waitFor("Curd rice")
        compose.waitUntilDoesNotExist(hasText("Dal tadka"), WAIT_MS)
        tap("Curd rice")
        waitFor("Mustard seeds, curry leaves, salt, to taste. Zorlift doesn’t count these.")
        tap("Save recipe")
        compose.onNode(hasContentDescription("More servings")).performScrollTo().performClick()
        waitFor("225 g, 2 katori")
        tap("Start cooking")
        waitFor("Step 1 of 4")
        waitFor("Rice, 225 g, 2 katori")
        tap("Start")
        tap("Next step")
        waitFor("Step 1")
        tap("Close")
        tap("Go on cooking")
        waitFor("Step 2 of 4")
        repeat(3) {
            Thread.sleep(DOUBLE_TAP_MS)
            tap(if (it == 2) "Finish" else "Next step")
        }
        waitFor("Enjoy your meal")
        tap("Back to the recipe")
        waitFor("Start cooking")
        compose.onNode(hasText("Add to", substring = true) and !hasText("Add to shopping list")).performClick()
        waitFor("Curd rice added to", substring = true)
        waitFor("525")
        tap("Undo")
        waitFor("Nothing logged today")
        deleteEverything()
    }

    @Test
    fun `plans what to eat and changes it again`() {
        tap("Planner")
        scrollAndTap("Meals this week")
        waitFor("0 of 28 meals planned")
        scrollAndTap("Dinner")
        scrollAndTap("Paneer, 2 roti, dal")
        waitFor("1 of 28 meals planned")
        scrollAndTap("Dinner")
        tap("Ate as planned")
        waitFor("Eaten")
        waitFor("Paneer, 2 roti, dal added to dinner")
        tap("Undo")
        compose.waitUntilDoesNotExist(hasContentDescription("Eaten"), WAIT_MS)
        scrollAndTap("Dinner")
        tap("Leave dinner empty")
        waitFor("0 of 28 meals planned")
        val tomorrow = LocalDate.now().plusDays(1)
        scrollAndTap(tomorrow.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()), substring = true)
        scrollAndTap("Lunch")
        waitFor("Soak the night before")
        scrollAndTap("Rajma rice, curd")
        waitFor("1 of 28 meals planned")
        waitFor("670 kcal, 25 g protein")
        waitFor("Soak the rajma tonight.")

        scrollAndTap("Lunch")
        waitFor("Recipe, 1 serving")
        scrollAndTap("Rajma rice")
        waitFor("Ingredients")
        tap("Back")
        tap("Choose another meal")
        scrollAndTap("Curd rice")
        waitFor("525 kcal, 16 g protein")
        scrollAndTap("Lunch")
        tap("Leave lunch empty")
        waitFor("0 of 28 meals planned")

        scrollAndTap("Lunch")
        scrollAndTap("All recipes")
        type("Search recipes", "bhurji")
        tap("Paneer bhurji")
        tap("’s lunch", substring = true)
        waitFor("1 of 28 meals planned")
        scrollAndTap("Lunch")
        waitFor("Recipe, 1 serving")
        tap("Choose another meal")
        scrollAndTap("Leave lunch empty")
        waitFor("0 of 28 meals planned")

        scrollAndTap("Lunch")
        scrollAndTap("New meal")
        waitFor("Give it a name first")
        type("Name", "Hostel lunch")
        scrollAndTap("Add food or recipe")
        type("Search foods", "roti")
        tap("Roti")
        waitFor("For one person")
        tap("Add to the meal")
        tap("Save meal")
        waitFor("1 of 28 meals planned")
        scrollAndTap("Lunch")
        tap("Change")
        tap("Remove this meal")
        waitFor("It leaves your meals, and also 1 day of your plan. What you logged with it stays as it is.")
        tap("Remove it")
        waitFor("0 of 28 meals planned")
        scrollAndTap("Back")
        deleteEverything()
    }

    @Test
    fun `plans a week for a budget with the prices of the user`() {
        tap("Planner")
        scrollAndTap("Meals this week")
        tap("empty meals for me", substring = true)
        waitFor("What should a day have?")
        tap("Set daily targets")
        setTargets()

        scrollAndTap("Dinner")
        scrollAndTap("New meal")
        type("Name", "Paneer bowl")
        listOf("Breakfast", "Lunch", "Snack").forEach { scrollAndTap(it) }
        scrollAndTap("Add food or recipe")
        type("Search foods", "paneer")
        tap("Paneer")
        scrollAndTap("100")
        compose.onNode(hasSetTextAction()).performTextReplacement("200")
        tap("Add to the meal")
        tap("Save meal")
        waitFor("1 of 28 meals planned")

        tap("empty meals for me", substring = true)
        waitFor("What you planned yourself stays.", substring = true)
        tap("Food budget")
        type("What can you spend on food in a month?", "12000")
        waitFor("₹400 a day", substring = true)
        tap("Add prices")
        type("What you paid, in rupees", "400")
        scrollAndTap("1 kg")
        tap("Save price")
        waitFor("Plan my meals")
        tap("Plan my meals")
        waitFor("A day for ₹320")
        tap("Use for this week")
        waitFor("planned of ₹2,800", substring = true)
        waitFor("Vegetarian and within ₹400 a day.", substring = true)
        tap("Undo")
        waitFor("₹80 planned of ₹2,800")
        tap("empty meals for me", substring = true)
        waitFor("Vegetarian and within ₹400 a day.", substring = true)

        tap("Make my shopping list")
        tap("Make my shopping list")
        waitFor("left to buy")
        waitFor("0 of 1 in the bag")
        tap("Back")
        scrollAndTap("Back")
        deleteEverything()
    }

    private fun setTargets() {
        type("Weight, kg", "71.4")
        type("Height, cm", "175")
        type("Age", "25")
        scrollAndTap("Rather not say")
        scrollAndTap("Mostly sitting")
        tap("Work out my targets")
        waitFor("2,250")
        tap("Use these targets")
    }

    @Test
    fun `buys what the planned meals need`() {
        tap("Planner")
        scrollAndTap("Meals this week")
        scrollAndTap("Lunch")
        scrollAndTap("Rajma rice, curd")
        waitFor("1 of 28 meals planned")
        scrollAndTap("Shopping list")
        waitFor("Filled in from your planned meal. Change what you like.")
        waitFor("1 serving")
        waitFor("6 things to buy")
        scrollAndTap("One serving more of Curd rice")
        waitFor("2 servings")
        scrollAndTap("One serving less of Curd rice")
        waitFor("6 things to buy")
        tap("Make my shopping list")

        waitFor("1 recipe, 1 serving")
        waitFor("0 of 6 in the bag")
        scrollAndTap("Rajma")
        scrollAndTap("Curd")
        waitFor("2 of 6 in the bag")
        tap("Put 2 items in my kitchen")
        waitFor("0 of 4 in the bag")
        tap("Undo")
        waitFor("2 of 6 in the bag")
        tap("Put 2 items in my kitchen")
        scrollAndTap("Curd is running low")
        waitFor("0 of 5 in the bag")

        scrollAndTap("Add a food")
        type("Search foods", "peanut butter")
        scrollAndTap("Peanut butter")
        waitFor("Added by you")
        waitFor("0 of 6 in the bag")
        scrollAndTap("Take Peanut butter off the list")
        waitFor("0 of 5 in the bag")

        scrollAndTap("Your kitchen")
        waitFor("On your list")
        scrollAndTap("Curd")
        scrollAndTap("Add food")
        type("Search foods", "almond")
        scrollAndTap("Almonds")
        waitFor("What has a tick is at home and stays off your shopping list.")
        waitFor("Almonds")
        scrollAndTap("Back")
        waitFor("0 of 4 in the bag")

        scrollAndTap("Back")
        scrollAndTap("Dinner")
        scrollAndTap("Paneer, 2 roti, dal")
        waitFor("2 of 28 meals planned")
        scrollAndTap("Shopping list")
        waitFor("You changed your meals")
        scrollAndTap("Update the list")
        waitFor("For 2 roti", substring = true)
        scrollAndTap("Back")
        scrollAndTap("Back")

        tap("Nutrition")
        scrollAndTap("Recipes")
        type("Search recipes", "rajma")
        tap("Rajma rice")
        waitFor("at home", substring = true)
        scrollAndTap("Add to shopping list")
        waitFor("Rajma rice added to your list")
        waitFor("1 recipe, 3 servings")
        tap("Undo")
        waitFor("1 recipe, 1 serving")
        scrollAndTap("Back")
        waitFor("Ingredients")
        scrollAndTap("Back")
        waitFor("New recipe")
        tap("Shopping list")
        waitFor("1 recipe, 1 serving")
        scrollAndTap("Back")
        waitFor("New recipe")
        tap("Back")
        deleteEverything()
    }

    @Test
    fun `an own version of a recipe is made, changed and removed`() {
        tap("Nutrition")
        scrollAndTap("Recipes")
        type("Search recipes", "dahi")
        compose.waitUntilDoesNotExist(hasText("Dal tadka"), WAIT_MS)
        tap("Curd rice")
        scrollAndTap("Change this recipe")
        waitFor("Your recipe, makes 2 servings")
        tap("Rice", substring = true)
        waitFor("For all 2 servings together")
        tap("More")
        tap("Done")
        scrollAndTap("Weight after cooking")
        waitFor("Set the amount first")
        tap("Back")
        tap("Steps")
        scrollAndTap("Add a step")
        waitFor("Write what to do first")
        type("What do you do?", "Eat it cold.")
        tap("Done")
        tap("Details")
        compose.onNode(hasSetTextAction() and hasContentDescription("Name")).performTextReplacement("Cold rice")
        tap("Done")
        waitFor("Cold rice")
        tap("Save recipe")
        waitFor("Edit")
        compose.onNode(hasText("Eat it cold.")).performScrollTo()
        scrollAndTap("Edit")
        tap("Details")
        tap("Remove this recipe")
        tap("Remove it")
        waitFor("Curd rice")
        compose.waitUntilDoesNotExist(hasText("Cold rice"), WAIT_MS)
        tap("Back")
        deleteEverything()
    }

    private fun type(
        field: String,
        text: String,
    ) {
        waitFor(field)
        compose.onNode(hasSetTextAction() and hasContentDescription(field)).performTextInput(text)
    }

    @Test
    fun `the tabs lead to the settings and back`() {
        tap("Profile")
        waitFor("No backup yet")
        scrollAndTap("Settings and backup")
        waitFor("Your data is yours")
        waitFor("Made by SAM")
        scrollAndTap("Open source licences")
        tap("Rubik")
        waitFor("Copyright 2015 The Rubik Project Authors (https://github.com/googlefonts/rubik)")
        tap("Back")
        waitFor("Protocol Buffers")
        tap("Back")
        waitFor("Your data is yours")
        tap("Workout")
        waitFor("No routines yet")
    }

    /** The figure never stops moving, so from here on the clock is moved by hand. */
    private fun openDemo(
        exercise: String,
        waitFor: String,
    ) {
        waitFor(exercise)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(exercise).performClick()
        compose.waitUntil(WAIT_MS) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodes(hasText(waitFor)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.mainClock.advanceTimeBy(1_000)
    }

    private fun tap(
        text: String,
        substring: Boolean = false,
    ) {
        waitFor(text, substring)
        val node = compose.onNode(hasText(text, substring) or hasContentDescription(text, substring))
        // Large text pushes much of a page off the screen.
        if (!node.isDisplayed()) node.performScrollTo()
        node.performClick()
    }

    private fun scrollTo(exercise: String) {
        waitFor("All")
        compose.onNode(hasScrollToNodeAction() and hasScrollToKeyAction()).performScrollToNode(hasText(exercise))
    }

    private fun scrollAndTap(
        text: String,
        substring: Boolean = false,
    ) {
        waitFor(text, substring)
        compose
            .onNode(hasText(text, substring) or hasContentDescription(text, substring))
            .performScrollTo()
            .performClick()
    }

    private fun waitFor(
        text: String,
        substring: Boolean = false,
    ) {
        compose.waitUntilAtLeastOneExists(hasText(text, substring) or hasContentDescription(text, substring), WAIT_MS)
        compose.assertPageCanBeHeard()
        compose.assertWordsAreWhole()
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}

/** The largest text that Android offers, on a narrow phone. */
@Config(fontScale = 2f)
class LargeTextTest : MainActivityTest()
