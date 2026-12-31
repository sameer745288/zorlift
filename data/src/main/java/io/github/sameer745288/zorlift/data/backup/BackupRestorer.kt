package io.github.sameer745288.zorlift.data.backup

import android.content.Context
import android.database.SQLException
import androidx.room3.PooledConnection
import androidx.room3.Transactor
import androidx.room3.executeSQL
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import io.github.sameer745288.zorlift.data.database.EveryRowDao
import io.github.sameer745288.zorlift.data.database.FoodEntryEntity
import io.github.sameer745288.zorlift.data.database.PlanAction
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.backup.RestoreResult
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.time.DateTimeException

/** So many rows at a time, with a chance to cancel in between. */
private const val ROWS_AT_ONCE = 200

class BackupRestorer(
    private val context: Context,
    private val database: ZorliftDatabase,
) {
    /**
     * Replaces everything in the database with [backup], or changes nothing at all.
     * The backup is tried out in a separate database first, and [onTried] is told how many more rows fit.
     * It can be cancelled until [mayReplace] has been asked. After that, [onSaved] gets the rows that are written.
     */
    suspend fun restore(
        backup: BackupResult.Good,
        onTried: (rows: Int) -> Unit = {},
        mayReplace: () -> Boolean = { true },
        onSaved: (table: String, rows: List<JsonObject>) -> Unit = { _, _ -> },
    ): RestoreResult {
        val tables = backup.tables.upgradedFrom(backup.manifest.databaseVersion)
        if (!canBeUsed(tables, onTried)) return RestoreResult.Damaged
        if (!mayReplace()) return RestoreResult.Cancelled
        return withContext(NonCancellable) {
            try {
                database.replaceEverythingWith(tables, onSaved)
                database.invalidationTracker.refreshAsync()
                RestoreResult.Done
            } catch (_: SQLException) {
                RestoreResult.CouldNotSave
            }
        }
    }

    private suspend fun canBeUsed(
        tables: BackupTables,
        onTried: (rows: Int) -> Unit,
    ): Boolean {
        val trial = ZorliftDatabase.inMemory(context)
        return try {
            val names = trial.useReaderConnection { it.tableNames() }
            if (tables.keys != names.toSet()) return false
            trial.replaceEverythingWith(tables) { _, rows -> onTried(rows.size) }
            names.forEach { ReadTable.getValue(it)(trial.everyRow()) }
            trial.everyRow().makesSense()
        } catch (_: SQLException) {
            false
        } catch (_: IllegalArgumentException) {
            // A row that does not fit its table, or a name that the app does not know.
            false
        } catch (_: DateTimeException) {
            false
        } finally {
            trial.close()
        }
    }
}

/** Also from the file itself, where SQLite would otherwise leave deleted rows until it needs the room. */
internal suspend fun ZorliftDatabase.deleteEverything() {
    useWriterConnection { connection ->
        connection.usePrepared("PRAGMA secure_delete = ON") { it.step() }
        connection.withTransaction(Transactor.SQLiteTransactionType.IMMEDIATE) {
            replaceEverythingWith(tableNames().associateWith { emptyList() }, onSaved = { _, _ -> })
        }
        connection.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { it.step() }
    }
    invalidationTracker.refreshAsync()
}

/** One transaction, so that a crash or a full disk in the middle leaves the old data in place. */
private suspend fun ZorliftDatabase.replaceEverythingWith(
    tables: BackupTables,
    onSaved: (table: String, rows: List<JsonObject>) -> Unit,
) = useWriterConnection { connection ->
    connection.withTransaction(
        Transactor.SQLiteTransactionType.IMMEDIATE,
    ) { replaceEverythingWith(tables, onSaved) }
}

private suspend fun PooledConnection.replaceEverythingWith(
    tables: BackupTables,
    onSaved: (table: String, rows: List<JsonObject>) -> Unit,
) {
    val order = tablesParentsFirst()
    // An exercise can be a copy of one further down the list. This checks such links at the end.
    executeSQL("PRAGMA defer_foreign_keys = ON")
    order.reversed().forEach { executeSQL("DELETE FROM `$it`") }
    order.forEach { table ->
        tables.getValue(table).asSequence().chunked(ROWS_AT_ONCE).forEach { rows ->
            currentCoroutineContext().ensureActive()
            insertAll(table, rows)
            onSaved(table, rows)
        }
    }
}

