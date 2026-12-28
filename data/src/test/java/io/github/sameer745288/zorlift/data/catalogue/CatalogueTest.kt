package io.github.sameer745288.zorlift.data.catalogue

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.BenchPress
import io.github.sameer745288.zorlift.data.database.FirstSet
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.database.logFirstSet
import io.github.sameer745288.zorlift.data.training.RoomExerciseRepository
import io.github.sameer745288.zorlift.data.training.toEquipment
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.sections
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class CatalogueTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ZorliftDatabase.inMemory(context)
    private val file = context.assets.open("exercises.json").use { it.readBytes().decodeToString() }
    private val catalogue = Json.decodeFromString<Catalogue>(file)
    private val later = Now.plusSeconds(60)

    @After
    fun close() = db.close()

    @Test
    fun `the library shows the whole catalogue in its groups`() =
        runTest {
            val library = repository().all.first()
            assertEquals(catalogue.exercises.map { it.id }, library.map { it.id })
            assertEquals(
                listOf(9, 7, 9, 5, 3, 2, 3, 3),
                library.sections().map { it.exercises.size },
            )
            val deadlift = library.single { it.id == "deadlift" }
            assertEquals(EquipmentGroup.BARBELL, deadlift.equipment)
            assertEquals(listOf("glutes", "hamstrings", "back"), deadlift.muscles)
            assertEquals("You need a barbell and floor space.", deadlift.needs)
            assertEquals(setOf(Equipment.BARBELL), deadlift.requires)
            assertEquals(
                "Every item in the catalogue is known",
                catalogue.exercises.filter { it.needs.isEmpty() }.map { it.id },
                library.filter { it.requires.isEmpty() }.map { it.id },
            )
            assertTrue(catalogue.exercises.flatMap { it.needs }.all { listOf(it).toEquipment().size == 1 })
            assertEquals(3, deadlift.steps.size)
            assertEquals(listOf("kettlebell-swing", "glute-bridge"), deadlift.swaps.map { it.exerciseId })
        }

    @Test
    fun `an update without changes writes nothing`() =
        runTest {
            repository(at = Now).all.first()
            repository(at = later).all.first()
            assertTrue(db.exercises().library().all { it.updatedAt == Now })
        }

    @Test
    fun `an update corrects an exercise and keeps its history`() =
        runTest {
            db.logFirstSet()
            db.exercises().save(BenchPress.copy(archivedAt = Now))
            repository(at = later).all.first()

            val bench = checkNotNull(db.exercises().byId(BenchPress.id))
            assertEquals("Lie with your eyes under the bar and your feet flat.", bench.steps.lines().first())
            assertEquals("Archiving is the choice of the user", Now, bench.archivedAt)
            assertEquals(Now to later, bench.createdAt to bench.updatedAt)
            assertEquals(listOf(FirstSet), db.workouts().sets(FirstSet.sessionExerciseId))
        }

    @Test
    fun `the library fills itself again after a restore`() =
        runTest {
            val repository = repository()
            val before = repository.all.first()
            db.exercises().muscles().forEach { db.exercises().deleteMuscles(it.exerciseId) }
            assertNotEquals("One update is enough otherwise", before, repository.all.first())

            repository.updateAgain()
            assertEquals(before, repository.all.first())
        }

    @Test
    fun `an exercise the user made is left alone`() =
        runTest {
            val own = BenchPress.copy(id = "own", name = "Zercher squat", isBuiltIn = false, demoId = null)
            db.exercises().insert(own)
            assertEquals(
                "own",
                repository()
                    .all
                    .first()
                    .last()
                    .id,
            )
            assertEquals(own, db.exercises().byId("own"))
        }

    @Test
    fun `every item is complete`() {
        val items = catalogue.exercises
        assertEquals("IDs are used once", items.size, items.map { it.id }.toSet().size)
        items.forEach {
            assertTrue(it.id, it.muscles.isNotEmpty() && it.steps.isNotEmpty())
            assertTrue(it.id, it.steps.none { step -> step.isBlank() || '\n' in step })
            assertTrue(it.id, listOf(it.name, it.needsText, it.tip, it.source, it.licence).none(String::isBlank))
            assertTrue(it.id, it.reviewStatus in setOf("draft", "checked"))
        }
        val demos =
            context.assets
                .list("demos")
                .orEmpty()
                .toSet()
        assertEquals("Every demo belongs to an exercise", items.map { "${it.demo}.json" }.toSet(), demos)
    }

    @Test
    fun `every exercise with the same main muscle can take its place`() =
        catalogue.exercises.forEach { exercise ->
            val sameMuscle = catalogue.exercises.filter { it.muscles.first() == exercise.muscles.first() } - exercise
            assertEquals(exercise.id, sameMuscle.map { it.id }.sorted(), exercise.swaps.map { it.id }.sorted())
            assertTrue(exercise.id, exercise.swaps.none { it.why.isBlank() })
        }

    private fun repository(at: Instant = Now) =
        Clock.fixed(at, ZoneOffset.UTC).let { clock ->
            RoomExerciseRepository(db, clock, CatalogueImporter(db, clock) { file })
        }
}
