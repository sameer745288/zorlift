package io.github.sameer745288.zorlift.data.backup

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

typealias BackupTables = Map<String, Collection<JsonObject>>

/**
 * Turns the tables of an older backup into those of the current database, one version at a time.
 * Every database migration needs its step here.
 */
internal fun BackupTables.upgradedFrom(version: Int): BackupTables =
    Upgrades
        .filterKeys { it >= version }
        .toSortedMap()
        .values
        .fold(this) { tables, upgrade -> upgrade(tables) }

/** The key is the version that the step starts from. */
internal val Upgrades: Map<Int, (BackupTables) -> BackupTables> =
    mapOf(
        1 to
            { tables ->
                tables +
                    listOf("workout_session", "session_exercise", "set_entry").associateWith { emptyList() }
            },
        2 to
            { tables ->
                tables
                    .withColumns("exercise", "needs_text" to JsonNull, "position" to JsonPrimitive(0))
                    .withColumns("exercise_muscle", "position" to JsonPrimitive(0))
            },
        3 to { tables -> tables + listOf("plan", "plan_day", "plan_change").associateWith { emptyList() } },
        4 to
            { tables ->
                tables
                    .withColumns("routine_exercise", "weight_step_g" to JsonNull)
                    .withColumns("session_exercise", "step_answer" to JsonNull)
                    .suggestingMoreWeight()
            },
        5 to
            { tables ->
                tables +
                    listOf(
                        "food_source",
                        "food",
                        "food_variant",
                        "food_portion",
                        "food_entry",
                        "nutrition_target",
                    ).associateWith { emptyList() }
            },
        6 to
            { tables ->
                tables + listOf("recipe", "recipe_ingredient", "recipe_step").associateWith { emptyList() }
            },
        7 to
            { tables ->
                tables.withColumns("food_entry", "recipe_id" to JsonNull, "half_servings" to JsonNull)
            },
        8 to { tables -> tables + ("water_entry" to emptyList()) },
        9 to
            { tables ->
                tables.withColumns("food_entry", "planned_meal_id" to JsonNull) +
                    listOf("meal", "meal_item", "planned_meal").associateWith { emptyList() }
            },
        10 to
            { tables ->
                tables.withColumns("food", "made_from_id" to JsonNull) +
                    listOf("kitchen_item", "shopping_list", "shopping_recipe", "shopping_food", "shopping_item")
                        .associateWith { emptyList() }
            },
        11 to
            { tables ->
                tables
                    .withColumns("food", "sold_by" to JsonNull, "sold_grams" to JsonNull)
                    .withColumns("food_entry", "paise" to JsonNull) +
                    listOf("food_price", "food_budget").associateWith { emptyList() }
            },
    )

/** The same as in the database migration. */
private fun BackupTables.suggestingMoreWeight(): BackupTables {
    val lifts =
        getValue("exercise")
            .filter { it["log_type"] == JsonPrimitive("WEIGHT_REPS") && it["load_type"] == JsonPrimitive("EXTERNAL") }
            .map { it["id"] }
            .toSet()
    val exercises =
        getValue("routine_exercise").changed {
            if (it["exercise_id"] in lifts) JsonObject(it + ("progression" to JsonPrimitive("ADD_WEIGHT"))) else it
        }
    return this + ("routine_exercise" to exercises)
}

private fun BackupTables.withColumns(
    table: String,
    vararg columns: Pair<String, JsonElement>,
): BackupTables = this + (table to getValue(table).changed { JsonObject(it + columns) })

private fun Collection<JsonObject>.changed(change: (JsonObject) -> JsonObject): Collection<JsonObject> =
    ChangedRows(this, change)

/** Changes a row only when it is read, so that never all of them are in memory. */
private class ChangedRows(
    private val rows: Collection<JsonObject>,
    private val change: (JsonObject) -> JsonObject,
) : AbstractCollection<JsonObject>() {
    override val size: Int get() = rows.size

    override fun iterator(): Iterator<JsonObject> = rows.asSequence().map(change).iterator()
}