/** Reading fails on an unknown name or a date that does not exist. A new table has to be added here. */
private val ReadTable: Map<String, suspend (EveryRowDao) -> Unit> =
    mapOf(
        "body_measurement" to { it.measurements() },
        "exercise" to { it.exercises() },
        "exercise_muscle" to { it.exerciseMuscles() },
        "exercise_need" to { it.exerciseNeeds() },
        "food" to { it.foods() },
        "food_budget" to { it.foodBudgets() },
        "food_entry" to { it.foodEntries() },
        "food_portion" to { it.foodPortions() },
        "food_price" to { it.foodPrices() },
        "food_source" to { it.foodSources() },
        "food_variant" to { it.foodVariants() },
        "kitchen_item" to { it.kitchenItems() },
        "meal" to { it.meals() },
        "meal_item" to { it.mealItems() },
        "nutrition_target" to { it.nutritionTargets() },
        "owned_equipment" to { it.ownedEquipment() },
        "plan" to { it.plans() },
        "plan_change" to { it.planChanges() },
        "plan_day" to { it.planDays() },
        "planned_meal" to { it.plannedMeals() },
        "recipe" to { it.recipes() },
        "recipe_ingredient" to { it.recipeIngredients() },
        "recipe_step" to { it.recipeSteps() },
        "routine" to { it.routines() },
        "routine_exercise" to { it.routineExercises() },
        "session_exercise" to { it.sessionExercises() },
        "set_entry" to { it.sets() },
        "shopping_food" to { it.shoppingFoods() },
        "shopping_item" to { it.shoppingItems() },
        "shopping_list" to { it.shoppingLists() },
        "shopping_recipe" to { it.shoppingRecipes() },
        "water_entry" to { it.water() },
        "workout_session" to { it.sessions() },
    )

/** Only what can never be true. A backup that Zorlift made must always pass. */
private suspend fun EveryRowDao.makesSense(): Boolean {
    val sets =
        sets().all { set ->
            listOf(set.weightGrams, set.reps, set.seconds, set.bodyweightGrams).all { it == null || it >= 0 } &&
                (set.repsLeft == null || set.repsLeft in 0..3)
        }
    val targets =
        routineExercises().all { it.sets >= 0 && it.restSeconds >= 0 } &&
            sessionExercises().all { it.sets >= 0 && it.restSeconds >= 0 }
    val plans =
        plans().all { it.weeks == null || it.weeks > 0 } &&
            planChanges().all { (it.action == PlanAction.MOVED) == (it.newDate != null) }
    return sets && targets && plans && measurements().all { it.value >= 0 } && foodMakesSense() &&
        recipesMakeSense() && mealsMakeSense() && shoppingMakesSense()
}

private suspend fun EveryRowDao.foodMakesSense(): Boolean {
    val nutrition = foodVariants().map { it.nutrition } + foodEntries().map { it.nutrition }
    val values = nutrition.flatMap { listOf(it.kcalTenths, it.proteinMilligrams, it.carbsMilligrams, it.fatMilligrams) }
    val targets =
        nutritionTargets().flatMap { listOf(it.kcal, it.proteinGrams, it.fatGrams, it.waterMillilitres) }
    return (values + targets).all { it == null || it >= 0 } &&
        foodPortions().all { it.grams > 0 } && foodEntries().all { it.saysHowMuch() } &&
        water().all { it.millilitres > 0 } && pricesMakeSense()
}

private suspend fun EveryRowDao.pricesMakeSense(): Boolean =
    foods().all { (it.soldBy == null) == (it.soldGrams == null) && (it.soldGrams == null || it.soldGrams > 0) } &&
        foodEntries().all { it.paise == null || it.paise >= 0 } &&
        foodPrices().all { it.paise > 0 && it.amount > 0 && it.grams > 0 } &&
        foodBudgets().all { it.rupeesAMonth == null || it.rupeesAMonth > 0 }

/** Either the grams of a food or the servings of a recipe. */
private fun FoodEntryEntity.saysHowMuch(): Boolean = saysHowMuch(foodVariantId, grams, recipeId, halfServings)

private fun saysHowMuch(
    foodVariantId: String?,
    grams: Int?,
    recipeId: String?,
    halfServings: Int?,
): Boolean =
    if (recipeId == null) {
        halfServings == null && grams != null && grams > 0
    } else {
        halfServings != null && halfServings > 0 && grams == null && foodVariantId == null
    }

private suspend fun EveryRowDao.recipesMakeSense(): Boolean =
    recipes().all { it.servings > 0 && it.minutes > 0 && (it.cookedGrams == null || it.cookedGrams > 0) } &&
        recipeIngredients().all { it.grams > 0 } && recipeSteps().all { it.minutes == null || it.minutes > 0 }

/** A part of a meal always is something that Zorlift knows. */
private suspend fun EveryRowDao.mealsMakeSense(): Boolean =
    mealItems().all {
        (it.foodVariantId != null || it.recipeId != null) &&
            saysHowMuch(it.foodVariantId, it.grams, it.recipeId, it.halfServings)
    } && plannedMeals().all { (it.mealId == null) != (it.recipeId == null) }

private suspend fun EveryRowDao.shoppingMakesSense(): Boolean {
    val lists = shoppingLists().size
    val isEmpty = shoppingRecipes().isEmpty() && shoppingFoods().isEmpty() && shoppingItems().isEmpty()
    return (lists == 1 || (lists == 0 && isEmpty)) &&
        shoppingRecipes().all { it.halfServings >= 0 && it.plannedHalfServings >= 0 } &&
        shoppingFoods().all { it.plannedGrams > 0 } &&
        shoppingItems().all { it.tickedGrams == null || it.tickedGrams >= 0 }
}
