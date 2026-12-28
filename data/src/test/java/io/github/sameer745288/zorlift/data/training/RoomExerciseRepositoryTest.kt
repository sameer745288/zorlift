package io.github.sameer745288.zorlift.data.training

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.NewExercise
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
