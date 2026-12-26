package io.github.sameer745288.zorlift.data.database

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Every migration starts with real rows and checks them afterwards. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = context.getDatabasePath(ZorliftDatabase.FILE_NAME),
            driver = AndroidSQLiteDriver(),
            databaseClass = ZorliftDatabase::class,
        )

    @Test
    fun `1 to 2 keeps exercises and routines`() =
        runTest {
            val now = Now.toEpochMilli()
            helper.createDatabase(1).apply {
                execSQL(
                    """
                    INSERT INTO exercise (id, name, equipment_group, muscle_group, log_type, load_type, per_hand,
                        steps, demo_id, is_built_in, created_at, updated_at)
                    VALUES ('bench-press', 'Bench press', 'BARBELL', 'CHEST', 'WEIGHT_REPS', 'EXTERNAL', 0,
                        'Lower the bar to your chest.' || char(10) || 'Press it up.', 'bench-press', 1, $now, $now)
                    """,
                )
                execSQL(
                    """
                    INSERT INTO routine (id, name, position, created_at, updated_at)
                    VALUES ('push-a', 'Push A', 0, $now, $now)
                    """,
                )
                execSQL(
                    """
                    INSERT INTO routine_exercise (id, routine_id, exercise_id, position, sets, reps_min, reps_max,
                        rest_seconds, start_weight_g, progression, created_at, updated_at)
                    VALUES ('push-a-bench', 'push-a', 'bench-press', 0, 4, 6, 8, 150, 72500, 'ADD_WEIGHT', $now, $now)
                    """,
                )
                close()
            }

            helper.runMigrationsAndValidate(version = 2, migrations = emptyList()).close()

            val db = ZorliftDatabase.open(context)
            try {
                assertEquals(BenchPress, db.exercises().byId(BenchPress.id))
                assertEquals(listOf(PushABench), db.routines().exercises(PushA.id))
                db.workouts().insert(Workout)
                db.workouts().insert(WorkoutBench)
                db.workouts().insert(FirstSet)
                assertEquals(listOf(FirstSet), db.workouts().sets(WorkoutBench.id))
            } finally {
                db.close()
            }
        }
}
