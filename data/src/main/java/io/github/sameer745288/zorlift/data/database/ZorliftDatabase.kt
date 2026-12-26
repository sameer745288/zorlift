package io.github.sameer745288.zorlift.data.database

import android.content.Context
import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver

@Database(
    version = 1,
    entities = [
        ExerciseEntity::class,
        ExerciseMuscleEntity::class,
        ExerciseNeedEntity::class,
        OwnedEquipmentEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        BodyMeasurementEntity::class,
    ],
)
@ColumnTypeConverters(Converters::class)
abstract class ZorliftDatabase : RoomDatabase() {
    abstract fun exercises(): ExerciseDao

    abstract fun routines(): RoutineDao

    companion object {
        const val FILE_NAME = "zorlift.db"

        /** Without a migration this fails instead of erasing data. Never add a destructive fallback. */
        fun open(context: Context): ZorliftDatabase =
            Room
                .databaseBuilder<ZorliftDatabase>(context, FILE_NAME)
                .setDriver(AndroidSQLiteDriver())
                .build()
    }
}
