package io.github.sameer745288.zorlift.workout

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.StringRes
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.reminders.Arrival
import io.github.sameer745288.zorlift.reminders.openApp
import io.github.sameer745288.zorlift.short
import io.github.sameer745288.zorlift.symbolText
import io.github.sameer745288.zorlift.vibrateForAlarm
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/** The countdown on the lock screen, and the message when the rest is over. */
@Singleton
class RestNotifications
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private val manager = checkNotNull(context.getSystemService(NotificationManager::class.java))

        init {
            val name = context.getString(R.string.reminders_rest)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_HIGH).apply {
                    // The app vibrates by itself, because the user can turn that off in its settings.
                    setSound(null, null)
                    enableVibration(false)
                },
            )
        }

        /** The user can turn off everything in the phone's settings, or only this. */
        val isBlocked: Boolean
            get() =
                !manager.areNotificationsEnabled() ||
                    manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE

        /** Android counts the seconds, so nothing has to run for that. */
        fun countdown(rest: Rest): Notification {
            val builder =
                builder(context.getString(R.string.rest_lock_title), context.nextText(rest))
                    .setCategory(Notification.CATEGORY_PROGRESS)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    // Only the end of the rest may pop up. A group whose summary alerts keeps this one quiet.
                    .setGroup(COUNTDOWN_GROUP)
                    .setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
                    .setShowWhen(true)
                    .setWhen(rest.next.endsAt.toEpochMilli())
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .button(R.string.rest_skip, action(RestTimerService.SKIP))
                    .button(R.string.rest_lock_add, action(RestTimerService.ADD))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            }
            manager.cancel(OVER)
            return builder.build()
        }

        fun showOver(rest: Rest) {
            if (rest.vibrates) context.vibrateForAlarm(*RestOverPattern)
            val notification =
                builder(context.getString(R.string.rest_over_title, rest.next.nextSet), context.overText(rest))
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setAutoCancel(true)
                    // By then the user has gone home.
                    .setTimeoutAfter(Duration.ofHours(1).toMillis())
                    .button(R.string.rest_over_open, context.openApp(Arrival.OPEN_WORKOUT))
                    .build()
            manager.notify(OVER, notification)
        }

        fun removeOver() = manager.cancel(OVER)

        private fun builder(
            title: String,
            text: String,
        ) = Notification
            .Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.notification))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            // What the user wants to hide is not in the text.
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(context.openApp(Arrival.OPEN_WORKOUT))

        private fun Notification.Builder.button(
            @StringRes text: Int,
            intent: PendingIntent,
        ) = addAction(Notification.Action.Builder(null as Icon?, context.getString(text), intent).build())

        private fun action(name: String): PendingIntent =
            PendingIntent.getService(
                context,
                0,
                Intent(context, RestTimerService::class.java).setAction(name),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        companion object {
            const val COUNTDOWN = 2
            private const val OVER = 3
            private const val CHANNEL = "rest_timer"
            private const val COUNTDOWN_GROUP = "countdown"
        }
    }

/** For example "Bench press is next, set 4 of 4, at 72.5 kg." */
internal fun Context.nextText(rest: Rest): String {
    val next = rest.next
    val set =
        next.plannedSets?.let { getString(R.string.rest_lock_next_of, next.nextExercise, next.nextSet, it) }
            ?: getString(R.string.rest_lock_next, next.nextExercise, next.nextSet)
    val grams = next.nextWeightGrams?.takeIf { it > 0 && !rest.hidesNumbers } ?: return "$set."
    val number =
        rest.weights
            .numberOf(grams.toLong(), decimals = 2)
            .short()
    val weight = getString(R.string.number_and_unit, number, getString(rest.weights.symbolText))
    return getString(R.string.rest_lock_at, set, weight)
}

/** For example "Last time you got 6 reps here. Aim for 8." Only the exercise when there is nothing to compare with. */
internal fun Context.overText(rest: Rest): String {
    val next = rest.next
    if (rest.hidesNumbers) return next.nextExercise
    val last =
        next.last?.run {
            seconds?.let { getString(R.string.rest_last_time_timed, clock(it)) }
                ?: reps?.let { resources.getQuantityString(R.plurals.rest_over_last_time, it, it) }
        }
    val aim = if (next.isPastAim) null else next.aimSeconds?.let(::clock) ?: next.aimReps?.toString()
    return listOfNotNull(last, aim?.let { getString(R.string.rest_aim, it) })
        .joinToString(" ")
        .ifEmpty { next.nextExercise }
}
