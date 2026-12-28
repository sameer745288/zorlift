package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanCopy
import io.github.sameer745288.zorlift.domain.planning.PlanReason
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.planning.ReadyPlanRepository
import io.github.sameer745288.zorlift.domain.planning.Wishes
import io.github.sameer745288.zorlift.domain.planning.bestFor
import io.github.sameer745288.zorlift.domain.planning.leastTime
import io.github.sameer745288.zorlift.domain.planning.reasonsFor
import io.github.sameer745288.zorlift.domain.planning.wishes
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

sealed interface FirstPlanState {
    data class Fits(
        val plan: ReadyPlan,
        val wishes: Wishes,
        val reasons: List<PlanReason>,
        val saveFailed: Boolean = false,
        /** Saved, so Home can open. */
        val isDone: Boolean = false,
    ) : FirstPlanState

    data class NoneFits(
        /** What the ready plans take at least. */
        val least: TrainingTime,
    ) : FirstPlanState
}

/** Offers the ready plan that suits the answers of the first start. */
@HiltViewModel
class FirstPlanViewModel
    @Inject
    constructor(
        readyPlans: ReadyPlanRepository,
        settings: SettingsRepository,
        equipment: EquipmentRepository,
        private val plans: PlanRepository,
        private val copyReadyPlan: CopyReadyPlan,
        private val clock: Clock,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow<FirstPlanState?>(null)
        private var isSaving = false

        /** Null until the plans have been read. */
        val state: StateFlow<FirstPlanState?> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                val wishes = wishes(settings, equipment).first()
                val all = readyPlans.all()
                mutableState.value =
                    all.bestFor(wishes)?.let { FirstPlanState.Fits(it, wishes, it.reasonsFor(wishes)) }
                        ?: FirstPlanState.NoneFits(all.leastTime())
            }
        }

        /** From today on. */
        fun start() {
            val now = state.value as? FirstPlanState.Fits ?: return
            if (isSaving || now.isDone) return
            isSaving = true
            viewModelScope.launch {
                val copy = copyReadyPlan(now.plan.id)
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                val isSaved = copy != null && plans.start(copy.toPlan(today), copy.routines)
                mutableState.value = now.copy(isDone = isSaved, saveFailed = !isSaved)
                isSaving = false
            }
        }
    }

private fun PlanCopy.toPlan(startDate: LocalDate): Plan {
    val names = routines.associate { it.id to it.name }
    return Plan(
        id = UUID.randomUUID().toString(),
        name = name,
        startDate = startDate,
        weeks = null,
        days = days.mapValues { (_, id) -> PlannedRoutine(id, names.getValue(id)) },
    )
}
