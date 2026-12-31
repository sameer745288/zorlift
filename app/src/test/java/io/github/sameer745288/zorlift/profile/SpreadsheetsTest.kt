package io.github.sameer745288.zorlift.profile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.body.FakeBodyRepository
import io.github.sameer745288.zorlift.domain.backup.ExportedSet
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.settings.LengthUnit
import io.github.sameer745288.zorlift.domain.settings.Units
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.domain.training.SetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class SpreadsheetsTest {
    private val day = LocalDate.of(2026, 12, 27)
    private val exports = FakeExportRepository()
    private val body = FakeBodyRepository()
    private val settings = FakeSettingsRepository()
    private val spreadsheets =
        Spreadsheets(
            ApplicationProvider.getApplicationContext<Context>(),
            exports,
            body,
            settings,
            work = Dispatchers.Unconfined,
        )

    @Test
    fun `every set is a line, and what is not known stays empty`() =
        runTest {
            val bench = ExportedSet(day, "Push A", "Bench press", 1, SetType.WARMUP, 40_000, false, 10, null, null)
            exports.sets =
                listOf(
                    bench,
                    bench.copy(number = 2, type = SetType.WORKING, weightGrams = 72_500, reps = 8, repsLeft = 2),
                    bench.copy(
                        exercise = "Farmer carry",
                        weightGrams = 24_000,
                        perHand = true,
                        reps = null,
                        seconds = 45,
                    ),
                    bench.copy(workout = "=Legs, B", exercise = "Plank", weightGrams = null, reps = null, seconds = 60),
                )
            assertEquals(4, spreadsheets.save(Spreadsheet.WORKOUTS, "a"))
            assertEquals(
                listOf(
                    "Date,Workout,Exercise,Set,Kind of set,Weight (kg),In each hand,Reps,Seconds,Reps left in the tank",
                    "2026-12-27,Push A,Bench press,1,Warm-up,40,,10,,",
                    "2026-12-27,Push A,Bench press,2,Working set,72.5,,8,,2",
                    "2026-12-27,Push A,Farmer carry,1,Warm-up,24,Yes,,45,",
                    "2026-12-27,\"'=Legs, B\",Plank,1,Warm-up,,,,60,",
                ),
                lines("a"),
            )
        }

    @Test
    fun `the body is in the units of the user, the oldest first`() =
        runTest {
            settings.changeUnits(Units(weights = WeightUnit.POUNDS, lengths = LengthUnit.INCHES))
            body.save(BodyEntry(MeasurementKind.WAIST, 889, day))
            body.save(BodyEntry(MeasurementKind.WEIGHT, 71_400, day))
            body.save(BodyEntry(MeasurementKind.WEIGHT, 90_718, day.minusDays(1)))
            assertEquals(3, spreadsheets.save(Spreadsheet.BODY, "a"))
            assertEquals(
                listOf(
                    "Date,Measurement,Value,Unit",
                    "2026-12-26,Weight,200,lb",
                    "2026-12-27,Weight,157.41,lb",
                    "2026-12-27,Waist,35,in",
                ),
                lines("a"),
            )
        }

    @Test
    fun `a file that was not saved is not counted`() =
        runTest {
            exports.isFull = true
            assertNull(spreadsheets.save(Spreadsheet.BODY, "a"))
        }

    private fun lines(file: String) =
        exports.files
            .getValue(file)
            .removePrefix("\uFEFF")
            .trimEnd()
            .split("\r\n")
}
