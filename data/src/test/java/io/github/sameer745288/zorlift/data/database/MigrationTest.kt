package io.github.sameer745288.zorlift.data.database

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.sameer745288.zorlift.domain.training.Progression
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Every migration starts with real rows and checks them afterwards. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = context.getDatabasePath(ZorliftDatabase.FILE_NAME),
            driver = AndroidSQLiteDriver(),
            databaseClass = ZorliftDatabase::class,
        )

    @Test
    fun `1 to 2 keeps exercises and routines`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(1).apply {
                execSQL(
                    """
                    INSERT INTO exercise (id, name, equipment_group, muscle_group, log_type, load_type, per_hand,
                        steps, demo_id, is_built_in, created_at, updated_at)
                    VALUES ('bench-press', 'Bench press', 'BARBELL', 'CHEST', 'WEIGHT_REPS', 'EXTERNAL', 0,
                        'Lower the bar to your chest.' || char(10) || 'Press it up.', 'bench-press', 1, $now, $now)
                    """,
                )
                execSQL(
                    """
                    INSERT INTO routine (id, name, position, created_at, updated_at)
                    VALUES ('push-a', 'Push A', 0, $now, $now)
                    """,
                )
                execSQL(
                    """
                    INSERT INTO routine_exercise (id, routine_id, exercise_id, position, sets, reps_min, reps_max,
                        rest_seconds, start_weight_g, progression, created_at, updated_at)
                    VALUES ('push-a-bench', 'push-a', 'bench-press', 0, 4, 6, 8, 150, 72500, 'ADD_WEIGHT', $now, $now)
                    """,
                )
                close()
            }

            helper.runMigrationsAndValidate(version = 2, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals(BenchPress, db.exercises().byId(BenchPress.id))
                assertEquals(listOf(PushABench), db.routines().exercises(PushA.id))
                db.workouts().insert(Workout)
                db.workouts().insert(WorkoutBench)
                db.workouts().insert(FirstSet)
                assertEquals(listOf(FirstSet), db.workouts().sets(WorkoutBench.id))
            } finally {
                db.close()
            }
        }

    @Test
    fun `2 to 3 keeps exercises, their muscles and logged sets`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(2).apply {
                execSQL(
                    """
                    INSERT INTO exercise (id, name, equipment_group, muscle_group, log_type, load_type, per_hand,
                        steps, demo_id, is_built_in, created_at, updated_at)
                    VALUES ('bench-press', 'Bench press', 'BARBELL', 'CHEST', 'WEIGHT_REPS', 'EXTERNAL', 0,
                        'Lower the bar to your chest.' || char(10) || 'Press it up.', 'bench-press', 1, $now, $now)
                    """,
                )
                execSQL(
                    "INSERT INTO exercise_muscle (exercise_id, muscle, role) VALUES ('bench-press', 'chest', 'MAIN')",
                )
                execSQL(
                    """
                    INSERT INTO workout_session (id, routine_name, started_at, local_date, updated_at)
                    VALUES ('workout', 'Push A', $now, '2026-12-26', $now)
                    """,
                )
                execSQL(
                    """
                    INSERT INTO session_exercise (id, session_id, exercise_id, position, sets, rest_seconds)
                    VALUES ('workout-bench', 'workout', 'bench-press', 0, 4, 150)
                    """,
                )
                execSQL(
                    """
                    INSERT INTO set_entry (id, session_exercise_id, position, type, weight_g, reps, confirmed_at, updated_at)
                    VALUES ('set-1', 'workout-bench', 0, 'WORKING', 72500, 8, $now, $now)
                    """,
                )
                close()
            }

            helper.runMigrationsAndValidate(version = 3, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals(BenchPress, db.exercises().byId(BenchPress.id))
                assertEquals(
                    listOf(ExerciseMuscleEntity(BenchPress.id, "chest", MuscleRole.MAIN, position = 0)),
                    db.exercises().muscles(BenchPress.id),
                )
                val set = db.workouts().sets("workout-bench").single()
                assertEquals(72_500 to 8, set.weightGrams to set.reps)
            } finally {
                db.close()
            }
        }

    @Test
    fun `3 to 4 keeps routines and workouts, and a plan can use them`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(3).apply {
                execSQL(
                    """
                    INSERT INTO routine (id, name, position, created_at, updated_at)
                    VALUES ('push-a', 'Push A', 0, $now, $now)
                    """,
                )
                execSQL(
                    """
                    INSERT INTO workout_session (id, routine_id, routine_name, started_at, local_date, updated_at)
                    VALUES ('workout', 'push-a', 'Push A', $now, '2026-12-26', $now)
                    """,
                )
                close()
            }

            helper.runMigrationsAndValidate(version = 4, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals(PushA, db.routines().byId(PushA.id))
                assertEquals(Workout, db.workouts().session(Workout.id))
                db.insertPlan()
                assertEquals(listOf(MondayPush), db.everyRow().planDays())
            } finally {
                db.close()
            }
        }

    @Test
    fun `4 to 5 keeps the targets and suggests more weight for lifts`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(4).apply {
                listOf("bench-press" to "EXTERNAL", "pull-up" to "BODYWEIGHT_PLUS").forEach { (id, load) ->
                    execSQL(
                        """
                        INSERT INTO exercise (id, name, equipment_group, muscle_group, log_type, load_type, per_hand,
                            steps, position, is_built_in, created_at, updated_at)
                        VALUES ('$id', '$id', 'BARBELL', 'CHEST', 'WEIGHT_REPS', '$load', 0, '', 0, 1, $now, $now)
                        """,
                    )
                }
                execSQL(
                    """
                    INSERT INTO routine (id, name, position, created_at, updated_at)
                    VALUES ('push-a', 'Push A', 0, $now, $now)
                    """,
                )
                listOf("bench-press", "pull-up").forEachIndexed { position, id ->
                    execSQL(
                        """
                        INSERT INTO routine_exercise (id, routine_id, exercise_id, position, sets, reps_min, reps_max,
                            rest_seconds, start_weight_g, progression, created_at, updated_at)
                        VALUES ('$id', 'push-a', '$id', $position, 4, 6, 8, 150, 72500, 'MANUAL', $now, $now)
                        """,
                    )
                }
                execSQL(
                    """
                    INSERT INTO workout_session (id, routine_id, routine_name, started_at, local_date, updated_at)
                    VALUES ('workout', 'push-a', 'Push A', $now, '2026-12-26', $now)
                    """,
                )
                execSQL(
                    """
                    INSERT INTO session_exercise (id, session_id, exercise_id, position, sets, reps_min, reps_max,
                        rest_seconds, start_weight_g)
                    VALUES ('workout-bench', 'workout', 'bench-press', 0, 4, 6, 8, 150, 72500)
                    """,
                )
                close()
            }

            helper.runMigrationsAndValidate(version = 5, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                val (bench, pullUp) = db.routines().exercises(PushA.id)
                assertEquals(PushABench.copy(id = BenchPress.id), bench)
                assertEquals(Progression.MANUAL, pullUp.progression)
                assertEquals(listOf(WorkoutBench), db.workouts().exercises(Workout.id).map { it.target })
            } finally {
                db.close()
            }
        }

    @Test
    fun `5 to 6 keeps the weight and the plan, and food can be logged`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(5).apply {
                execSQL(
                    """
                    INSERT INTO body_measurement (id, kind, value, measured_at, local_date, created_at, updated_at)
                    VALUES ('weight', 'WEIGHT', 71400, $now, '2026-12-26', $now, $now)
                    """,
                )
                execSQL(
                    """
                    INSERT INTO `plan` (id, name, start_date, weeks, is_active, created_at, updated_at)
                    VALUES ('plan', 'Push only', '2026-12-21', 8, 1, $now, $now)
                    """,
                )
                close()
            }

            helper.runMigrationsAndValidate(version = 6, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals(
                    71_400,
                    db
                        .body()
                        .all()
                        .single()
                        .value,
                )
                assertEquals(listOf(PushPlan), db.everyRow().plans())
                db.insertFood()
                assertEquals(listOf(RiceForLunch), db.food().entriesSince(RiceForLunch.localDate))
            } finally {
                db.close()
            }
        }

    @Test
    fun `6 to 7 keeps the food and what was eaten, and recipes can be added`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(6).apply {
                insertRiceForLunch(now)
                close()
            }

            helper.runMigrationsAndValidate(version = 7, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals(listOf(Rice), db.food().builtIn())
                assertEquals(listOf(RiceForLunch), db.food().entriesSince(RiceForLunch.localDate))
                db.insertRecipe()
                assertEquals(listOf(CurdRice), db.recipes().library())
                assertEquals(listOf(RiceInCurdRice), db.recipes().ingredients())
            } finally {
                db.close()
            }
        }

    @Test
    fun `7 to 8 keeps what was eaten, and servings of a recipe can be added`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(7).apply {
                insertRiceForLunch(now)
                close()
            }

            helper.runMigrationsAndValidate(version = 8, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                db.insertRecipe()
                assertEquals(setOf(RiceForLunch, CurdRiceForDinner), db.everyRow().foodEntries().toSet())
            } finally {
                db.close()
            }
        }

    @Test
    fun `8 to 9 keeps what was eaten, and water can be added`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(8).apply {
                insertRiceForLunch(now)
                close()
            }

            helper.runMigrationsAndValidate(version = 9, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals(listOf(RiceForLunch), db.everyRow().foodEntries())
                db.food().save(MorningWater)
                assertEquals(listOf(MorningWater), db.everyRow().water())
            } finally {
                db.close()
            }
        }

    @Test
    fun `9 to 10 keeps what was eaten, and meals can be planned`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(9).apply {
                insertRiceForLunch(now)
                close()
            }

            helper.runMigrationsAndValidate(version = 10, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals("Not as planned", listOf(RiceForLunch), db.everyRow().foodEntries())
                db.insertRecipe()
                db.insertMeals()
                assertEquals(listOf(PlannedLunch, PlannedCurdRice), db.everyRow().plannedMeals())
            } finally {
                db.close()
            }
        }

    @Test
    fun `10 to 11 keeps the food, and there can be a kitchen`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(10).apply {
                insertRiceForLunch(now)
                close()
            }

            helper.runMigrationsAndValidate(version = 11, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals("Not made from anything", listOf(Rice), db.everyRow().foods())
                assertEquals(listOf(RiceForLunch), db.everyRow().foodEntries())
                db.insertRecipe()
                db.insertKitchen()
                assertEquals(listOf(RiceAtHome), db.everyRow().kitchenItems())
                assertEquals(listOf(BuyCurdRice), db.everyRow().shoppingRecipes())
            } finally {
                db.close()
            }
        }

    @Test
    fun `11 to 12 keeps the food, and there can be prices and a budget`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(11).apply {
                insertRiceForLunch(now)
                close()
            }

            helper.runMigrationsAndValidate(version = 12, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals("Sold by its weight", listOf(Rice), db.everyRow().foods())
                assertEquals("Nobody knows what it cost", listOf(RiceForLunch), db.everyRow().foodEntries())
                db.insertPrices()
                assertEquals(listOf(RicePrice), db.food().prices())
                assertEquals(listOf(FirstBudget), db.food().budgets())
            } finally {
                db.close()
            }
        }

    /** As in versions 6 to 11. */
    private fun SQLiteConnection.insertRiceForLunch(now: Long) {
        execSQL(
            "INSERT INTO food_source (id, name, licence) VALUES ('usda', 'USDA FoodData Central', 'CC0 1.0')",
        )
        execSQL(
            """
            INSERT INTO food (id, name, other_names, detail, diet, shop_section, source_id, position,
                is_built_in, created_at, updated_at)
            VALUES ('rice', 'Rice', 'chawal', 'White', 'VEG', 'DRY_GOODS', 'usda', 0, 1, $now, $now)
            """,
        )
        execSQL(
            """
            INSERT INTO food_variant (id, food_id, form, kcal_tenths, protein_mg, carbs_mg)
            VALUES ('rice-cooked', 'rice', 'COOKED', 1300, 2690, 28170)
            """,
        )
        execSQL(
            """
            INSERT INTO food_entry (id, local_date, eaten_at, meal, name, food_variant_id, grams,
                kcal_tenths, protein_mg, carbs_mg, created_at, updated_at)
            VALUES ('lunch', '2026-12-26', $now, 'LUNCH', 'Rice', 'rice-cooked', 200,
                2600, 5380, 56340, $now, $now)
            """,
        )
    }
}
