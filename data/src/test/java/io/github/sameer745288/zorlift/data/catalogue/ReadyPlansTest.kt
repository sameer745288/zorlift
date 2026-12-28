package io.github.sameer745288.zorlift.data.catalogue

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.training.RoomExerciseRepository
import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.planning.WeekCheck
import io.github.sameer745288.zorlift.domain.planning.Wishes
import io.github.sameer745288.zorlift.domain.planning.bestFor
import io.github.sameer745288.zorlift.domain.planning.check
import io.github.sameer745288.zorlift.domain.planning.leastTime
import io.github.sameer745288.zorlift.domain.planning.sets
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.DayOfWeek

/** A ready plan can be wrong in ways that nobody sees on the screen, so its rules are checked here. */
@RunWith(AndroidJUnit4::class)
class ReadyPlansTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ZorliftDatabase.inMemory(context)
    private val library = RoomExerciseRepository(context, db, Clock.systemUTC())
    private val plans = runBlocking { CataloguePlanRepository(context, library).all() }
    private val file = context.assets.open("plans.json").use { it.readBytes().decodeToString() }
    private val catalogue = Json.decodeFromString<PlanCatalogue>(file)

    @After
    fun close() = db.close()

    @Test
    fun `the plans arrive as they are written`() {
        assertEquals(
            listOf("Full body", "Upper and lower", "Dumbbells at home", "No equipment"),
            plans.map { it.name },
        )
        val squats =
            plans[1]
                .days
                .getValue(DayOfWeek.TUESDAY)
                .exercises
                .first()
        assertEquals("Back squat" to MuscleGroup.LEGS, squats.name to squats.muscleGroup)
        assertEquals(
            listOf(4, 5, 8, 180),
            squats.targets.let { listOf(it.sets, it.repsMin, it.repsMax, it.restSeconds) },
        )
        val plank =
            plans[1]
                .days
                .getValue(DayOfWeek.TUESDAY)
                .exercises
                .last()
        assertEquals(LogType.TIME to 30, plank.logType to plank.targets.seconds)
        assertEquals(
            "One routine on two days",
            1,
            plans[0]
                .let {
                    setOf(it.on(DayOfWeek.MONDAY), it.on(DayOfWeek.FRIDAY))
                }.size,
        )
    }

    @Test
    fun `every plan is complete`() {
        assertEquals(
            "IDs are used once",
            catalogue.plans.size,
            catalogue.plans
                .map { it.id }
                .toSet()
                .size,
        )
        catalogue.plans.zip(plans).forEach { (item, plan) ->
            assertTrue(item.id, listOf(item.name, item.source, item.licence).none(String::isBlank))
            assertTrue(item.id, item.reviewStatus in setOf("draft", "checked"))
            val days = item.workouts.flatMap { it.days }
            assertEquals("${item.id}, one workout for each day", days.size, days.toSet().size)
            assertEquals(
                item.id,
                item.workouts.size,
                item.workouts
                    .map { it.name }
                    .toSet()
                    .size,
            )
            item.workouts.forEach { workout ->
                val exercises = plan.on(workout.days.first()).exercises
                assertEquals(
                    "${workout.name}, all known",
                    workout.exercises.map { it.id },
                    exercises.map { it.exerciseId },
                )
                assertEquals(
                    "${workout.name}, none twice",
                    exercises.size,
                    exercises.map { it.exerciseId }.toSet().size,
                )
                workout.exercises.zip(exercises).forEach { (written, exercise) ->
                    val name = "${workout.name}, ${written.id}"
                    assertEquals(name, exercise.logType == LogType.TIME, written.seconds != null)
                    assertEquals(name, exercise.logType == LogType.TIME, written.reps == null)
                    written.reps?.let { assertTrue(name, it.size == 2 && it.first() < it.last()) }
                    // The steps of the editor, so that the user can get back to every number.
                    assertTrue(name, written.rest % 15 == 0 && (written.seconds ?: 0) % 5 == 0)
                }
            }
        }
    }

    @Test
    fun `a plan needs nothing that it does not mention`() {
        val (_, barbell, dumbbells, nothing) = plans
        assertEquals("no bench needed" to setOf(Equipment.DUMBBELLS), dumbbells.remark to dumbbells.requires)
        assertEquals("only floor space" to emptySet<Equipment>(), nothing.remark to nothing.requires)
        assertEquals(setOf(Equipment.BARBELL, Equipment.BENCH, Equipment.DUMBBELLS), barbell.requires)
    }

    @Test
    fun `every workout fits in an hour, or in 45 minutes with fewer sets`() {
        plans.forEach { plan ->
            assertTrue(plan.name, plan.minutes <= 60)
            assertTrue(plan.name, plan.within(45).minutes <= 45)
        }
        assertEquals(TrainingTime(daysAWeek = 3, minutes = 45), plans.leastTime())
        // So this is all that anyone needs to get one of them.
        assertNotNull(plans.bestFor(Wishes(time = plans.leastTime(), owned = emptySet())))
    }

    @Test
    fun `the week is balanced and leaves time to recover`() {
        plans.forEach { plan ->
            val check = plan.days.check()
            assertEquals(plan.name, emptyMap<MuscleGroup, Set<DayOfWeek>>(), check.repeatedFocus)
            // More sets for these without equipment would mean three times as many push-ups.
            val low = if (plan.requires.isEmpty()) listOf(MuscleGroup.SHOULDERS, MuscleGroup.ARMS) else emptyList()
            assertEquals(plan.name, low, check.low)
            WeekCheck.Counted.forEach { group ->
                assertTrue("${plan.name}, $group", plan.days.values.count { it.sets(group) > 0 } >= 2)
            }
        }
    }

    @Test
    fun `the weights are left to the user`() =
        plans.forEach { plan ->
            assertTrue(
                plan.name,
                plan.days.values.all { day ->
                    day.exercises.all { it.targets.startWeightGrams == null }
                },
            )
        }

    private fun ReadyPlan.on(day: DayOfWeek) = days.getValue(day)
}
