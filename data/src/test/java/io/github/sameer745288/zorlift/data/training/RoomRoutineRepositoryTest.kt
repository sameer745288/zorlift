package io.github.sameer745288.zorlift.data.training

import android.content.Context
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.BenchPress
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.PushA
import io.github.sameer745288.zorlift.data.database.PushABench
import io.github.sameer745288.zorlift.data.database.WorkoutBench
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.database.logFirstSet
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Progression
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.domain.training.moved
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomRoutineRepositoryTest {
    private val db = ZorliftDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    private val clock = Clock.fixed(Now.plusSeconds(60), ZoneOffset.UTC)
    private val repository = RoomRoutineRepository(db, clock)
    private val curl = BenchPress.copy(id = "curl", name = "Dumbbell curl", equipmentGroup = EquipmentGroup.DUMBBELLS)
    private val pull =
        Routine(
            id = "pull",
            name = "Pull A",
            exercises =
                listOf(
                    RoutineExercise(
                        "1",
                        BenchPress.id,
                        BenchPress.name,
                        LogType.WEIGHT_REPS,
                        usesBarbell = true,
                        usesWeight = true,
                        muscleGroup = MuscleGroup.CHEST,
                        Targets(sets = 4, repsMin = 6, repsMax = 8, restSeconds = 150, startWeightGrams = 72_500),
                    ),
                    RoutineExercise(
                        "2",
                        curl.id,
                        curl.name,
                        LogType.WEIGHT_REPS,
                        usesBarbell = false,
                        usesWeight = true,
                        muscleGroup = MuscleGroup.CHEST,
                    ),
                ),
        )

    @After
    fun close() = db.close()

    @Test
    fun `a routine is read back as it was saved, also after changes`() =
        runTest {
            addExercises()
            assertTrue(repository.save(pull))
            assertEquals(pull, repository.byId(pull.id))

            val changed = pull.copy(name = "Pull B", exercises = pull.exercises.moved(from = 1, to = 0))
            assertTrue(repository.save(changed))
            assertEquals(changed, repository.byId(pull.id))

            val together = changed.copy(exercises = changed.exercises.map { it.copy(supersetGroup = 1) })
            assertTrue(repository.save(together))
            assertEquals(together, repository.byId(pull.id))

            val shorter = changed.copy(exercises = changed.exercises.take(1))
            assertTrue(repository.save(shorter))
            assertEquals(shorter, repository.byId(pull.id))
            assertEquals(listOf(shorter), repository.withExercises.first())
        }

    @Test
    fun `a timed exercise keeps its time and stores no reps`() =
        runTest {
            db.exercises().insert(BenchPress.copy(logType = LogType.TIME, loadType = LoadType.NONE))
            val plank =
                pull.exercises.first().copy(
                    logType = LogType.TIME,
                    usesWeight = false,
                    needsWeight = false,
                    targets = Targets(seconds = 60),
                )
            repository.save(pull.copy(exercises = listOf(plank)))
            assertEquals(listOf(plank), repository.byId(pull.id)?.exercises)
            val saved = db.routines().exercises(pull.id).single()
            assertEquals(listOf(null, null, 60), listOf(saved.repsMin, saved.repsMax, saved.secondsTarget))
        }

    @Test
    fun `editing one target changes neither past workouts nor the other targets`() =
        runTest {
            db.logFirstSet()
            val routine = checkNotNull(repository.byId(PushA.id))
            repository.save(
                routine.copy(exercises = routine.exercises.map { it.copy(targets = it.targets.withSets(9)) }),
            )

            assertEquals(listOf(WorkoutBench), db.workouts().exercises(WorkoutBench.sessionId).map { it.target })
            val saved = db.routines().exercises(PushA.id).single()
            assertEquals(9, saved.sets)
            assertEquals(Progression.ADD_WEIGHT, saved.progression)
            assertEquals(PushABench.createdAt, saved.createdAt)
        }

    @Test
    fun `the list shows sizes, the chosen order and when each was last done`() =
        runTest {
            db.logFirstSet()
            db.exercises().insert(curl)
            repository.save(pull)
            assertEquals(listOf("push-a", "pull"), repository.all.first().map { it.id })
            assertNull(
                "The workout is still open",
                repository.all
                    .first()
                    .first()
                    .lastDone,
            )

            RoomWorkoutRepository(db, clock).finish()
            repository.reorder(listOf("pull", "push-a"))
            val (first, second) = repository.all.first()
            assertEquals(listOf("Pull A", 2, 7, null), listOf(first.name, first.exercises, first.sets, first.lastDone))
            assertEquals("2026-12-26", second.lastDone?.date.toString())
        }

    @Test
    fun `a removed routine keeps its workouts`() =
        runTest {
            db.logFirstSet()
            repository.remove(PushA.id)
            assertEquals(emptyList<Any>(), repository.all.first())
            assertEquals(PushA.id, db.workouts().session(WorkoutBench.sessionId)?.routineId)
        }

    @Test
    fun `a routine that can not be written is reported and changes nothing`() =
        runTest {
            addExercises()
            repository.save(pull)
            db.useWriterConnection {
                it.executeSQL(
                    "CREATE TRIGGER full_disk BEFORE UPDATE ON routine_exercise BEGIN SELECT RAISE(ABORT, 'disk full'); END",
                )
            }
            assertFalse(repository.save(pull.copy(name = "New name")))
            assertEquals(pull, repository.byId(pull.id))
        }

    private suspend fun addExercises() {
        db.exercises().insert(BenchPress)
        db.exercises().insert(curl)
    }
}
