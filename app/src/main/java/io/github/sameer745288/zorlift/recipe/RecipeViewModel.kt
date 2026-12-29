package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecipeState(
    /** Null when it is not there any more. */
    val recipe: Recipe?,
    /** For how many the amounts are. */
    val people: Int,
    val changeFailed: Boolean,
)

@HiltViewModel(assistedFactory = RecipeViewModel.Factory::class)
class RecipeViewModel
    @AssistedInject
    constructor(
        @Assisted private val id: String,
        private val recipes: RecipeRepository,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        /** 0 until the user changes it. */
        private val people = saved.getStateFlow(PEOPLE, 0)
        private val changeFailed = MutableStateFlow(false)

        /** Null until it has been read. */
        val state: StateFlow<RecipeState?> =
            combine(
                recipes.all.catch { emit(emptyList()) },
                people,
                changeFailed,
            ) { all, people, changeFailed ->
                val recipe = all.find { it.id == id }
                RecipeState(recipe, people.takeIf { it > 0 } ?: recipe?.servings ?: 1, changeFailed)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun cookFor(people: Int) {
            saved[PEOPLE] = people.coerceIn(Recipe.Servings)
        }

        fun changeSaved(isSaved: Boolean) {
            viewModelScope.launch { changeFailed.value = !recipes.changeSaved(id, isSaved) }
        }

        @AssistedFactory
        interface Factory {
            fun create(id: String): RecipeViewModel
        }

        private companion object {
            const val PEOPLE = "people"
        }
    }
