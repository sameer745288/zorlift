package io.github.sameer745288.zorlift.domain.reminders

import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Stored by name. The most important one comes first, for a day with too many. */
enum class ReminderKind(
    /** Whether a yes to reminders turns it on. The others wait for their own switch. */
    val comesWithYes: Boolean = true,
) {
    SOAK,
    WORKOUT,
    BACKUP,
    WEIGH_IN,
    LOOK_BACK,
    DINNER(comesWithYes = false),
    WATER(comesWithYes = false),
}

/** What the user decided. Nothing comes before they said yes. */
data class ReminderChoices(
    val on: Set<ReminderKind> = emptySet(),
    val workoutTime: LocalTime = LocalTime.of(18, 30),
    /** Weights do not belong on a lock screen that others can see. */
    val hidesNumbers: Boolean = true,
    /** The rest on the lock screen. Null until the user has decided, and then it shows as soon as the phone lets it. */
    val restTimer: Boolean? = null,
)

/** What came before, so that nothing comes twice. */
data class ReminderMemory(
    val lastShown: Map<ReminderKind, LocalDate> = emptyMap(),
    /** What the user wants to hear about once more. */
    val againAt: Map<ReminderKind, LocalDateTime> = emptyMap(),
    /** The day on which the user does not want to hear about the workout again. */
    val notToday: LocalDate? = null,
)

data class Reminder(
    val kind: ReminderKind,
    /** Android can bring it up to an hour later. */
    val from: LocalDateTime,
    /** Later than this it is of no use. */
    val until: LocalDateTime,
    /** Only for a workout. */
    val routine: PlannedRoutine? = null,
    /** The user asked for it once more. */
    val isSecond: Boolean = false,
)
