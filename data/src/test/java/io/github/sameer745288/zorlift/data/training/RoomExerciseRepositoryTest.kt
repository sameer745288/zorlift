package io.github.sameer745288.zorlift.data.training

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.NewExercise
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.SetType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomExerciseRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ZorliftDatabase.inMemory(context)
    private val clock = Clock.fixed(Now, ZoneOffset.UTC)
    private val repository = RoomExerciseRepository(context, db, clock)

    @After
    fun close() = db.close()

    @Test
    fun `an exercise of the user comes after the built-in ones`() =
        runTest {
            val builtIn = repository.all.first()
            assertTrue(builtIn.none { it.isOwn })
            val new = NewExercise("Floor fly", MuscleGroup.CHEST, EquipmentGroup.DUMBBELLS, LogType.WEIGHT_REPS)
            assertTrue(repository.create(new))
            assertTrue("The same name twice is allowed", repository.create(new))

            val own = repository.all.first() - builtIn.toSet()
            assertEquals(repository.all.first().takeLast(2), own)
            assertEquals(2, own.map { it.id }.toSet().size)
            own.first().let {
                assertEquals(new, NewExercise(it.name, it.muscleGroup, it.equipment, it.logType))
                assertTrue(it.isOwn && it.perHand && it.steps.isEmpty())
                assertNull(it.demoId)
                assertEquals(it, repository.byId(it.id).first())
            }
        }

    @Test
    fun `only a built-in exercise has a demo in a routine and in a workout`() =
        runTest {
            repository.create(NewExercise("Wall sit", MuscleGroup.LEGS, EquipmentGroup.NO_EQUIPMENT, LogType.TIME))
            val all = repository.all.first()
            val chosen = listOf(all.first(), all.last())
            val routines = RoomRoutineRepository(db, clock)
            routines.save(
                Routine(
                    id = "legs",
                    name = "Legs",
                    exercises =
                        chosen.map {
                            RoutineExercise(it.id, it.id, it.name, it.logType, false, false, it.muscleGroup)
                        },
                ),
            )
            assertEquals(listOf(true, false), routines.byId("legs")?.exercises?.map { it.hasDemo })

            val workouts = RoomWorkoutRepository(db, clock)
            workouts.start("legs")
            assertEquals(
                listOf(true, false),
                workouts.live
                    .first()
                    ?.exercises
                    ?.map { it.hasDemo },
            )
        }

    @Test
    fun `a change shows in routines, and new targets fit what is logged`() =
        runTest {
            val id = createInRoutine(wallSit)
            assertTrue(repository.change(id, wallSit.copy(name = "Jump squat", logType = LogType.REPS)))

            val planned = checkNotNull(RoomRoutineRepository(db, clock).byId("legs")).exercises.single()
            assertEquals("Jump squat" to LogType.REPS, planned.name to planned.logType)
            db.routines().uses(id).single().run {
                assertEquals(listOf(8, 12, null), listOf(repsMin, repsMax, secondsTarget))
            }
        }

    @Test
    fun `with logged sets a change leaves what they count`() =
        runTest {
            val id = createInRoutine(wallSit.copy(logType = LogType.WEIGHT_REPS))
            val workouts = RoomWorkoutRepository(db, clock)
            workouts.start("legs")
            assertFalse(repository.hasSets(id))
            val exercise = checkNotNull(workouts.live.first()).exercises.single()
            workouts.log(
                exercise.id,
                0,
                LoggedSet(SetType.WORKING, weightGrams = 20_000, reps = 10),
                restSeconds = null,
            )
            assertTrue(repository.hasSets(id))

            repository.change(id, wallSit.copy(name = "Lunge", equipment = EquipmentGroup.DUMBBELLS))
            val changed = checkNotNull(repository.byId(id).first())
            assertEquals("Lunge" to EquipmentGroup.DUMBBELLS, changed.name to changed.equipment)
            assertEquals(LogType.WEIGHT_REPS to false, changed.logType to changed.perHand)
            assertEquals(
                "Lunge",
                checkNotNull(workouts.live.first()).exercises.single().name,
            )
        }

    @Test
    fun `a removed exercise leaves the library, not the routines`() =
        runTest {
            val id = createInRoutine(wallSit)
            assertTrue(repository.remove(id))
            assertTrue(repository.all.first().none { it.isOwn })
            assertEquals(wallSit.name, repository.byId(id).first()?.name)
            val routine = RoomRoutineRepository(db, clock).byId("legs")
            assertEquals(listOf(id), routine?.exercises?.map { it.exerciseId })
        }

    @Test
    fun `a built-in exercise can not be changed`() =
        runTest {
            val pushUp = repository.all.first().first()
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.remove(pushUp.id) } }
        }

    private val wallSit = NewExercise("Wall sit", MuscleGroup.LEGS, EquipmentGroup.NO_EQUIPMENT, LogType.TIME)

    /** Returns its id. */
    private suspend fun createInRoutine(exercise: NewExercise): String {
        repository.create(exercise)
        val own = repository.all.first().single { it.isOwn }
        val place = RoutineExercise("legs-1", own.id, own.name, own.logType, false, false, own.muscleGroup)
        RoomRoutineRepository(db, clock).save(Routine("legs", "Legs", listOf(place)))
        return own.id
    }
}
