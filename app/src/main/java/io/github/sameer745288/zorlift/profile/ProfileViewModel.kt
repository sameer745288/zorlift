package io.github.sameer745288.zorlift.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import io.github.sameer745288.zorlift.domain.body.weightTrend
import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.records
import io.github.sameer745288.zorlift.domain.training.weeksInARow
import io.github.sameer745288.zorlift.nutrition.localTime
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class ProfileState(
    /** Null when the user did not say. */
    val name: String?,
    /** Null when there has never been one. */
    val lastBackup: LocalDate?,
    val today: LocalDate,
    /** Null before the first weigh-in. */
    val weightGrams: Int?,
    val weeksInARow: Int,
    val records: Int,
    /** Null when the user did not say. */
    val equipment: Set<Equipment>? = null,
    /** In the plan that runs now. Null without one. */
    val trainingDays: Int? = null,
    val aim: Aim = Aim(),
    /** For food. Null without a limit. */
    val rupeesAMonth: Int? = null,
)

@HiltViewModel
class ProfileViewModel
    @Inject
    constructor(
        settings: SettingsRepository,
        backups: BackupRepository,
        body: BodyRepository,
        history: HistoryRepository,
        equipment: EquipmentRepository,
        plans: PlanRepository,
        budgets: BudgetRepository,
        clock: Clock,
        work: CoroutineDispatcher,
    ) : ViewModel() {
        /** Null until everything has been read. */
        val state: StateFlow<ProfileState?> =
            combine(
                settings.name,
                backups.lastBackup,
                body.entries,
                history.workouts,
                history.exercises,
            ) { name, lastBackup, entries, workouts, exercises ->
                val today = clock.instant().localDate()
                ProfileState(
                    name = name,
                    lastBackup = lastBackup?.localDate(),
                    today = today,
                    weightGrams = entries.weightTrend(today)?.grams,
                    weeksInARow = workouts.weeksInARow(today),
                    records = exercises.sumOf { it.records().size },
                )
            }.combine(equipment.owned) { profile, owned -> profile.copy(equipment = owned) }
                .combine(plans.schedule) { profile, schedule ->
                    profile.copy(trainingDays = schedule.now(profile.today)?.days?.size)
                }.combine(settings.aim) { profile, aim -> profile.copy(aim = aim) }
                .combine(budgets.all) { profile, budgets ->
                    profile.copy(rupeesAMonth = budgets.on(clock.localTime().toLocalDate())?.rupeesAMonth)
                }.flowOn(work)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
