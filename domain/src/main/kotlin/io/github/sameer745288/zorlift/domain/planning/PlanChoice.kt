package io.github.sameer745288.zorlift.domain.planning

import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.Experience
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** What the user said about their training, as far as it decides which plan fits. */
data class Wishes(
    val aim: Aim = Aim(),
    val time: TrainingTime = TrainingTime(),
    /** Null when the user did not say. */
    val owned: Set<Equipment>? = null,
) {
    val isNew: Boolean get() = aim.experience == Experience.NEW
}

/** What the user has said so far. */
fun wishes(
    settings: SettingsRepository,
    equipment: EquipmentRepository,
): Flow<Wishes> = combine(settings.aim, settings.trainingTime, equipment.owned, ::Wishes)

/** What the user has the equipment for comes first, and then what suits them best. Nothing is left out. */
fun List<ReadyPlan>.inOrderFor(wishes: Wishes): List<ReadyPlan> =
    sortedWith(
        compareBy(
            { !it.isPossibleWith(wishes.owned) },
            { wishes.isNew && !it.isForBeginners },
            { wishes.aim.goal !in it.goals },
        ),
    )

/** The plan that fits days, time and equipment, and that uses most of the days. Null when none fits. */
fun List<ReadyPlan>.bestFor(wishes: Wishes): ReadyPlan? =
    inOrderFor(wishes)
        .filter { it.isPossibleWith(wishes.owned) }
        .map { it.within(wishes.time.minutes) }
        .filter { it.minutes <= (wishes.time.minutes ?: Int.MAX_VALUE) }
        .filter { it.days.size <= (wishes.time.daysAWeek ?: Int.MAX_VALUE) }
        // Someone new is better off with a plan for beginners than with more days.
        .maxWithOrNull(compareBy({ wishes.isNew && it.isForBeginners }, { it.days.size }))

/** What a ready plan takes at least, to say why none fits. */
fun List<ReadyPlan>.leastTime(): TrainingTime =
    TrainingTime(daysAWeek = minOf { it.days.size }, minutes = minOf { it.within(minutes = 0).minutes })

/** Why a plan suits the user. All of it is worked out from the plan, so it stays true when the plan changes. */
sealed interface PlanReason {
    /** Every group in [WeekCheck.Counted] is trained on this many days. */
    data class Often(
        val days: Int,
        /** Some of them more often. */
        val isAtLeast: Boolean,
        /** The user wants to build muscle, and every group also gets enough sets for it. */
        val suitsMuscle: Boolean,
    ) : PlanReason

    /** The user has more days than the plan takes. */
    data class FewerDays(
        val days: Int,
        val wished: Int,
        /** Because it is a plan for beginners. */
        val isForBeginner: Boolean,
    ) : PlanReason

    data class FewerSets(
        val minutes: Int,
    ) : PlanReason

    /** The plan leaves it to the user where to start. */
    data class FirstWeek(
        val hasWeights: Boolean,
    ) : PlanReason

    data object OwnEquipment : PlanReason

    data object OnlyFloor : PlanReason
}

fun ReadyPlan.reasonsFor(wishes: Wishes): List<PlanReason> =
    buildList {
        val times = WeekCheck.Counted.map { group -> days.values.count { it.sets(group) > 0 } }
        if (times.min() >= 2) {
            val suitsMuscle = wishes.aim.goal == Goal.BUILD_MUSCLE && days.check().low.isEmpty()
            add(PlanReason.Often(times.min(), isAtLeast = times.max() > times.min(), suitsMuscle))
        }
        val wished = wishes.time.daysAWeek
        if (wished != null && days.size < wished) {
            add(PlanReason.FewerDays(days.size, wished, isForBeginner = wishes.isNew && isForBeginners))
        }
        val minutes = wishes.time.minutes
        if (minutes != null && isShortened) add(PlanReason.FewerSets(minutes))
        val exercises = days.values.flatMap { it.exercises }
        if (exercises.all { it.targets.startWeightGrams == null }) {
            add(PlanReason.FirstWeek(hasWeights = exercises.any { it.needsWeight }))
        }
        when {
            requires.isEmpty() -> add(PlanReason.OnlyFloor)
            wishes.owned.orEmpty().containsAll(requires) -> add(PlanReason.OwnEquipment)
        }
    }
