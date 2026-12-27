package io.github.sameer745288.zorlift.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.training.RoomExerciseRepository
import io.github.sameer745288.zorlift.data.training.RoomHistoryRepository
import io.github.sameer745288.zorlift.data.training.RoomRoutineRepository
import io.github.sameer745288.zorlift.data.training.RoomWorkoutRepository
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    fun clock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): ZorliftDatabase = ZorliftDatabase.open(context)

    @Provides
    @Singleton
    fun workouts(
        database: ZorliftDatabase,
        clock: Clock,
    ): WorkoutRepository = RoomWorkoutRepository(database, clock)

    @Provides
    @Singleton
    fun history(database: ZorliftDatabase): HistoryRepository = RoomHistoryRepository(database)

    @Provides
    @Singleton
    fun routines(
        database: ZorliftDatabase,
        clock: Clock,
    ): RoutineRepository = RoomRoutineRepository(database, clock)

    @Provides
    @Singleton
    fun exercises(
        @ApplicationContext context: Context,
        database: ZorliftDatabase,
        clock: Clock,
    ): ExerciseRepository = RoomExerciseRepository(context, database, clock)
}
