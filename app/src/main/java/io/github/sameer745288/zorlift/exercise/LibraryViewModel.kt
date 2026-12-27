package io.github.sameer745288.zorlift.exercise

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.designsystem.Figure
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.ExerciseSection
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.sections
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class LibraryState(
    val equipment: EquipmentGroup? = null,
    val muscle: MuscleGroup? = null,
    val content: LibraryContent = LibraryContent.Loading,
)

sealed interface LibraryContent {
    data object Loading : LibraryContent

    data object Failed : LibraryContent

    data class Ready(
        /** After both filters. */
        val sections: List<ExerciseSection>,
        /** The groups that have at least one exercise. */
        val equipmentChoices: List<EquipmentGroup>,
    ) : LibraryContent
}

@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        repository: ExerciseRepository,
        ownedEquipment: EquipmentRepository,
        private val figures: Figures,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val attempt = MutableStateFlow(0)
        private val equipment = saved.getStateFlow<EquipmentGroup?>(EQUIPMENT, null)
        private val muscle = saved.getStateFlow<MuscleGroup?>(MUSCLE, null)

        @OptIn(ExperimentalCoroutinesApi::class)
        private val exercises =
            attempt.flatMapLatest { repository.all.map { Result.success(it) }.catch { emit(Result.failure(it)) } }

        private val offered = MutableStateFlow<(Exercise) -> Boolean> { true }

        val state: StateFlow<LibraryState> =
            combine(
                exercises,
                offered,
                equipment,
                muscle,
                ownedEquipment.owned,
            ) { result, offered, equipment, muscle, owned ->
                LibraryState(
                    equipment = equipment,
                    muscle = muscle,
                    content =
                        result.fold(
                            onSuccess = { all ->
                                val exercises = all.filter(offered)
                                LibraryContent.Ready(
                                    sections = exercises.sections(equipment, muscle, owned),
                                    equipmentChoices = exercises.sections(owned = owned).map { it.equipment },
                                )
                            },
                            onFailure = { LibraryContent.Failed },
                        ),
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

        /** Leaves out what can not be chosen here. */
        fun offerOnly(condition: (Exercise) -> Boolean) {
            offered.value = condition
        }

        /** Null shows everything. */
        fun choose(equipment: EquipmentGroup?) {
            saved[EQUIPMENT] = equipment
        }

        fun choose(muscle: MuscleGroup?) {
            saved[MUSCLE] = muscle
        }

        fun tryAgain() = attempt.update { it + 1 }

        suspend fun figure(demoId: String): Figure = figures.load(demoId)

        private companion object {
            const val EQUIPMENT = "equipment"
            const val MUSCLE = "muscle"
        }
    }
