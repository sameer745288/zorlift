package io.github.sameer745288.zorlift.data.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutTablesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var db = ZorliftDatabase.open(context)

    @After
    fun close() = db.close()

    @Test
    fun `a logged set is still there after the app closes`() =
        runTest {
            logFirstSet()

            db.close()
            db = ZorliftDatabase.open(context)

            assertEquals(Workout, db.workouts().session(Workout.id))
            assertEquals(listOf(FirstSet), db.workouts().sets(WorkoutBench.id))
        }

    @Test
    fun `the same set cannot be logged twice`() =
        runTest {
            logFirstSet()

            val result = runCatching { db.workouts().insert(FirstSet.copy(id = "second-tap")) }

            assertTrue("$result", result.exceptionOrNull() is SQLiteConstraintException)
            assertEquals(listOf(FirstSet), db.workouts().sets(WorkoutBench.id))
        }

    @Test
    fun `deleting a routine keeps its past workouts`() =
        runTest {
            logFirstSet()

            db.useWriterConnection { it.executeSQL("DELETE FROM routine") }

            assertEquals(Workout.copy(routineId = null), db.workouts().session(Workout.id))
            assertEquals(listOf(FirstSet), db.workouts().sets(WorkoutBench.id))
        }

    private suspend fun logFirstSet() {
        db.exercises().insert(BenchPress)
        db.routines().insert(PushA)
        db.workouts().insert(Workout)
        db.workouts().insert(WorkoutBench)
        db.workouts().insert(FirstSet)
    }
}
