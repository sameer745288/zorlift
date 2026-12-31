package io.github.sameer745288.zorlift.workout

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** What the lock screen says about the rest that runs now. */
data class Rest(
    val next: LiveWorkoutState.Resting,
    val weights: WeightUnit,
    val hidesNumbers: Boolean,
    val vibrates: Boolean,
)

/** The rest outside the workout screen. Both read its end from the database, so they can never disagree. */
@Singleton
class RestTimer
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val workouts: WorkoutRepository,
        reminders: ReminderRepository,
        settings: SettingsRepository,
        private val notifications: RestNotifications,
        private val clock: Clock,
    ) {
        /** Whether the user is looking at the workout. That screen says by itself when the rest is over. */
        var isOnScreen = false
            set(value) {
                field = value
                if (value) notifications.removeOver()
            }

        /** Null when nobody rests, or when the user does not want to see it here. */
        val rest: Flow<Rest?> =
            combine(
                workouts.live,
                reminders.choices,
                settings.units,
                settings.lookAndFeel,
            ) { workout, choices, units, look ->
                val end = workout?.restEndsAt ?: return@combine null
                val exercise = workout.current ?: return@combine null
                val left = end.toEpochMilli() - clock.millis()
                if (left <= 0 || choices.restTimer == false) return@combine null
                val total = workout.plannedRest ?: exercise.restSeconds
                Rest(
                    next = exercise.resting(end, secondsLeft(left), total, units.plates.barGrams),
                    weights = units.weights,
                    hidesNumbers = choices.hidesNumbers,
                    vibrates = look.vibratesAfterRest,
                )
            }

        /** Runs for as long as the app is open, because a rest only starts there. */
        suspend fun keepUpToDate() = rest.collect { if (it != null && !notifications.isBlocked) start() }

        suspend fun skip() = workouts.changeRestEnd(null)

        suspend fun add() {
            val end =
                workouts.live
                    .first()
                    ?.restEndsAt
                    ?.takeIf { it > clock.instant() } ?: return
            workouts.changeRestEnd(end.plusSeconds(REST_STEP_SECONDS))
        }

        private fun start() {
            try {
                context.startService(Intent(context, RestTimerService::class.java))
            } catch (_: IllegalStateException) {
                // Android allows it only while the app is on the screen. The user has just left it.
            }
        }
    }
