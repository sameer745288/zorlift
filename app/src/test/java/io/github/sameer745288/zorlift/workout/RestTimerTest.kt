package io.github.sameer745288.zorlift.workout

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.os.Vibrator
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import io.github.sameer745288.zorlift.domain.training.LiveExercise
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import io.github.sameer745288.zorlift.reminders.FakeReminderRepository
import io.github.sameer745288.zorlift.reminders.FakeWorkoutRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowPowerManager
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RestTimerTest {
    private val dispatcher = StandardTestDispatcher()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val phone = shadowOf(context.getSystemService(NotificationManager::class.java))
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val vibrator = shadowOf(context.getSystemService(Vibrator::class.java))
    private val start = Instant.parse("2026-12-31T12:00:00Z")
    private var now = start
    private val clock =
        object : Clock() {
            override fun instant(): Instant = now

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId) = this
        }

    private val workouts = FakeWorkoutRepository()
    private val reminders = FakeReminderRepository()
    private val settings = FakeSettingsRepository()
    private val notifications = RestNotifications(context)
    private val timer = RestTimer(context, workouts, reminders, settings, notifications, clock)
    private val bench =
        LiveExercise(
            id = "bench",
            exerciseId = "bench-press",
            name = "Bench press",
            logType = LogType.WEIGHT_REPS,
            usesBarbell = true,
            usesWeight = true,
            perHand = false,
            needsWeight = true,
            plannedSets = 4,
            repsMax = 8,
            secondsTarget = null,
            restSeconds = 150,
            startWeightGrams = null,
            supersetGroup = null,
            logged = List(3) { LoggedSet(SetType.WORKING, 72_500, 8) },
            lastTime = List(4) { LoggedSet(SetType.WORKING, 72_500, 6) },
        )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the lock screen counts down to the next set, without its weight`() =
        test {
            val shown = countdown()
            assertEquals("Rest", shown.title)
            assertEquals("Bench press is next, set 4 of 4.", shown.text)
            assertEquals(listOf("Skip rest", "Add 15 s"), shown.actions.map { it.title.toString() })
            assertEquals(start.plusSeconds(150).toEpochMilli(), shown.`when`)
            assertTrue(shown.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
            assertEquals("Everybody may see it", Notification.VISIBILITY_PUBLIC, shown.visibility)
            assertEquals(Notification.GROUP_ALERT_SUMMARY, shown.groupAlertBehavior)
            assertEquals(start.plusSeconds(150), alarm())
        }

    @Test
    fun `the numbers show when the user wants that`() {
        reminders.choices.value = ReminderChoices(hidesNumbers = false)
        test {
            assertEquals("Bench press is next, set 4 of 4, at 72.5 kg.", countdown().text)
            ring()
            assertEquals("Last time you got 6 reps here. Aim for 8.", over()?.text)
        }
    }

    @Test
    fun `at the end it says so and stops`() =
        test {
            ring()
            assertEquals("Time for set 4", over()?.title)
            assertEquals("Bench press", over()?.text)
            assertEquals(listOf("Open workout"), over()?.actions?.map { it.title.toString() })
            assertTrue(vibrator.isVibrating)
            assertTrue(shadowOf(service).isStoppedBySelf)
            assertTrue(shadowOf(service).isForegroundStopped)

            timer.isOnScreen = true
            assertNull("The user is back", over())
        }

    @Test
    fun `it comes on time when battery saver holds the alarm back`() =
        test {
            val awake = ShadowPowerManager.getLatestWakeLock()
            assertTrue(awake.isHeld)
            now = start.plusSeconds(150)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(150))
            assertEquals("Time for set 4", over()?.title)
            assertNull("Not twice", alarm())
            assertFalse(awake.isHeld)
        }

    @Test
    fun `the workout screen speaks for itself`() =
        test {
            timer.isOnScreen = true
            ring()
            assertNull(over())
            assertFalse(vibrator.isVibrating)
            assertTrue(shadowOf(service).isStoppedBySelf)
        }

    @Test
    fun `it does not vibrate when the user turned that off`() {
        settings.lookAndFeel.value = LookAndFeel(vibratesAfterRest = false)
        test {
            ring()
            assertEquals("Time for set 4", over()?.title)
            assertFalse(vibrator.isVibrating)
        }
    }

    @Test
    fun `the buttons work without opening the app`() =
        test {
            press(RestTimerService.ADD)
            assertEquals(start.plusSeconds(165), workouts.live.value?.restEndsAt)
            assertEquals(start.plusSeconds(165), alarm())
            assertEquals(start.plusSeconds(165).toEpochMilli(), countdown().`when`)
            assertFalse(shadowOf(service).isStoppedBySelf)

            press(RestTimerService.SKIP)
            assertNull(workouts.live.value?.restEndsAt)
            assertNull(alarms.peekNextScheduledAlarm())
            assertNull(over())
            assertTrue(shadowOf(service).isStoppedBySelf)
        }

    @Test
    fun `a rest that is over stays over`() =
        test {
            now = start.plusSeconds(151)
            press(RestTimerService.ADD)
            assertEquals(start.plusSeconds(150), workouts.live.value?.restEndsAt)
        }

    @Test
    fun `every rest starts it, unless the user or the phone is against it`() =
        runTest(dispatcher) {
            val app = shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>())
            backgroundScope.launch { timer.keepUpToDate() }
            runCurrent()
            assertNull(app.nextStartedService)

            rest()
            runCurrent()
            assertEquals(RestTimerService::class.java.name, app.nextStartedService?.component?.className)
            now = start.plusSeconds(200)
            rest()
            runCurrent()
            assertEquals(RestTimerService::class.java.name, app.nextStartedService?.component?.className)

            reminders.choices.value = ReminderChoices(restTimer = false)
            runCurrent()
            assertNull(app.nextStartedService)
            phone.setNotificationsEnabled(false)
            reminders.choices.value = ReminderChoices(restTimer = true)
            runCurrent()
            assertNull(app.nextStartedService)
        }

    @Test
    fun `the question comes only while Android has to be asked, and once`() =
        runTest(dispatcher) {
            assertFalse("Android lets it through already", asks())
            phone.setNotificationsEnabled(false)
            assertTrue(asks())

            RestTimerViewModel(timer, reminders, notifications).answer(isYes = false)
            runCurrent()
            assertEquals(false, reminders.choices.value.restTimer)
            assertFalse(asks())
        }

    @Test
    fun `a question that could not be saved goes away for now`() =
        runTest(dispatcher) {
            phone.setNotificationsEnabled(false)
            reminders.isFull = true
            val viewModel = RestTimerViewModel(timer, reminders, notifications)
            val asks = backgroundScope.async { viewModel.asks.first { it } }
            runCurrent()
            assertTrue(asks.isCompleted)
            backgroundScope.launch { viewModel.asks.collect {} }
            viewModel.answer(isYes = true)
            runCurrent()
            assertFalse(viewModel.asks.value)
        }

    private fun TestScope.asks(): Boolean {
        val viewModel = RestTimerViewModel(timer, reminders, notifications)
        val job = launch { viewModel.asks.collect {} }
        runCurrent()
        job.cancel()
        return viewModel.asks.value
    }

    /** The service as it is after a set was logged. */
    private fun test(check: Running.() -> Unit) =
        runTest(dispatcher) {
            rest()
            val service = Robolectric.buildService(RestTimerService::class.java).get()
            service.timer = timer
            service.notifications = notifications
            service.clock = clock
            Running(this, service).apply {
                press(action = null)
                check()
            }
            service.onDestroy()
        }

    private fun rest() {
        workouts.live.value =
            workouts.open("push").copy(
                restEndsAt = now.plusSeconds(150),
                lastLoggedId = bench.id,
                exercises = listOf(bench),
            )
    }

    private inner class Running(
        private val scope: TestScope,
        val service: RestTimerService,
    ) {
        private var starts = 0

        fun press(action: String?) {
            service.onStartCommand(Intent().setAction(action), 0, ++starts)
            scope.runCurrent()
        }

        fun countdown(): Notification = shadowOf(service).lastForegroundNotification

        /** The second the rest ends. */
        fun ring() {
            val alarm = checkNotNull(alarms.peekNextScheduledAlarm())
            now = Instant.ofEpochMilli(alarm.triggerAtMs)
            checkNotNull(alarm.onAlarmListener).onAlarm()
            scope.runCurrent()
        }
    }

    private fun over(): Notification? = phone.allNotifications.find { it.category == Notification.CATEGORY_ALARM }

    private fun alarm() = alarms.peekNextScheduledAlarm()?.let { Instant.ofEpochMilli(it.triggerAtMs) }

    private val Notification.title get() = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    private val Notification.text get() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
}
