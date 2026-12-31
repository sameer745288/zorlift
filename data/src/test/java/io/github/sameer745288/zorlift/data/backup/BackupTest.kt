package io.github.sameer745288.zorlift.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.MorningWater
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.database.insertFood
import io.github.sameer745288.zorlift.data.database.insertKitchen
import io.github.sameer745288.zorlift.data.database.insertMeals
import io.github.sameer745288.zorlift.data.database.insertPlan
import io.github.sameer745288.zorlift.data.database.insertPrices
import io.github.sameer745288.zorlift.data.database.insertRecipe
import io.github.sameer745288.zorlift.data.database.logFirstSet
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val db = ZorliftDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val writer = BackupWriter(db, appVersion = "0.0.1", clock = Clock.fixed(Now, ZoneOffset.UTC))
    private val reader = BackupReader(databaseVersion = ZorliftDatabase.VERSION)

    @After
    fun close() = db.close()

    @Test
    fun `a backup holds every table and every row`() =
        runTest {
            db.logFirstSet()
            db.insertPlan()
            db.insertFood()
            db.insertRecipe()
            db.food().save(MorningWater)
            db.insertMeals()
            db.insertKitchen()
            db.insertPrices()

            val backup = read(backup()) as BackupResult.Good

            assertEquals(ZorliftDatabase.VERSION, backup.manifest.databaseVersion)
            assertEquals(Now.toEpochMilli(), backup.manifest.createdAt)
            assertEquals(
                mapOf(
                    "body_measurement" to 0,
                    "exercise" to 1,
                    "exercise_muscle" to 0,
                    "exercise_need" to 0,
                    "food" to 1,
                    "food_budget" to 1,
                    "food_entry" to 2,
                    "food_portion" to 1,
                    "food_price" to 1,
                    "food_source" to 1,
                    "food_variant" to 1,
                    "kitchen_item" to 1,
                    "meal" to 1,
                    "meal_item" to 2,
                    "nutrition_target" to 1,
                    "owned_equipment" to 0,
                    "plan" to 1,
                    "plan_change" to 1,
                    "plan_day" to 1,
                    "planned_meal" to 2,
                    "recipe" to 1,
                    "recipe_ingredient" to 1,
                    "recipe_step" to 1,
                    "routine" to 1,
                    "routine_exercise" to 1,
                    "session_exercise" to 1,
                    "set_entry" to 1,
                    "shopping_food" to 1,
                    "shopping_item" to 1,
                    "shopping_list" to 1,
                    "shopping_recipe" to 1,
                    "water_entry" to 1,
                    "workout_session" to 1,
                ),
                backup.tables.mapValues { it.value.size },
            )
            val set = backup.tables.getValue("set_entry").single()
            assertEquals(JsonPrimitive(72_500), set["weight_g"])
            assertEquals("Unknown must not turn into 0", JsonNull, set["bodyweight_g"])
        }

    @Test
    fun `an empty app can be backed up`() =
        runTest {
            val backup = read(backup()) as BackupResult.Good
            assertEquals(0, backup.tables.values.sumOf { it.size })
        }

    @Test
    fun `a changed number is noticed`() =
        runTest {
            db.logFirstSet()
            val changed =
                rewrite(backup()) { path, text ->
                    if (path == "training/set_entry.json") text.replace("72500", "82500") else text
                }
            assertEquals(BackupResult.Damaged, read(changed))
        }

    @Test
    fun `the settings are in the file and are checked too`() =
        runTest {
            assertEquals(Settings, (read(backup()) as BackupResult.Good).settings)
            val changed = rewrite(backup()) { path, text -> if (path == SETTINGS_PATH) "{}" else text }
            assertEquals(BackupResult.Damaged, read(changed))
            val missing = rewrite(backup()) { path, text -> text.takeUnless { path == SETTINGS_PATH } }
            assertEquals(BackupResult.Damaged, read(missing))
        }

    @Test
    fun `a table with something else than rows is noticed`() =
        runTest {
            val empty = "[]".toByteArray().sha256()
            listOf("[1]", "{}", "[{}", "Just some text").forEach { text ->
                val changed =
                    rewrite(backup()) { path, old ->
                        when (path) {
                            MANIFEST_PATH -> {
                                old.replace(
                                    "\"rows\":0,\"sha256\":\"$empty\"",
                                    "\"rows\":1,\"sha256\":\"${text.toByteArray().sha256()}\"",
                                )
                            }

                            SETTINGS_PATH -> {
                                old
                            }

                            else -> {
                                text
                            }
                        }
                    }
                assertEquals(text, BackupResult.Damaged, read(changed))
            }
        }

    /** Ten years of food do not fit into the memory of a phone as rows. */
    @Test
    fun `an old backup is upgraded one row at a time`() {
        var read = 0
        val rows =
            object : AbstractCollection<JsonObject>() {
                override val size = 3

                override fun iterator() =
                    iterator {
                        repeat(size) {
                            read++
                            yield(buildJsonObject { put("id", it) })
                        }
                    }
            }

        val entries = mapOf("food" to rows, "food_entry" to rows).upgradedFrom(11).getValue("food_entry")
        assertEquals(0, read)

        assertEquals(setOf("id", "paise"), entries.first().keys)
        assertEquals(1, read)
        assertEquals(3, entries.size)
    }

    @Test
    fun `a missing table is noticed`() =
        runTest {
            val changed = rewrite(backup()) { path, text -> text.takeUnless { path == "training/routine.json" } }
            assertEquals(BackupResult.Damaged, read(changed))
        }

    @Test
    fun `a file cut short is noticed`() =
        runTest {
            db.logFirstSet()
            val whole = backup()
            assertEquals(BackupResult.Damaged, read(whole.copyOf(whole.size / 2)))
        }

    @Test
    fun `a backup from a newer app is refused`() =
        runTest {
            val older = BackupReader(databaseVersion = ZorliftDatabase.VERSION - 1)
            assertEquals(BackupResult.TooNew, older.read(ByteArrayInputStream(backup())))
        }

    @Test
    fun `another file is not a backup`() {
        assertEquals(BackupResult.NotABackup, read("Just some text".toByteArray()))
        assertEquals(BackupResult.NotABackup, read(ByteArray(0)))
    }

    @Test
    fun `a file that unpacks to something huge is refused`() =
        runTest {
            val small = BackupReader(databaseVersion = ZorliftDatabase.VERSION, maxBytes = 500)
            assertEquals(BackupResult.Damaged, small.read(ByteArrayInputStream(backup())))
        }

    private fun read(bytes: ByteArray) = reader.read(ByteArrayInputStream(bytes))

    private suspend fun backup(): ByteArray = ByteArrayOutputStream().also { writer.write(it, Settings) }.toByteArray()

    /** Copies the ZIP with changed text. A file is left out when [change] returns null. */
    private fun rewrite(
        backup: ByteArray,
        change: (path: String, text: String) -> String?,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { target ->
            ZipInputStream(ByteArrayInputStream(backup)).use { source ->
                generateSequence { source.nextEntry }.forEach { entry ->
                    change(entry.name, source.readBytes().decodeToString())?.let { text ->
                        target.putNextEntry(ZipEntry(entry.name))
                        target.write(text.toByteArray())
                        target.closeEntry()
                    }
                }
            }
        }
        return out.toByteArray()
    }

    private companion object {
        val Settings = buildJsonObject { put("name", "Asha") }
    }
}
