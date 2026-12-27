package io.github.sameer745288.zorlift.profile

import io.github.sameer745288.zorlift.di.AppVersion
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.backup.SavedBackup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val now = Instant.parse("2026-12-27T12:00:00Z")
    private val destinations = mutableListOf<String>()
    private var result = CompletableDeferred<SavedBackup?>()

    private val backups =
        object : BackupRepository {
            override val lastBackup = MutableStateFlow<Instant?>(null)

            override suspend fun save(destination: String): SavedBackup? {
                destinations += destination
                return result.await()
            }
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `it says saved only once the backup is there`() =
        runTest(dispatcher) {
            val viewModel = SettingsViewModel(backups, Clock.fixed(now, ZoneOffset.UTC), AppVersion("0.1.0"))
            backgroundScope.launch { viewModel.state.collect {} }
            runCurrent()
            assertNull(viewModel.state.value?.lastBackup)

            viewModel.backUp("a")
            viewModel.backUp("b")
            runCurrent()
            assertEquals(BackupProgress.Saving, viewModel.state.value?.progress)
            assertEquals("One at a time", listOf("a"), destinations)

            result.complete(SavedBackup(workouts = 14, weighIns = 6))
            runCurrent()
            assertEquals(BackupProgress.Saved(SavedBackup(14, 6)), viewModel.state.value?.progress)

            result = CompletableDeferred<SavedBackup?>().apply { complete(null) }
            viewModel.backUp("c")
            runCurrent()
            assertEquals(BackupProgress.NotSaved, viewModel.state.value?.progress)
        }
}
