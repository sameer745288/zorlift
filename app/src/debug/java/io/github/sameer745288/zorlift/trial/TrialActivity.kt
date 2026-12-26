package io.github.sameer745288.zorlift.trial

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.workout.LiveWorkoutScreen
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Starts a real workout for trying out the logging screen, until routines can be made in the app. */
@AndroidEntryPoint
class TrialActivity : ComponentActivity() {
    @Inject
    lateinit var database: ZorliftDatabase

    @Inject
    lateinit var workouts: WorkoutRepository

    @Inject
    lateinit var exercises: ExerciseRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val isOpen = workouts.live.map { it != null }
        // The trial screen can only log a weight and reps.
        val choices = exercises.all.map { all -> all.filter { it.logType == LogType.WEIGHT_REPS } }
        setContent {
            ZorliftTheme {
                val open by isOpen.collectAsStateWithLifecycle(initialValue = null)
                val library by choices.collectAsStateWithLifecycle(initialValue = emptyList())
                val scope = rememberCoroutineScope()
                when (open) {
                    true -> {
                        LiveWorkoutScreen(onBack = ::finish)
                    }

                    false -> {
                        TrialSetup(
                            library,
                            onStart = { scope.launch { workouts.start(database.saveTrialRoutine(it)) } },
                        )
                    }

                    null -> {}
                }
            }
        }
    }
}
