package io.github.sameer745288.zorlift.domain.reminders

import io.github.sameer745288.zorlift.domain.food.DatedTargets
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.soakOn
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.planning.PlannedStatus
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.planning.week
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.weekStart
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Everything that decides which reminder comes next. */
data class ReminderFacts(
    val choices: ReminderChoices,
    val memory: ReminderMemory,
    val schedule: Schedule,
    val workouts: List<FinishedWorkout>,
    /** A workout is open. */
    val isTraining: Boolean,
    val lastWeighIn: LocalDate?,
    /** Null when there has never been one. */
    val lastBackup: LocalDate?,
    /** The days with something logged as dinner. */
    val dinners: Set<LocalDate>,
    /** In millilitres. Days without a drink are not in it. */
    val water: Map<LocalDate, Int>,
    val targets: List<DatedTargets>,
    /** From today on. */
    val planned: List<PlannedMeal>,
)

/**
 * The next reminder, or the one that should be there at this moment. Null when there is nothing to remind of.
 * Ask again when it is due, because its reason can be gone by then.
 */
fun ReminderFacts.next(now: LocalDateTime): Reminder? {
    val today = now.toLocalDate()
    val usual =
        generateSequence(today) { it.plusDays(1) }
            .take(DAYS_AHEAD)
            .firstNotNullOfOrNull { day -> on(day, now).minByOrNull { it.from } }
    return (again(now) + listOfNotNull(usual)).minByOrNull { it.from }
}

/** Whether a reminder that is on the phone still says something true. */
fun ReminderFacts.stillApplies(
    kind: ReminderKind,
    today: LocalDate,
): Boolean =
    kind in choices.on &&
        when (kind) {
            ReminderKind.SOAK -> planned.soakOn(today) != null
            ReminderKind.WORKOUT -> workoutOn(today, today) != null
            ReminderKind.BACKUP -> needsBackup(today)
            ReminderKind.WEIGH_IN -> lastWeighIn != today
            ReminderKind.LOOK_BACK -> hasWeekToLookBackOn(today)
            ReminderKind.DINNER -> today !in dinners
            ReminderKind.WATER -> isBehindOnWater(today)
        }

/** Whether a reminder still comes on the evening of [night] if something has to soak then. */
fun willRemindToSoak(
    night: LocalDate,
    now: LocalDateTime,
    choices: ReminderChoices,
    memory: ReminderMemory,
): Boolean {
    if (ReminderKind.SOAK !in choices.on || now >= night.atTime(Awake.endExclusive)) return false
    val comesAgain = memory.againAt[ReminderKind.SOAK]?.toLocalDate() == night
    return comesAgain || (memory.lastShown[ReminderKind.SOAK] != night && memory.placesOn(night) > 0)
}

/** Null when that is in the quiet hours. There is no reminder then. */
fun workoutReminderTime(workoutTime: LocalTime): LocalTime? =
    workoutTime.minusMinutes(MINUTES_BEFORE).takeIf { it < workoutTime && it in Awake }

/** One hour from [now], or null when that is in the quiet hours. */
fun againFrom(now: LocalDateTime): LocalDateTime? = now.plusHours(1).takeIf { it.toLocalTime() in Awake }

const val MINUTES_BEFORE = 45L
val DinnerTime: LocalTime = LocalTime.of(21, 30)
val WaterTime: LocalTime = LocalTime.of(16, 0)
private const val A_DAY_AT_MOST = 2
private const val DAYS_AHEAD = 366
private val Awake = LocalTime.of(7, 0)..<LocalTime.of(22, 0)
private val SoakTime = LocalTime.of(20, 0)
private val WeighInTime = LocalTime.of(8, 0)
private val BackupTime = LocalTime.NOON
private val LookBackTime = LocalTime.of(19, 0)
private val WaterEnd = LocalTime.of(18, 0)

private fun ReminderFacts.on(
    day: LocalDate,
    now: LocalDateTime,
): List<Reminder> =
    ReminderKind.entries
        .filter { it in choices.on && memory.lastShown[it] != day }
        .mapNotNull { reminder(it, day, now.toLocalDate()) }
        .filter { it.until >= now }
        .take(memory.placesOn(day))

/** How many reminders can still come on that day. */
private fun ReminderMemory.placesOn(day: LocalDate): Int =
    (A_DAY_AT_MOST - lastShown.values.count { it == day }).coerceAtLeast(0)

