package io.github.sameer745288.zorlift.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.icu.text.ListFormatter
import android.text.format.DateFormat
import androidx.annotation.StringRes
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.sameer745288.zorlift.MainActivity
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.food.Dish
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Soak
import io.github.sameer745288.zorlift.domain.food.SoakNight
import io.github.sameer745288.zorlift.domain.food.isOwn
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.soakOn
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.reminders.Reminder
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderFacts
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.NextStepRepository
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.estimatedMinutes
import io.github.sameer745288.zorlift.domain.training.weekStart
import io.github.sameer745288.zorlift.history.format
import io.github.sameer745288.zorlift.meals.names
import io.github.sameer745288.zorlift.nutrition.litreNumber
import io.github.sameer745288.zorlift.short
import io.github.sameer745288.zorlift.symbolText
import kotlinx.coroutines.flow.first
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderNotifications
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val routines: RoutineRepository,
        private val nextSteps: NextStepRepository,
        private val settings: SettingsRepository,
    ) {
        private val manager = checkNotNull(context.getSystemService(NotificationManager::class.java))

        init {
            // From the start, so that the phone's settings can list them.
            manager.createNotificationChannels(
                Channel.entries.map {
                    NotificationChannel(it.id, context.getString(it.title), NotificationManager.IMPORTANCE_DEFAULT)
                },
            )
        }

        /** The user can turn off everything in the phone's settings, or only one channel. */
        fun isBlocked(kind: ReminderKind): Boolean =
            !manager.areNotificationsEnabled() ||
                manager.getNotificationChannel(kind.channel.id)?.importance == NotificationManager.IMPORTANCE_NONE

        fun remove(kind: ReminderKind) = manager.cancel(kind.name, ID)

        suspend fun show(
            reminder: Reminder,
            now: LocalDateTime,
            facts: ReminderFacts,
            canAskAgain: Boolean,
        ) {
            val message =
                when (reminder.kind) {
                    ReminderKind.SOAK -> soak(facts.planned.soakOn(now.toLocalDate()) ?: return)
                    ReminderKind.WORKOUT -> workout(checkNotNull(reminder.routine), now, facts.choices) ?: return
                    ReminderKind.BACKUP -> backup(facts.lastBackup, now.toLocalDate())
                    ReminderKind.WEIGH_IN -> weighIn()
                    ReminderKind.LOOK_BACK -> lookBack(facts.workouts, now.toLocalDate())
                    ReminderKind.DINNER -> dinner(facts.dinnerOn(now.toLocalDate()))
                    ReminderKind.WATER -> water(facts, now.toLocalDate()) ?: return
                }
            val builder =
                builder(reminder.kind, message.title, message.text)
                    .setContentIntent(open(Arrival.LOOK_BACK.takeIf { reminder.kind == ReminderKind.LOOK_BACK }))
                    .setAutoCancel(true)
                    // It must not lie there until tomorrow, when it is no longer true.
                    .setTimeoutAfter(Duration.between(now, now.toLocalDate().atTime(LocalTime.MAX)).toMillis())
            if (facts.choices.hidesNumbers) {
                builder
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setPublicVersion(builder(reminder.kind, message.publicTitle, message.publicText).build())
            } else {
                builder.setVisibility(Notification.VISIBILITY_PUBLIC)
            }
            when (reminder.kind) {
                ReminderKind.SOAK -> {
                    builder.button(R.string.reminder_done, ReminderReceiver.intent(context, ReminderReceiver.SOAKED))
                    if (!reminder.isSecond && canAskAgain) {
                        val again = ReminderReceiver.intent(context, ReminderReceiver.SOAK_IN_AN_HOUR)
                        builder.button(R.string.reminder_in_an_hour, again)
                    }
                }

                ReminderKind.WORKOUT -> {
                    builder.button(R.string.reminder_start, open(Arrival.START_WORKOUT))
                    if (!reminder.isSecond && canAskAgain) {
                        val again = ReminderReceiver.intent(context, ReminderReceiver.IN_AN_HOUR)
                        builder.button(R.string.reminder_in_an_hour, again)
                    }
                    val notToday = ReminderReceiver.intent(context, ReminderReceiver.NOT_TODAY)
                    builder.button(R.string.reminder_not_today, notToday)
                }

                ReminderKind.BACKUP -> {
                    builder.button(R.string.reminder_back_up, open(Arrival.BACK_UP))
                }

                ReminderKind.WEIGH_IN -> {
                    builder.button(R.string.reminder_add_weight, open(Arrival.ADD_WEIGHT))
                }

                ReminderKind.LOOK_BACK -> {
                    builder.button(R.string.reminder_open_insights, open(Arrival.LOOK_BACK))
                }

                ReminderKind.DINNER -> {
                    if (facts.dinnerOn(now.toLocalDate()) == null) {
                        builder.button(R.string.reminder_add_dinner, open(Arrival.ADD_DINNER))
                    } else {
                        builder.button(R.string.planned_ate_all, open(Arrival.EAT_DINNER))
                        builder.button(R.string.reminder_something_else, open(Arrival.ADD_DINNER))
                    }
                }

                ReminderKind.WATER -> {
                    // Only once, so that a double tap is one glass.
                    val glass = ReminderReceiver.intent(context, ReminderReceiver.ADD_GLASS, isOneShot = true)
                    builder.button(R.string.reminder_add_glass, glass)
                }
            }
            manager.notify(reminder.kind.name, ID, builder.build())
        }

        private fun builder(
            kind: ReminderKind,
            title: String,
            text: String?,
        ) = Notification
            .Builder(context, kind.channel.id)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.notification))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))

        private fun Notification.Builder.button(
            @StringRes text: Int,
            intent: PendingIntent,
        ) = addAction(Notification.Action.Builder(null as Icon?, context.getString(text), intent).build())

        private fun soak(night: SoakNight): Message {
            val locale = context.resources.configuration.locales[0]
            val soaks = night.soaks
            val title = context.getString(R.string.reminder_soak, soaks.names(locale))
            val recipe = night.recipes.singleOrNull()
            val text =
                if (recipe != null && soaks.size == 1) {
                    context.getString(
                        R.string.reminder_soak_for,
                        grams(soaks.single()),
                        recipe.name.inText(recipe.isOwn),
                    )
                } else {
                    val amounts =
                        soaks.map {
                            context.getString(R.string.number_and_unit, grams(it), it.food.name.lowercase(locale))
                        }
                    context.getString(
                        R.string.reminder_soak_several,
                        ListFormatter.getInstance(locale).format(amounts),
                    )
                }
            return Message(title, text, publicTitle = title, publicText = null)
        }

        private fun grams(soak: Soak): String {
            val locale = context.resources.configuration.locales[0]
            return context.getString(R.string.grams, NumberFormat.getIntegerInstance(locale).format(soak.grams))
        }

        /** Null when the routine is gone. */
        private suspend fun workout(
            planned: PlannedRoutine,
            now: LocalDateTime,
            choices: ReminderChoices,
        ): Message? {
            val routine = routines.byId(planned.id) ?: return null
            val first = routine.exercises.firstOrNull() ?: return null
            val resources = context.resources
            val minutes = estimatedMinutes(routine.sets)
            val size =
                context.getString(
                    R.string.reminder_workout_size,
                    resources.getQuantityString(
                        R.plurals.library_count,
                        routine.exercises.size,
                        routine.exercises.size,
                    ),
                    resources.getQuantityString(R.plurals.minutes, minutes, minutes),
                )
            val firstText = context.getString(R.string.reminder_first, first.name)
            // Many phones show the whole text on the lock screen whatever an app asks for, so the weight is left out.
            val weight = if (choices.hidesNumbers) null else first.weight(routine.id)
            val firstWithWeight = weight?.let { context.getString(R.string.reminder_first_at, first.name, it) }
            val today = context.getString(R.string.reminder_workout_today, planned.name)
            return Message(
                title =
                    if (now.toLocalTime() < choices.workoutTime) {
                        context.getString(R.string.reminder_workout_at, planned.name, choices.workoutTime.text(context))
                    } else {
                        today
                    },
                text = "$size ${firstWithWeight ?: firstText}",
                publicTitle = today,
                publicText = firstText,
            )
        }

        private suspend fun RoutineExercise.weight(routineId: String): String? {
            if (!usesWeight) return null
            val grams = nextSteps.startWeight(routineId, exerciseId)?.takeIf { it > 0 } ?: return null
            val unit = settings.units.first().weights
            val number = unit.numberOf(grams.toLong(), decimals = 2).short()
            return context.getString(R.string.number_and_unit, number, context.getString(unit.symbolText))
        }

        private fun backup(
            last: LocalDate?,
            today: LocalDate,
        ): Message {
            val title = context.getString(R.string.reminder_backup)
            val date =
                last?.format(
                    if (last.year == today.year) "dMMMM" else "dMMMMyyyy",
                    context.resources.configuration.locales[0],
                )
            val text =
                if (date == null) {
                    context.getString(R.string.reminder_backup_never)
                } else {
                    context.getString(R.string.reminder_backup_last, date)
                }
            return Message(title, text, publicTitle = title, publicText = null)
        }

        private fun weighIn(): Message {
            val title = context.getString(R.string.reminder_weigh_in)
            val text = context.getString(R.string.reminder_weigh_in_text)
            return Message(title, text, publicTitle = title, publicText = text)
        }

        private fun lookBack(
            workouts: List<FinishedWorkout>,
            today: LocalDate,
        ): Message {
            val resources = context.resources
            val week = workouts.filter { it.date in today.weekStart()..today }
            val sets = week.sumOf { it.sets }
            val insights = context.getString(R.string.reminder_look_back_insights)
            val allSets = resources.getQuantityString(R.plurals.sets, sets, sets)
            return Message(
                title = resources.getQuantityString(R.plurals.reminder_look_back, week.size, week.size),
                text = context.getString(R.string.reminder_look_back_text, allSets, insights),
                publicTitle = context.getString(R.string.reminder_look_back_public),
                publicText = insights,
            )
        }

        private fun dinner(planned: Dish?): Message {
            val title = context.getString(R.string.reminder_dinner)
            val text = context.getString(R.string.reminder_dinner_text)
            val plan = planned?.let { context.getString(R.string.reminder_dinner_planned, it.name.inText(it.isOwn)) }
            return Message(title, plan ?: text, publicTitle = title, publicText = text)
        }

        private fun ReminderFacts.dinnerOn(day: LocalDate): Dish? =
            planned.find { it.date == day && it.meal == Meal.DINNER }?.dish

        /** The user wrote an own name the way it should be. */
        private fun String.inText(isOwn: Boolean): String =
            if (isOwn) this else replaceFirstChar { it.lowercase(context.resources.configuration.locales[0]) }

        private fun water(
            facts: ReminderFacts,
            today: LocalDate,
        ): Message? {
            val target = facts.targets.on(today)?.waterMillilitres ?: return null
            val title = context.getString(R.string.reminder_water)
            val text = context.getString(R.string.reminder_water_text)
            // As with the weight of a workout, many phones would show the numbers on the lock screen.
            val numbers =
                if (facts.choices.hidesNumbers) {
                    text
                } else {
                    context.getString(R.string.reminder_water_numbers, litres(facts.water[today] ?: 0), litres(target))
                }
            return Message(title, numbers, publicTitle = title, publicText = text)
        }

        private fun litres(millilitres: Int) = context.getString(R.string.litres, litreNumber(millilitres))

        /** Opens the app where the user left it, or where a button leads. */
        private fun open(arrival: Arrival?): PendingIntent {
            val intent =
                Intent(context, MainActivity::class.java)
                    .setAction(arrival?.name ?: Intent.ACTION_MAIN)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (arrival == null) intent.addCategory(Intent.CATEGORY_LAUNCHER)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(context, 0, intent, flags)
        }

        private companion object {
            /** The kind is the tag, so each kind has one notification. */
            const val ID = 1
        }
    }

private class Message(
    val title: String,
    val text: String,
    /** For a lock screen that hides what is private. */
    val publicTitle: String,
    val publicText: String?,
)

private enum class Channel(
    val id: String,
    @param:StringRes val title: Int,
) {
    TRAINING("training", R.string.reminders_training),
    FOOD("food", R.string.reminders_food),
    BODY_AND_BACKUP("body_and_backup", R.string.reminders_body),
}

private val ReminderKind.channel: Channel
    get() =
        when (this) {
            ReminderKind.WORKOUT, ReminderKind.LOOK_BACK -> Channel.TRAINING
            ReminderKind.BACKUP, ReminderKind.WEIGH_IN -> Channel.BODY_AND_BACKUP
            ReminderKind.SOAK, ReminderKind.DINNER, ReminderKind.WATER -> Channel.FOOD
        }

/** As the phone shows the time, for example "6:30 pm" or "18:30". */
internal fun LocalTime.text(context: Context): String {
    val parts = if (DateFormat.is24HourFormat(context)) "Hm" else "hma"
    val locale = context.resources.configuration.locales[0]
    return format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, parts), locale))
}
