package io.github.sameer745288.zorlift.data.database

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver

@Database(
    version = ZorliftDatabase.VERSION,
    entities = [
        ExerciseEntity::class,
        ExerciseMuscleEntity::class,
        ExerciseNeedEntity::class,
        OwnedEquipmentEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        BodyMeasurementEntity::class,
        WorkoutSessionEntity::class,
        SessionExerciseEntity::class,
        SetEntryEntity::class,
        PlanEntity::class,
        PlanDayEntity::class,
        PlanChangeEntity::class,
    ],
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
    ],
)
@ColumnTypeConverters(Converters::class)
abstract class ZorliftDatabase : RoomDatabase() {
    abstract fun exercises(): ExerciseDao

    abstract fun routines(): RoutineDao

    abstract fun workouts(): WorkoutDao

    abstract fun body(): BodyDao

    abstract fun plans(): PlanDao

    internal abstract fun everyRow(): EveryRowDao

    companion object {
        const val VERSION = 4
        const val FILE_NAME = "zorlift.db"

        /** Without a migration this fails instead of erasing data. Never add a destructive fallback. */
        fun open(context: Context): ZorliftDatabase =
            Room
                .databaseBuilder<ZorliftDatabase>(context, FILE_NAME)
                .setDriver(AndroidSQLiteDriver())
                .build()

        /** An empty database that is gone once it is closed. */
        internal fun inMemory(context: Context): ZorliftDatabase =
            Room
                .inMemoryDatabaseBuilder<ZorliftDatabase>(context)
                .setDriver(AndroidSQLiteDriver())
                .build()
    }
}
