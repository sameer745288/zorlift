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
class RoutineTablesTest {
    private val db = ZorliftDatabase.open(ApplicationProvider.getApplicationContext<Context>())

    @After
    fun close() = db.close()

    @Test
    fun `everything saved comes back the same, and unknown stays unknown`() =
        runTest {
            db.exercises().insert(BenchPress)
            db.routines().insert(PushA)
            db.routines().insert(PushABench)

            assertEquals(BenchPress, db.exercises().byId(BenchPress.id))
            assertEquals(listOf(PushABench), db.routines().exercises(PushA.id))
        }

    @Test
    fun `an exercise that a routine uses cannot be deleted`() =
        runTest {
            db.exercises().insert(BenchPress)
            db.routines().insert(PushA)
            db.routines().insert(PushABench)

            val result =
                runCatching { db.useWriterConnection { it.executeSQL("DELETE FROM exercise") } }

            assertTrue("$result", result.exceptionOrNull() is SQLiteConstraintException)
            assertEquals(BenchPress, db.exercises().byId(BenchPress.id))
        }
}
