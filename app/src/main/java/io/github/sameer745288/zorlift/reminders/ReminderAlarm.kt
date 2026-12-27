package io.github.sameer745288.zorlift.reminders

import android.app.AlarmManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/** There is only ever one. Android can hold it back for up to an hour, so it needs no permission. */
class ReminderAlarm
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private val alarms = checkNotNull(context.getSystemService(AlarmManager::class.java))

        /** Null when there is nothing to remind of. */
        fun set(time: LocalDateTime?) {
            val alarm = ReminderReceiver.intent(context, ReminderReceiver.SHOW)
            if (time == null) {
                alarms.cancel(alarm)
            } else {
                val at = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
            }
        }
    }
