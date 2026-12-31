package io.github.sameer745288.zorlift.workout

import android.app.AlarmManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/**
 * Counts down on the lock screen. It runs only while the user rests, and it has to, because Android stops an app that
 * nobody looks at, and then the end of the rest would come late or never.
 */
@AndroidEntryPoint
class RestTimerService : Service() {
    @Inject
    lateinit var timer: RestTimer

    @Inject
    lateinit var notifications: RestNotifications

    @Inject
    lateinit var clock: Clock

    private val scope = MainScope()
    private val alarm by lazy { RestAlarm(this) }
    private var counting: Job? = null
    private var lastStart = 0

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        lastStart = startId
        when (intent?.action) {
            SKIP -> scope.launch { timer.skip() }
            ADD -> scope.launch { timer.add() }
        }
        if (counting == null) counting = scope.launch { timer.rest.collect { if (it == null) stop() else count(it) } }
        return START_NOT_STICKY
    }

    private fun count(rest: Rest) {
        val notification = notifications.countdown(rest)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    RestNotifications.COUNTDOWN,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(RestNotifications.COUNTDOWN, notification)
            }
        } catch (_: IllegalStateException) {
            // The user left the app in the same moment. The timer in the app still runs.
            return stop()
        }
        val end = rest.next.endsAt
        alarm.set(end, millisLeft = (end.toEpochMilli() - clock.millis()).coerceAtLeast(0)) { end(rest) }
    }

    /** Without a pause in between, because the phone may go back to sleep right after it. */
    private fun end(rest: Rest) {
        if (!timer.isOnScreen) notifications.showOver(rest)
        stop()
    }

    /** Goes on when the next rest has begun in the meantime. */
    private fun stop() {
        alarm.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(lastStart)
    }

    override fun onDestroy() {
        alarm.cancel()
        scope.cancel()
    }

    companion object {
        const val SKIP = "skip"
        const val ADD = "add"
    }
}

/**
 * Comes at the second, also while the phone is locked. Android delivers an exact alarm to an app that runs, but not in
 * the deep sleep that battery saver brings after a minute. So the phone stays awake during the rest and counts as well.
 */
private class RestAlarm(
    context: Context,
) {
    private val alarms = checkNotNull(context.getSystemService(AlarmManager::class.java))
    private val awake =
        checkNotNull(context.getSystemService(PowerManager::class.java))
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zorlift:rest")
            .apply { setReferenceCounted(false) }
    private val handler = Handler(Looper.getMainLooper())
    private var listener: AlarmManager.OnAlarmListener? = null

    fun set(
        time: Instant,
        millisLeft: Long,
        onTime: () -> Unit,
    ) {
        cancel()
        awake.acquire(millisLeft + SPARE_MS)
        handler.postDelayed(onTime, millisLeft)
        val new = AlarmManager.OnAlarmListener { onTime() }
        listener = new
        alarms.setExact(AlarmManager.RTC_WAKEUP, time.toEpochMilli(), "rest", new, null)
    }

    fun cancel() {
        listener?.let(alarms::cancel)
        listener = null
        handler.removeCallbacksAndMessages(null)
        if (awake.isHeld) awake.release()
    }

    private companion object {
        /** Enough to show the message. Android takes the phone back after that, whatever happens here. */
        const val SPARE_MS = 5_000L
    }
}
