package io.github.sameer745288.zorlift.reminders

import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.food.DatedTargets
import io.github.sameer745288.zorlift.domain.food.Drink
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.WaterRepository
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.reminders.Reminder
import io.github.sameer745288.zorlift.domain.reminders.ReminderFacts
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.reminders.ReminderMemory
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import io.github.sameer745288.zorlift.domain.reminders.againFrom
import io.github.sameer745288.zorlift.domain.reminders.next
import io.github.sameer745288.zorlift.domain.reminders.stillApplies
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.nutrition.GLASS
import io.github.sameer745288.zorlift.nutrition.drink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Sets one alarm for the next reminder. When it comes, everything is looked at again before anything is shown. */
@Singleton
class Reminders
    @Inject
    constructor(
        private val reminders: ReminderRepository,
        plans: PlanRepository,
        history: HistoryRepository,
        workouts: WorkoutRepository,
        body: BodyRepository,
        backups: BackupRepository,
        diary: FoodDiaryRepository,
        plannedMeals: MealPlanRepository,
        private val water: WaterRepository,
        targets: TargetRepository,
        private val clock: Clock,
        private val alarm: ReminderAlarm,
        private val notifications: ReminderNotifications,
    ) {
        /** An alarm can come while the user changes the plan. */
        private val oneAtATime = Mutex()

        private val eating: Flow<Eating> =
            flow {
                // Also later days, for an app that stays open over midnight.
                val today = now().toLocalDate()
                emitAll(
                    combine(diary.since(today), water.since(today), targets.all, plannedMeals.since(today), ::Eating),
                )
            }

        private val facts: Flow<ReminderFacts> =
            combine(
                combine(reminders.choices, reminders.memory, ::Pair),
                plans.schedule,
                history.workouts,
                workouts.live.map { it != null }.distinctUntilChanged(),
                combine(body.entries, backups.lastBackup, eating, ::Triple),
            ) { (choices, memory), schedule, finished, isTraining, (entries, lastBackup, eating) ->
                ReminderFacts(
                    choices = choices,
                    memory = memory,
                    schedule = schedule,
                    workouts = finished,
                    isTraining = isTraining,
                    lastWeighIn = entries.filter { it.kind == MeasurementKind.WEIGHT }.maxOfOrNull { it.date },
                    lastBackup = lastBackup?.atZone(ZoneId.systemDefault())?.toLocalDate(),
                    dinners =
                        eating.entries
                            .filter { it.meal == Meal.DINNER }
                            .map { it.date }
                            .toSet(),
                    water =
                        eating.drinks.groupBy { it.date }.mapValues { (_, drinks) ->
                            drinks.sumOf { it.millilitres }
                        },
                    targets = eating.targets,
                    planned = eating.planned,
                )
            }.distinctUntilChanged()

        /** Runs for as long as the app is open, because only then can the plan or the choices change. */
        suspend fun keepUpToDate() =
            facts.collectLatest { facts ->
                oneAtATime.withLock {
                    removeOld(facts)
                    val now = now()
                    // Whoever is in the app needs no reminder at this moment.
                    alarm.set(facts.next(now)?.let { if (it.from > now) it.from else now.plusMinutes(MINUTES_LATER) })
                }
            }

        /** Shows what is due, and sets the alarm for what comes after it. */
        suspend fun showDue() =
            oneAtATime.withLock {
                var next = facts.first().next(now())
                while (next != null && next.from <= now()) {
                    // First written down, so that a full phone never shows the same one again and again.
                    next = if (writeDown(next)) next.also { show(it) }.let { facts.first().next(now()) } else null
                }
                removeOld(facts.first())
                alarm.set(next?.from)
            }

        /** The reminder comes once more, unless that would be in the quiet hours. */
        suspend fun askAgain(kind: ReminderKind) {
            val at = againFrom(now())
            answer(kind) { it.copy(againAt = if (at == null) it.againAt - kind else it.againAt + (kind to at)) }
        }

        /** The workout stays in the plan. Only the reminders of today stop. */
        suspend fun notToday() =
            answer(ReminderKind.WORKOUT) {
                it.copy(notToday = now().toLocalDate(), againAt = it.againAt - ReminderKind.WORKOUT)
            }

        /** The beans are in the water. */
        fun soaked() = notifications.remove(ReminderKind.SOAK)

        /** Without opening the app. The reminder stays when the glass was not saved. */
        suspend fun addGlass() {
            if (water.drink(GLASS, clock) != null) notifications.remove(ReminderKind.WATER)
        }

        private suspend fun answer(
            kind: ReminderKind,
            change: (ReminderMemory) -> ReminderMemory,
        ) {
            if (reminders.remember(change)) notifications.remove(kind)
            showDue()
        }

        private suspend fun writeDown(reminder: Reminder): Boolean =
            reminders.remember { memory ->
                if (reminder.isSecond) {
                    memory.copy(againAt = memory.againAt - reminder.kind)
                } else {
                    memory.copy(lastShown = memory.lastShown + (reminder.kind to reminder.from.toLocalDate()))
                }
            }

        private suspend fun show(reminder: Reminder) =
            notifications.show(reminder, now(), facts.first(), canAskAgain = againFrom(now()) != null)

        private fun removeOld(facts: ReminderFacts) {
            val today = now().toLocalDate()
            ReminderKind.entries.filterNot { facts.stillApplies(it, today) }.forEach(notifications::remove)
        }

        private fun now(): LocalDateTime = LocalDateTime.ofInstant(clock.instant(), ZoneId.systemDefault())

        private companion object {
            const val MINUTES_LATER = 30L
        }
    }

private class Eating(
    val entries: List<FoodEntry>,
    val drinks: List<Drink>,
    val targets: List<DatedTargets>,
    val planned: List<PlannedMeal>,
)
