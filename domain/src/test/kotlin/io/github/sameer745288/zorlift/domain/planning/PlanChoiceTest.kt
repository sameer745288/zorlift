package io.github.sameer745288.zorlift.domain.planning

import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.Experience
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.FullGym
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.Targets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek

class PlanChoiceTest {
    /** 17 sets. */
    private val exercises =
        listOf(4, 4, 3, 3, 3).zip(WeekCheck.Counted) { sets, group ->
            RoutineExercise(
                id = "$group",
                exerciseId = "$group",
                name = "$group",
                logType = LogType.WEIGHT_REPS,
                usesBarbell = false,
                usesWeight = true,
                muscleGroup = group,
                targets = Targets(sets = sets),
            )
        }

    private val machines =
        plan("machines", days = 3, Equipment.MACHINES)
            .copy(isForBeginners = true, goals = setOf(Goal.STAY_ACTIVE))
    private val barbell = plan("barbell", days = 4, Equipment.BARBELL).copy(goals = setOf(Goal.BUILD_MUSCLE))
    private val floor = plan("floor", days = 3)
    private val all = listOf(machines, barbell, floor)

    @Test
    fun `the user's equipment decides the order first, then being new, then the goal`() {
        assertEquals("machines barbell floor", order(Wishes()))
        assertEquals("barbell machines floor", order(Wishes(Aim(Goal.BUILD_MUSCLE))))
        assertEquals("machines barbell floor", order(Wishes(Aim(Goal.BUILD_MUSCLE, Experience.NEW))))
        assertEquals("floor machines barbell", order(Wishes(owned = emptySet())))
        assertEquals(
            "barbell floor machines",
            order(Wishes(Aim(Goal.STAY_ACTIVE, Experience.NEW), owned = setOf(Equipment.BARBELL))),
        )
    }

    @Test
    fun `the best plan uses most of the days that there are`() {
        assertEquals("barbell", best(days = 4))
        assertEquals("One day stays free", "barbell", best(days = 5))
        assertEquals("machines", best(days = 3))
        assertNull(best(days = 2))
        assertEquals("floor", best(days = 6, owned = setOf(Equipment.DUMBBELLS)))
        assertEquals("Someone new starts with fewer days", "machines", best(days = 6, aim = Aim(null, Experience.NEW)))
        assertEquals("But not without the machines", "floor", best(6, 60, emptySet(), Aim(null, Experience.NEW)))
        assertEquals("Nobody said how many days", "barbell", all.bestFor(Wishes())?.id)
    }

    @Test
    fun `a plan with fewer sets is better than none`() {
        assertEquals("machines", best(days = 3, minutes = 45))
        assertEquals(true, all.bestFor(wishes(3, 45))?.isShortened)
        assertEquals(false, all.bestFor(wishes(3, 60))?.isShortened)
        assertNull(best(days = 3, minutes = 30))
        assertEquals("12 sets", TrainingTime(daysAWeek = 3, minutes = 40), all.leastTime())
    }

    @Test
    fun `every reason is about this plan and this user`() {
        assertEquals(
            listOf(
                PlanReason.Often(days = 3, isAtLeast = false, suitsMuscle = false),
                PlanReason.FirstWeek(hasWeights = true),
                PlanReason.OwnEquipment,
            ),
            machines.reasonsFor(wishes(3, 60)),
        )
        assertEquals(
            listOf(
                PlanReason.Often(days = 3, isAtLeast = false, suitsMuscle = false),
                PlanReason.FewerDays(days = 3, wished = 5, isForBeginner = true),
                PlanReason.FewerSets(minutes = 45),
                PlanReason.FirstWeek(hasWeights = true),
                PlanReason.OwnEquipment,
            ),
            machines.within(45).reasonsFor(wishes(5, 45, aim = Aim(Goal.BUILD_MUSCLE, Experience.NEW))),
        )
        val bodyweight = floor.withExercises { it.copy(needsWeight = false) }
        assertEquals(
            listOf(PlanReason.FirstWeek(hasWeights = false), PlanReason.OnlyFloor),
            bodyweight.reasonsFor(wishes(3, 60)).drop(1),
        )
    }

    @Test
    fun `a reason that is not true is left out`() {
        val once = machines.withoutArmsOn(DayOfWeek.MONDAY).withoutArmsOn(DayOfWeek.TUESDAY)
        assertEquals("Arms once a week is not often", PlanReason.FirstWeek(true), once.reasonsFor(Wishes()).first())
        val often = barbell.withoutArmsOn(DayOfWeek.MONDAY)
        assertEquals(PlanReason.Often(3, isAtLeast = true, suitsMuscle = false), often.reasonsFor(Wishes()).first())

        val heavy = machines.withExercises { it.copy(targets = it.targets.withStartWeight(60_000)) }
        assertEquals(1, heavy.reasonsFor(Wishes()).size)
    }

    @Test
    fun `a week suits building muscle when every group gets enough sets`() {
        val wishes = wishes(4, 60, aim = Aim(Goal.BUILD_MUSCLE))
        assertEquals(PlanReason.Often(4, isAtLeast = false, suitsMuscle = true), barbell.reasonsFor(wishes).first())
        assertEquals(
            "Nine sets for some",
            PlanReason.Often(3, isAtLeast = false, suitsMuscle = false),
            machines.reasonsFor(wishes).first(),
        )
    }

    private fun order(wishes: Wishes) = all.inOrderFor(wishes).joinToString(" ") { it.id }

    private fun best(
        days: Int,
        minutes: Int = 60,
        owned: Set<Equipment> = FullGym,
        aim: Aim = Aim(),
    ) = all.bestFor(wishes(days, minutes, owned, aim))?.id

    private fun wishes(
        days: Int,
        minutes: Int,
        owned: Set<Equipment> = FullGym,
        aim: Aim = Aim(),
    ) = Wishes(aim, TrainingTime(days, minutes), owned)

    private fun ReadyPlan.withExercises(change: (RoutineExercise) -> RoutineExercise) =
        copy(days = days.mapValues { (_, routine) -> routine.copy(exercises = routine.exercises.map(change)) })

    private fun ReadyPlan.withoutArmsOn(day: DayOfWeek): ReadyPlan {
        val routine = days.getValue(day)
        val left = routine.exercises.filter { it.muscleGroup != MuscleGroup.ARMS }
        return copy(days = days + (day to routine.copy(exercises = left)))
    }

    /** Every workout trains every group that counts. */
    private fun plan(
        id: String,
        days: Int,
        vararg requires: Equipment,
    ) = ReadyPlan(
        id = id,
        name = id,
        remark = null,
        days = DayOfWeek.entries.take(days).associateWith { Routine("$id-$it", id, exercises) },
        requires = requires.toSet(),
    )
}