private fun ReminderFacts.reminder(
    kind: ReminderKind,
    day: LocalDate,
    today: LocalDate,
): Reminder? =
    when (kind) {
        ReminderKind.SOAK -> {
            soakReminder(day.atTime(SoakTime)).takeIf { planned.soakOn(day) != null }
        }

        ReminderKind.WORKOUT -> {
            workoutReminderTime(choices.workoutTime)?.let { time ->
                workoutOn(day, today)?.let { workoutReminder(day.atTime(time), it) }
            }
        }

        ReminderKind.BACKUP -> {
            val lastShown = memory.lastShown[kind]
            if (needsBackup(day) && (lastShown == null || day >= lastShown.plusMonths(1))) {
                Reminder(kind, day.atTime(BackupTime), day.atTime(Awake.endExclusive))
            } else {
                null
            }
        }

        ReminderKind.WEIGH_IN -> {
            if (day.dayOfWeek == DayOfWeek.SUNDAY && lastWeighIn != day) {
                Reminder(kind, day.atTime(WeighInTime), day.atTime(LocalTime.NOON))
            } else {
                null
            }
        }

        ReminderKind.LOOK_BACK -> {
            val isTrainingThen = day == today && isTraining
            if (hasWeekToLookBackOn(day) && !isTrainingThen) {
                Reminder(kind, day.atTime(LookBackTime), day.atTime(Awake.endExclusive))
            } else {
                null
            }
        }

        ReminderKind.DINNER -> {
            Reminder(kind, day.atTime(DinnerTime), day.atTime(Awake.endExclusive)).takeIf { day !in dinners }
        }

        ReminderKind.WATER -> {
            Reminder(kind, day.atTime(WaterTime), day.atTime(WaterEnd)).takeIf { isBehindOnWater(day) }
        }
    }

/** The user asked for these, so they do not count as other reminders of the day. */
private fun ReminderFacts.again(now: LocalDateTime): List<Reminder> {
    val today = now.toLocalDate()
    return memory.againAt
        .filter { (kind, at) -> kind in choices.on && at.toLocalDate() == today }
        .mapNotNull { (kind, at) ->
            when (kind) {
                ReminderKind.SOAK -> soakReminder(at).takeIf { planned.soakOn(today) != null }
                ReminderKind.WORKOUT -> workoutOn(today, today)?.let { workoutReminder(at, it) }
                else -> null
            }
        }.filter { it.until >= now }
        .map { it.copy(isSecond = true) }
}

private fun soakReminder(from: LocalDateTime) =
    Reminder(ReminderKind.SOAK, from, until = from.toLocalDate().atTime(Awake.endExclusive))

private fun workoutReminder(
    from: LocalDateTime,
    routine: PlannedRoutine,
) = Reminder(
    kind = ReminderKind.WORKOUT,
    from = from,
    until = minOf(from.plusHours(1), from.toLocalDate().atTime(Awake.endExclusive)),
    routine = routine,
)

/** Null when it is done, let go or not wanted, and after any other workout on that day. */
private fun ReminderFacts.workoutOn(
    day: LocalDate,
    today: LocalDate,
): PlannedRoutine? {
    if (day == memory.notToday || (day == today && isTraining) || workouts.any { it.date == day }) return null
    return schedule
        .week(day.weekStart(), workouts, today)
        .firstOrNull { it.date == day && (it.status == PlannedStatus.TODAY || it.status == PlannedStatus.COMING) }
        ?.routine
}

/** A week without a workout is not mentioned. */
private fun ReminderFacts.hasWeekToLookBackOn(day: LocalDate): Boolean =
    day.dayOfWeek == DayOfWeek.SUNDAY && workouts.any { it.date in day.weekStart()..day }

/** Less than half of the target. Without one there is nothing to be behind on. */
private fun ReminderFacts.isBehindOnWater(day: LocalDate): Boolean {
    val target = targets.on(day)?.waterMillilitres ?: return false
    return 2 * (water[day] ?: 0) < target
}

/** A month after the last backup. Without one it is a month after the first workout, when there is something to lose. */
private fun ReminderFacts.needsBackup(day: LocalDate): Boolean {
    val since = lastBackup ?: workouts.minOfOrNull { it.date } ?: return false
    return day >= since.plusMonths(1)
}
