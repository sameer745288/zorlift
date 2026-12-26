package io.github.sameer745288.zorlift.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.sameer745288.zorlift.exercise.ExerciseScreen
import io.github.sameer745288.zorlift.exercise.LibraryScreen
import kotlinx.serialization.Serializable

@Serializable
data object Library : NavKey

@Serializable
data class ExerciseDemo(
    val exerciseId: String,
) : NavKey

@Composable
fun ZorliftNavigation(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(Library)
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { backStack.removeLastOrNull() },
        // Each screen keeps its scroll position and its view model for as long as it is on the stack.
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<Library> {
                    LibraryScreen(
                        // A double tap must not open the same exercise twice.
                        onExercise = { id -> if (backStack.last() == Library) backStack.add(ExerciseDemo(id)) },
                    )
                }
                entry<ExerciseDemo> { key ->
                    ExerciseScreen(
                        exerciseId = key.exerciseId,
                        onBack = { backStack.remove(key) },
                    )
                }
            },
    )
}
