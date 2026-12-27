package io.github.sameer745288.zorlift.body

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class BodyViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 27)
    private val clock =
        Clock.fixed(today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private var canSave = true

    private val body =
        object : BodyRepository {
            override val entries = MutableStateFlow(emptyList<BodyEntry>())

            override suspend fun save(entry: BodyEntry): Boolean {
                if (canSave) entries.value = (without(entry) + entry).sortedBy { it.date }
                return canSave
            }

            override suspend fun delete(entry: BodyEntry): Boolean {
                if (canSave) entries.value = without(entry)
                return canSave
            }

            private fun without(entry: BodyEntry) =
                entries.value.filterNot { it.kind == entry.kind && it.date == entry.date }
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a first weigh-in never saves a number that the user did not choose`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.add()
            runCurrent()
            assertNull(viewModel.adding().value)
            assertFalse(viewModel.adding().canSave)
            viewModel.save()
            runCurrent()
            assertEquals(emptyList<BodyEntry>(), body.entries.value)

            viewModel.changeValue(71_400)
            runCurrent()
            viewModel.save()
            runCurrent()
            assertNull(viewModel.state.value?.adding)
            assertEquals(listOf(weight(today, 71_400)), body.entries.value)
        }

    @Test
    fun `starts from the last time, and from what the day already has`() =
        runTest(dispatcher) {
            val yesterday = weight(today.minusDays(1), 71_200)
            body.entries.value = listOf(weight(today.minusDays(3), 71_000), yesterday)
            val viewModel = open()
            viewModel.add()
            runCurrent()
            assertEquals(71_200, viewModel.adding().value)
            assertEquals(yesterday, viewModel.adding().before)
            assertNull(viewModel.adding().sameDay)

            viewModel.changeDate(yesterday.date)
            runCurrent()
            assertEquals(yesterday, viewModel.adding().sameDay)
            viewModel.step(up = true)
            runCurrent()
            assertEquals(71_300, viewModel.adding().value)

            viewModel.changeKind(MeasurementKind.WAIST)
            runCurrent()
            assertNull("A waist is not 71 metres", viewModel.adding().value)
        }

    @Test
    fun `a deleted entry can be put back`() =
        runTest(dispatcher) {
            val entry = weight(today, 71_200)
            body.entries.value = listOf(entry)
            val viewModel = open()
            viewModel.add()
            runCurrent()
            viewModel.delete()
            runCurrent()
            assertEquals(emptyList<BodyEntry>(), body.entries.value)
            assertEquals(entry, viewModel.state.value?.deleted)

            viewModel.undo()
            runCurrent()
            assertEquals(listOf(entry), body.entries.value)
            assertNull(viewModel.state.value?.deleted)
        }

    @Test
    fun `the form stays open when saving failed`() =
        runTest(dispatcher) {
            canSave = false
            val viewModel = open()
            viewModel.add()
            viewModel.changeValue(71_400)
            runCurrent()
            viewModel.save()
            runCurrent()
            assertNotNull(viewModel.state.value?.adding)
            assertTrue(checkNotNull(viewModel.state.value).saveFailed)
        }

    private fun weight(
        date: LocalDate,
        grams: Int,
    ) = BodyEntry(MeasurementKind.WEIGHT, grams, date)

    private fun TestScope.open(): BodyViewModel {
        val viewModel = BodyViewModel(body, clock, SavedStateHandle())
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun BodyViewModel.adding() = checkNotNull(state.value?.adding)
}
