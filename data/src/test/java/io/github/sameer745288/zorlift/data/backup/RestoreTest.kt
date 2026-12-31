package io.github.sameer745288.zorlift.data.backup

import android.content.Context
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.BenchPress
import io.github.sameer745288.zorlift.data.database.BuyCookedRice
import io.github.sameer745288.zorlift.data.database.BuyCurdRice
import io.github.sameer745288.zorlift.data.database.CookedRice
import io.github.sameer745288.zorlift.data.database.CurdRice
import io.github.sameer745288.zorlift.data.database.CurdRiceItem
import io.github.sameer745288.zorlift.data.database.FirstBudget
import io.github.sameer745288.zorlift.data.database.FirstSet
import io.github.sameer745288.zorlift.data.database.MashTheRice
import io.github.sameer745288.zorlift.data.database.MondayPush
import io.github.sameer745288.zorlift.data.database.MorningWater
import io.github.sameer745288.zorlift.data.database.MovedPush
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.PlannedCurdRice
import io.github.sameer745288.zorlift.data.database.PlannedLunch
import io.github.sameer745288.zorlift.data.database.PushPlan
import io.github.sameer745288.zorlift.data.database.RiceAtHome
import io.github.sameer745288.zorlift.data.database.RiceInCurdRice
import io.github.sameer745288.zorlift.data.database.RiceInTheBag
import io.github.sameer745288.zorlift.data.database.RiceItem
import io.github.sameer745288.zorlift.data.database.RicePrice
import io.github.sameer745288.zorlift.data.database.RiceTwice
import io.github.sameer745288.zorlift.data.database.ShoppingList
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.database.insertFood
import io.github.sameer745288.zorlift.data.database.insertKitchen
import io.github.sameer745288.zorlift.data.database.insertMeals
import io.github.sameer745288.zorlift.data.database.insertPlan
import io.github.sameer745288.zorlift.data.database.insertPrices
import io.github.sameer745288.zorlift.data.database.insertRecipe
import io.github.sameer745288.zorlift.data.database.logFirstSet
import io.github.sameer745288.zorlift.domain.backup.RestoreResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RestoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ZorliftDatabase.open(context)
    private val restorer = BackupRestorer(context, db)

    @After
    fun close() = db.close()

    @Test
    fun `restoring brings back exactly what was saved`() =
        runTest {
            db.logFirstSet()
            // The copy sorts before its original, which makes the order of the rows matter.
            db.exercises().insert(BenchPress.copy(id = "a-copy", copiedFromId = BenchPress.id, isBuiltIn = false))
            val saved = backup()

            db.workouts().insert(FirstSet.copy(id = "set-2", position = 1))
            db.exercises().insert(BenchPress.copy(id = "added-later"))

            assertEquals(RestoreResult.Done, restorer.restore(saved))
            assertEquals(saved.tables, backup().tables)
        }

    @Test
    fun `a new phone gets everything`() =
        runTest {
            db.logFirstSet()
            val saved = backup()
            val newPhone = ZorliftDatabase.inMemory(context)
            try {
                assertEquals(RestoreResult.Done, BackupRestorer(context, newPhone).restore(saved))
                assertEquals(listOf(FirstSet), newPhone.workouts().sets(FirstSet.sessionExerciseId))
            } finally {
                newPhone.close()
            }
        }

    @Test
    fun `a failure halfway leaves the old data in place`() =
        runTest {
            db.logFirstSet()
            val saved = backup()
            db.workouts().insert(FirstSet.copy(id = "set-2", position = 1))
            val before = backup()
            // Sets are saved last, so everything else has already been replaced when this fails.
            db.useWriterConnection {
                it.executeSQL(
                    "CREATE TRIGGER full_disk BEFORE INSERT ON set_entry BEGIN SELECT RAISE(ABORT, 'disk full'); END",
                )
            }

            assertEquals(RestoreResult.CouldNotSave, restorer.restore(saved))
            assertEquals(before.tables, backup().tables)
        }

    @Test
    fun `a backup from version 1 has no workouts yet`() =
        runTest {
            db.logFirstSet()
            val now = backup()
            val old =
                now.copy(
                    manifest = now.manifest.copy(databaseVersion = 1),
                    tables = now.tables - setOf("workout_session", "session_exercise", "set_entry"),
                )

            assertEquals(RestoreResult.Done, restorer.restore(old))
            assertEquals(BenchPress, db.exercises().byId(BenchPress.id))
            assertEquals(emptyList<Any>(), db.workouts().sets(FirstSet.sessionExerciseId))
        }

    @Test
    fun `a backup from version 2 gets the columns that came later`() =
        runTest {
            db.logFirstSet()
            val now = backup()
            val exercise = now.tables.getValue("exercise").map { JsonObject(it - "needs_text" - "position") }
            val old =
                now.copy(
                    manifest = now.manifest.copy(databaseVersion = 2),
                    tables =
                        now.tables + ("exercise" to exercise),
                )

            assertEquals(RestoreResult.Done, restorer.restore(old))
            assertEquals(now.tables, backup().tables)
        }

    @Test
    fun `a backup from version 3 has no plan yet`() =
        runTest {
            db.logFirstSet()
            val now = backup()
            val tables = now.tables - setOf("plan", "plan_day", "plan_change")
            val old = now.copy(manifest = now.manifest.copy(databaseVersion = 3), tables = tables)
            db.insertPlan()

            assertEquals(RestoreResult.Done, restorer.restore(old))
            assertEquals(now.tables, backup().tables)
        }

    @Test
    fun `a plan comes back with its days and changes`() =
        runTest {
            db.logFirstSet()
            db.insertPlan()
            val saved = backup()
            db.deleteEverything()

            assertEquals(RestoreResult.Done, restorer.restore(saved))
            assertEquals(listOf(PushPlan), db.everyRow().plans())
            assertEquals(listOf(MondayPush), db.everyRow().planDays())
            assertEquals(listOf(MovedPush), db.everyRow().planChanges())
        }

    @Test
    fun `a backup from version 5 has no food yet`() =
        runTest {
            db.logFirstSet()
            val now = backup()
            val tables =
                now.tables.filterKeys {
                    !it.startsWith("food") && !it.startsWith("recipe") && it != "nutrition_target"
                }
            val old = now.copy(manifest = now.manifest.copy(databaseVersion = 5), tables = tables)
            db.insertFood()

            assertEquals(RestoreResult.Done, restorer.restore(old))
            assertEquals(now.tables, backup().tables)
        }

    @Test
    fun `food comes back with its values, its portions and the targets`() =
        runTest {
            db.insertFood()
            val saved = backup()
            db.deleteEverything()

            assertEquals(RestoreResult.Done, restorer.restore(saved))
            assertEquals(saved.tables, backup().tables)
            assertEquals("Unknown stays unknown", CookedRice, db.everyRow().foodVariants().single())
        }

    @Test
    fun `a backup from version 6 has no recipes yet`() =
        runTest {
            db.insertFood()
            val now = backup()
            val tables = now.tables.filterKeys { !it.startsWith("recipe") }
            val old = now.copy(manifest = now.manifest.copy(databaseVersion = 6), tables = tables.withoutServings())
            db.insertRecipe()

            assertEquals(RestoreResult.Done, restorer.restore(old))
            assertEquals(now.tables, backup().tables)
        }

    @Test
    fun `a backup from version 8 has no water yet`() =
        runTest {
            db.insertFood()
            val now = backup()
            val old = now.copy(manifest = now.manifest.copy(databaseVersion = 8), tables = now.tables - "water_entry")
            db.food().save(MorningWater)

            assertEquals(RestoreResult.Done, restorer.restore(old))
            assertEquals(now.tables, backup().tables)
        }

    @Test
    fun `water comes back, but never less than nothing`() =
        runTest {
            db.food().save(MorningWater)
            val saved = backup()
            db.deleteEverything()

            assertEquals(RestoreResult.Done, restorer.restore(saved))
            assertEquals(listOf(MorningWater), db.everyRow().water())
            val broken =
                saved.tables.getValue("water_entry").map {
                    JsonObject(it + ("millilitres" to JsonPrimitive(-250)))
                }
            assertEquals(
                RestoreResult.Damaged,
                restorer.restore(saved.copy(tables = saved.tables + ("water_entry" to broken))),
            )
        }

    @Test
    fun `a backup from version 9 has no planned meals yet`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            val now = backup()
            val entries = now.tables.getValue("food_entry").map { JsonObject(it - "planned_meal_id") }
            val tables = now.tables - setOf("meal", "meal_item", "planned_meal") + ("food_entry" to entries)
            val old = now.copy(manifest = now.manifest.copy(databaseVersion = 9), tables = tables)
            db.insertMeals()

            assertEquals(RestoreResult.Done, restorer.restore(old))
            assertEquals(now.tables, backup().tables)
        }

    @Test
    fun `planned meals come back, and the eaten one stays eaten`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            db.insertMeals()
            val saved = backup()
            db.deleteEverything()

            assertEquals(RestoreResult.Done, restorer.restore(saved))
            assertEquals(listOf(RiceTwice), db.everyRow().meals())
            assertEquals(listOf(RiceItem, CurdRiceItem), db.everyRow().mealItems())
            assertEquals(listOf(PlannedLunch, PlannedCurdRice), db.everyRow().plannedMeals())
            assertTrue(db.meals().isEaten(PlannedLunch.id))
            assertFalse(db.meals().isEaten(PlannedCurdRice.id))
        }

    @Test
    fun `a backup from version 10 has no kitchen yet`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            val now = backup()
            val foods = now.tables.getValue("food").map { JsonObject(it - "made_from_id") }
            val tables = now.tables - KitchenTables + ("food" to foods)
            val old = now.copy(manifest = now.manifest.copy(databaseVersion = 10), tables = tables)
            db.insertKitchen()

            assertEquals(RestoreResult.Done, restorer.restore(old))
            assertEquals(now.tables, backup().tables)
        }

    @Test
    fun `the kitchen and the shopping list come back`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            db.insertKitchen()
            val saved = backup()
            db.deleteEverything()
            assertTrue(backup().tables.none { (_, rows) -> rows.isNotEmpty() })

            assertEquals(RestoreResult.Done, restorer.restore(saved))
            assertEquals(listOf(RiceAtHome), db.kitchen().items())
            assertEquals(ShoppingList, db.kitchen().list())
            assertEquals(listOf(BuyCurdRice), db.kitchen().listRecipes())
            assertEquals(listOf(BuyCookedRice), db.kitchen().listFoods())
            assertEquals(listOf(RiceInTheBag), db.kitchen().listItems())
        }

    @Test
    fun `a shopping list that can not be is refused`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            db.insertKitchen()
            val before = backup()
            val headless = before.copy(tables = before.tables + ("shopping_list" to emptyList()))
            assertEquals(RestoreResult.Damaged, restorer.restore(headless))
            listOf(
                "shopping_recipe" to "half_servings",
                "shopping_food" to "planned_grams",
                "shopping_item" to "ticked_grams",
            ).forEach { (table, column) ->
                val rows = before.tables.getValue(table).map { JsonObject(it + (column to JsonPrimitive(-1))) }
                val damaged = before.copy(tables = before.tables + (table to rows))
                assertEquals("$table with less than nothing", RestoreResult.Damaged, restorer.restore(damaged))
            }
            assertEquals(before.tables, backup().tables)
        }

    @Test
    fun `a backup from version 11 has no prices yet`() =
        runTest {
            db.insertFood()
            val now = backup()
            val foods = now.tables.getValue("food").map { JsonObject(it - "sold_by" - "sold_grams") }
            val entries = now.tables.getValue("food_entry").map { JsonObject(it - "paise") }
            val tables =
                now.tables - setOf("food_price", "food_budget") + mapOf("food" to foods, "food_entry" to entries)
            val old = now.copy(manifest = now.manifest.copy(databaseVersion = 11), tables = tables)
            db.insertPrices()

            assertEquals(RestoreResult.Done, restorer.restore(old))
            assertEquals(now.tables, backup().tables)
        }

    @Test
    fun `prices and the budget come back, and impossible ones are refused`() =
        runTest {
            db.insertFood()
            db.insertPrices()
            val saved = backup()
            db.deleteEverything()

            assertEquals(RestoreResult.Done, restorer.restore(saved))
            assertEquals(listOf(RicePrice), db.food().prices())
            assertEquals(listOf(FirstBudget), db.food().budgets())
            listOf(
                Triple("food_price", "grams", 0),
                Triple("food_price", "paise", -1),
                Triple("food_budget", "rupees_a_month", -1),
                Triple("food_entry", "paise", -1),
                Triple("food", "sold_grams", 50),
            ).forEach { (table, column, value) ->
                val rows = saved.tables.getValue(table).map { JsonObject(it + (column to JsonPrimitive(value))) }
                val damaged = saved.copy(tables = saved.tables + (table to rows))
                assertEquals("$table.$column = $value", RestoreResult.Damaged, restorer.restore(damaged))
            }
            assertEquals(saved.tables, backup().tables)
        }

    @Test
    fun `a part of a meal without an amount is refused`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            db.insertMeals()
            val before = backup()
            listOf(
                "meal_item" to "grams",
                "meal_item" to "food_variant_id",
                "meal_item" to "half_servings",
                "planned_meal" to "meal_id",
            ).forEach { (table, column) ->
                val rows = before.tables.getValue(table).map { JsonObject(it + (column to JsonNull)) }
                val damaged = before.copy(tables = before.tables + (table to rows))
                assertEquals("$table without $column", RestoreResult.Damaged, restorer.restore(damaged))
            }
            assertEquals(before.tables, backup().tables)
        }

    @Test
    fun `a recipe comes back with its ingredients and steps`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            val saved = backup()
            db.deleteEverything()

            assertEquals(RestoreResult.Done, restorer.restore(saved))
            assertEquals(listOf(CurdRice), db.everyRow().recipes())
            assertEquals(listOf(RiceInCurdRice), db.everyRow().recipeIngredients())
            assertEquals(listOf(MashTheRice), db.everyRow().recipeSteps())
            assertEquals(saved.tables, backup().tables)
        }

    @Test
    fun `an entry is a food or a recipe, and never both`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            val before = backup()
            val entries = before.tables.getValue("food_entry").map { JsonObject(it + ("grams" to JsonPrimitive(200))) }
            val damaged = before.copy(tables = before.tables + ("food_entry" to entries))

            assertEquals(RestoreResult.Damaged, restorer.restore(damaged))
            assertEquals(before.tables, backup().tables)
        }

    @Test
    fun `an amount below zero is refused`() =
        runTest {
            db.insertFood()
            val before = backup()
            val entry = JsonObject(before.tables.getValue("food_entry").single() + ("grams" to JsonPrimitive(-200)))
            val damaged = before.copy(tables = before.tables + ("food_entry" to listOf(entry)))

            assertEquals(RestoreResult.Damaged, restorer.restore(damaged))
            assertEquals(before.tables, backup().tables)
        }

    @Test
    fun `a moved workout without its new day is refused`() =
        refuses { tables ->
            val change =
                mapOf(
                    "id" to JsonPrimitive("change"),
                    "plan_id" to JsonPrimitive("plan"),
                    "original_date" to JsonPrimitive("2026-12-21"),
                    "action" to JsonPrimitive("MOVED"),
                    "new_date" to JsonNull,
                    "updated_at" to JsonPrimitive(0),
                )
            tables + ("plan_change" to listOf(JsonObject(change)))
        }

    @Test
    fun `an older backup suggests more weight for lifts only`() {
        fun row(vararg columns: Pair<String, String>) =
            JsonObject(columns.associate { (k, v) -> k to JsonPrimitive(v) })
        val old =
            mapOf(
                "exercise" to
                    listOf(
                        row("id" to "bench", "log_type" to "WEIGHT_REPS", "load_type" to "EXTERNAL"),
                        row("id" to "carry", "log_type" to "TIME", "load_type" to "EXTERNAL"),
                    ),
                "routine_exercise" to
                    listOf("bench", "carry").map { row("exercise_id" to it, "progression" to "MANUAL") },
                "session_exercise" to listOf(row("exercise_id" to "bench")),
            )
        val new = old.upgradedFrom(4)
        assertEquals(
            listOf("ADD_WEIGHT", "MANUAL"),
            new.getValue("routine_exercise").map { it.getValue("progression").jsonPrimitive.content },
        )
        assertTrue(new.getValue("routine_exercise").all { it["weight_step_g"] == JsonNull })
        assertEquals(JsonNull, new.getValue("session_exercise").single()["step_answer"])
    }

    @Test
    fun `a backup that an older release wrote comes back whole`() =
        runTest {
            Releases.forEach { (release, version) ->
                val file = checkNotNull(javaClass.getResourceAsStream("/backups/$release.zip"))
                val old = BackupReader(ZorliftDatabase.VERSION).read(file) as BackupResult.Good
                assertEquals(release, version, old.manifest.databaseVersion)
                assertTrue(release, old.tables.values.none { it.isEmpty() })

                assertEquals(release, RestoreResult.Done, restorer.restore(old))
                val now = backup().tables
                old.tables.forEach { (table, rows) ->
                    val sameColumns = now.getValue(table).map { JsonObject(it.filterKeys(rows.first()::containsKey)) }
                    assertEquals("$table in $release", rows.toList(), sameColumns)
                }
            }
        }

    @Test
    fun `every older version can be upgraded`() {
        assertEquals((1 until ZorliftDatabase.VERSION).toSet(), Upgrades.keys)
    }

    @Test
    fun `a set without its workout is refused`() = refuses { it + ("workout_session" to emptyList()) }

    @Test
    fun `a missing table is refused`() = refuses { it - "exercise_need" }

    @Test
    fun `a missing column is refused`() = refuses { it.changeSet { set -> JsonObject(set - "weight_g") } }

    @Test
    fun `text in place of a number is refused`() = refuses { it.changeSet("weight_g", JsonPrimitive("heavy")) }

    @Test
    fun `an unknown set type is refused`() = refuses { it.changeSet("type", JsonPrimitive("SOMETHING")) }

    @Test
    fun `a negative weight is refused`() = refuses { it.changeSet("weight_g", JsonPrimitive(-1)) }

    @Test
    fun `an empty required value is refused`() = refuses { it.changeSet("type", JsonNull) }

    @Test
    fun `a date that does not exist is refused`() =
        refuses { tables ->
            val session = tables.getValue("workout_session").single()
            tables + ("workout_session" to listOf(JsonObject(session + ("local_date" to JsonPrimitive("2026-02-30")))))
        }

    /** Tries a broken backup and checks that the data in the app is untouched. */
    private fun refuses(damage: (BackupTables) -> BackupTables) =
        runTest {
            db.logFirstSet()
            db.insertPlan()
            val before = backup()

            assertEquals(RestoreResult.Damaged, restorer.restore(before.copy(tables = damage(before.tables))))
            assertEquals(before.tables, backup().tables)
        }

    private fun BackupTables.changeSet(
        column: String,
        value: JsonElement,
    ) = changeSet { JsonObject(it + (column to value)) }

    private fun BackupTables.changeSet(change: (JsonObject) -> JsonObject) =
        this + ("set_entry" to getValue("set_entry").map(change))

    /** Before version 8 an entry was always a food. */
    private fun BackupTables.withoutServings() =
        this + ("food_entry" to getValue("food_entry").map { JsonObject(it - "recipe_id" - "half_servings") })

    private suspend fun backup(): BackupResult.Good {
        val out = ByteArrayOutputStream()
        BackupWriter(
            db,
            appVersion = "0.0.1",
            clock = Clock.fixed(Now, ZoneOffset.UTC),
        ).write(out, JsonObject(emptyMap()))
        return BackupReader(ZorliftDatabase.VERSION).read(ByteArrayInputStream(out.toByteArray())) as BackupResult.Good
    }

    private companion object {
        /** Each wrote its file in resources/backups itself. The number is its database version. */
        val Releases = mapOf("0.1.0" to 3, "0.2.0" to 5, "0.5.0" to 9, "0.8.0" to 12, "1.0.0-rc.1" to 12)
        val KitchenTables = setOf("kitchen_item", "shopping_list", "shopping_recipe", "shopping_food", "shopping_item")
    }
}
