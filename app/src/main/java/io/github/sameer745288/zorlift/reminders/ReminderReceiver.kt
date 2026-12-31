package io.github.sameer745288.zorlift.reminders

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Works without opening the app: for the alarm, the buttons of a reminder, and whatever makes Android forget alarms. */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject
    lateinit var reminders: Reminders

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val work: suspend () -> Unit =
            when (intent.action) {
                IN_AN_HOUR -> suspend { reminders.askAgain(ReminderKind.WORKOUT) }

                NOT_TODAY -> reminders::notToday

                SOAKED -> suspend { reminders.soaked() }

                SOAK_IN_AN_HOUR -> suspend { reminders.askAgain(ReminderKind.SOAK) }

                ADD_GLASS -> reminders::addGlass

                SHOW,
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                -> reminders::showDue

                else -> return
            }
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                work()
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        const val SHOW = "show"
        const val IN_AN_HOUR = "in_an_hour"
        const val NOT_TODAY = "not_today"
        const val SOAKED = "soaked"
        const val SOAK_IN_AN_HOUR = "soak_in_an_hour"
        const val ADD_GLASS = "add_glass"

        fun intent(
            context: Context,
            action: String,
            isOneShot: Boolean = false,
        ): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, ReminderReceiver::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE or
                    if (isOneShot) PendingIntent.FLAG_ONE_SHOT else 0,
            )
    }
}
