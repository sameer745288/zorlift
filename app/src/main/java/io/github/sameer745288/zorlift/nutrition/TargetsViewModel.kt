package io.github.sameer745288.zorlift.nutrition

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import io.github.sameer745288.zorlift.domain.body.weightTrend
import io.github.sameer745288.zorlift.domain.food.Age
import io.github.sameer745288.zorlift.domain.food.BodyAnswers
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.Formula
import io.github.sameer745288.zorlift.domain.food.TargetInput
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.UsualDay
import io.github.sameer745288.zorlift.domain.food.WorkedOutTargets
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.workOut
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

enum class TargetsPage { QUESTIONS, RESULT, OWN, TOO_YOUNG }

data class TargetsState(
    val draft: TargetsDraft,
    val goal: Goal?,
    /** Null until every question has an answer. */
    val workedOut: WorkedOutTargets?,
    /** Those of the page, with what the user changed. */
    val targets: DailyTargets,
    val lowestKcal: Int,
    /** What keeps the user from going on. Null when nothing does. */
    @param:StringRes val missing: Int?,
    val today: LocalDate,
    val saveFailed: Boolean,
    val isDone: Boolean,
) {
    val ageYears: Int? get() = draft.answers.age?.yearsOn(today)
    val isTooLow: Boolean get() = targets.kcal?.let { it < lowestKcal } == true
}

/** What is on screen and not saved yet. It survives the app being closed by Android. */
data class TargetsDraft(
    val page: TargetsPage = TargetsPage.QUESTIONS,
    val weightGrams: Int? = null,
    val weightFrom: WeightFrom = WeightFrom.TYPED,
    /** Only with [WeightFrom.ONE_DAY]. */
    val weighedOn: LocalDate? = null,
    val answers: BodyAnswers = BodyAnswers(),
    val hasWorkoutsOfPlan: Boolean = false,
    /** What the user made of the numbers that were worked out for [changedFor]. */
    val changed: DailyTargets? = null,
    val changedFor: Goal? = null,
    val own: DailyTargets = DailyTargets(),
    val hadTargets: Boolean = false,
) : Serializable

enum class WeightFrom { AVERAGE, ONE_DAY, TYPED }

@HiltViewModel
class TargetsViewModel
    @Inject
    constructor(
        private val targets: TargetRepository,
        private val settings: SettingsRepository,
        private val body: BodyRepository,
        private val plans: PlanRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val draft = saved.getStateFlow<TargetsDraft?>(DRAFT, null)
        private val saveFailed = MutableStateFlow(false)
        private val isDone = MutableStateFlow(false)

        /** Null until everything has been read. */
        val state: StateFlow<TargetsState?> =
            combine(draft, settings.aim, saveFailed, isDone) { draft, aim, failed, done ->
                draft?.let { state(it, aim.goal, failed, done) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            if (draft.value == null) viewModelScope.launch { saved[DRAFT] = firstDraft() }
        }

        private suspend fun firstDraft(): TargetsDraft {
            val today = clock.localTime().toLocalDate()
            val trend = body.entries.first().weightTrend(today)
            val answers = settings.bodyAnswers.first()
            val planned =
                plans.schedule
                    .first()
                    .now(today)
                    ?.days
                    ?.size
            val now = targets.all.first().on(today)
            return TargetsDraft(
                weightGrams = trend?.grams,
                weightFrom =
                    when {
                        trend == null -> WeightFrom.TYPED
                        trend.weighedOn == null -> WeightFrom.AVERAGE
                        else -> WeightFrom.ONE_DAY
                    },
                weighedOn = trend?.weighedOn,
                answers =
                    answers.copy(
                        workoutsAWeek =
                            planned ?: answers.workoutsAWeek ?: settings.trainingTime.first().daysAWeek ?: 0,
                    ),
                hasWorkoutsOfPlan = planned != null,
                own = now ?: DailyTargets(),
                hadTargets = now != null,
            )
        }

        private fun state(
            draft: TargetsDraft,
            goal: Goal?,
            saveFailed: Boolean,
            isDone: Boolean,
        ): TargetsState {
            val today = clock.localTime().toLocalDate()
            val missingAnswer = draft.missingAnswer()
            val workedOut = if (missingAnswer == null) draft.input(goal, today).workOut() else null
            val shown =
                when {
                    draft.page == TargetsPage.OWN -> draft.own
                    draft.changed != null && draft.changedFor == goal -> draft.changed
                    else -> workedOut?.targets ?: DailyTargets()
                }
            val lowest = (draft.answers.formula ?: Formula.MIDDLE).lowestKcal
            return TargetsState(
                draft = draft,
                goal = goal,
                workedOut = workedOut,
                targets = shown,
                lowestKcal = lowest,
                missing =
                    when (draft.page) {
                        TargetsPage.QUESTIONS -> {
                            missingAnswer
                        }

                        else -> {
                            shown.mistake(lowest)
                                ?: R.string.targets_needs_number.takeIf { shown.isEmpty && !draft.hadTargets }
                        }
                    },
                today = today,
                saveFailed = saveFailed,
                isDone = isDone,
            )
        }

        fun typeWeight(grams: Int?) = edit { it.copy(weightGrams = grams, weightFrom = WeightFrom.TYPED) }

        fun typeHeight(millimetres: Int?) = answer { it.copy(heightMillimetres = millimetres) }

        fun typeAge(years: Int?) =
            answer { answers -> answers.copy(age = years?.let { Age(it, on = clock.localTime().toLocalDate()) }) }

        fun choose(formula: Formula) = answer { it.copy(formula = formula) }

        fun choose(day: UsualDay) = answer { it.copy(day = day) }

        fun changeWorkouts(change: Int) =
            edit {
                val workouts = ((it.answers.workoutsAWeek ?: 0) + change).coerceIn(BodyAnswers.WorkoutsAWeek)
                it.copy(answers = it.answers.copy(workoutsAWeek = workouts), hasWorkoutsOfPlan = false)
            }

        /** The numbers start again from the answers. */
        fun workOut() {
            if (now()?.missing == null) open(TargetsPage.RESULT)
        }

        /** Asks for nothing but the age. */
        fun typeOwn() {
            if (now()?.ageYears in BodyAnswers.AgeYears) open(TargetsPage.OWN)
        }

        /** Nobody gets a number to stay under while they are growing, also not one of their own. */
        private fun open(page: TargetsPage) {
            val age = now()?.ageYears ?: return
            edit { it.copy(page = if (age < DailyTargets.LOWEST_AGE) TargetsPage.TOO_YOUNG else page, changed = null) }
        }

        /** Returns false on the first page. */
        fun back(): Boolean {
            if (draft.value?.page == TargetsPage.QUESTIONS) return false
            saveFailed.value = false
            edit { it.copy(page = TargetsPage.QUESTIONS) }
            return true
        }

        fun changeOwn(change: (DailyTargets) -> DailyTargets) = edit { it.copy(own = change(it.own)) }

        fun stepKcal(up: Boolean) =
            step { targets, state ->
                targets.copy(
                    kcal =
                        targets.kcal?.next(
                            up,
                            DailyTargets.KCAL_STEP,
                            state.lowestKcal..DailyTargets.MOST_KCAL,
                        ),
                )
            }

        fun stepProtein(up: Boolean) =
            step { targets, _ ->
                targets.copy(proteinGrams = targets.proteinGrams?.next(up, DailyTargets.GRAMS_STEP, DailyTargets.Grams))
            }

        fun stepFat(up: Boolean) =
            step { targets, _ ->
                targets.copy(fatGrams = targets.fatGrams?.next(up, DailyTargets.GRAMS_STEP, DailyTargets.Grams))
            }

        fun stepWater(up: Boolean) =
            step { targets, _ ->
                targets.copy(
                    waterMillilitres = targets.waterMillilitres?.next(up, DailyTargets.WATER_STEP, DailyTargets.Water),
                )
            }

        /** From the draft itself, because a quick second tap comes before the screen has the first one. */
        private fun now(): TargetsState? {
            val shown = state.value ?: return null
            return state(draft.value ?: return null, shown.goal, shown.saveFailed, shown.isDone)
        }

        private fun step(change: (DailyTargets, TargetsState) -> DailyTargets) {
            val now = now() ?: return
            edit { it.copy(changed = change(now.targets, now), changedFor = now.goal) }
        }

        fun save() {
            val now = now()?.takeIf { it.missing == null } ?: return
            keep(now.targets)
        }

        /** Someone who is too young keeps the answer, so the food screen does not ask again before it is time. */
        fun goWithoutTargets() = keep(DailyTargets().takeIf { draft.value?.hadTargets == true })

        private fun keep(new: DailyTargets?) {
            val answers = draft.value?.answers ?: return
            viewModelScope.launch {
                val isSaved = settings.changeBodyAnswers(answers) && (new == null || targets.change(new))
                saveFailed.value = !isSaved
                isDone.value = isSaved
            }
        }

        private fun answer(change: (BodyAnswers) -> BodyAnswers) = edit { it.copy(answers = change(it.answers)) }

        private fun edit(change: (TargetsDraft) -> TargetsDraft) {
            saved[DRAFT] = change(draft.value ?: return)
        }

        private companion object {
            const val DRAFT = "draft"
        }
    }

@StringRes
private fun TargetsDraft.missingAnswer(): Int? =
    when {
        weightGrams == null -> R.string.targets_needs_weight
        weightGrams !in BodyAnswers.WeightGrams -> R.string.targets_check_weight
        answers.heightMillimetres == null -> R.string.targets_needs_height
        answers.heightMillimetres !in BodyAnswers.HeightMillimetres -> R.string.targets_check_height
        answers.age == null -> R.string.targets_needs_age
        answers.age?.years !in BodyAnswers.AgeYears -> R.string.targets_check_age
        answers.formula == null -> R.string.targets_needs_formula
        answers.day == null -> R.string.targets_needs_day
        else -> null
    }

/** Only when [missingAnswer] is null. */
private fun TargetsDraft.input(
    goal: Goal?,
    today: LocalDate,
) = TargetInput(
    weightGrams = checkNotNull(weightGrams),
    heightMillimetres = checkNotNull(answers.heightMillimetres),
    ageYears = checkNotNull(answers.age).yearsOn(today),
    formula = checkNotNull(answers.formula),
    day = checkNotNull(answers.day),
    workoutsAWeek = answers.workoutsAWeek ?: 0,
    goal = goal,
)

@StringRes
private fun DailyTargets.mistake(lowestKcal: Int): Int? {
    val isPossible =
        kcal?.let { it in lowestKcal..DailyTargets.MOST_KCAL } != false &&
            proteinGrams?.let { it in DailyTargets.Grams } != false &&
            fatGrams?.let { it in DailyTargets.Grams } != false &&
            waterMillilitres?.let { it in DailyTargets.Water } != false
    return R.string.targets_check_numbers.takeIf { !isPossible || isOverfull }
}

/** The next round number, also from one in between. */
private fun Int.next(
    up: Boolean,
    step: Int,
    range: IntRange,
): Int = (if (up) (this / step + 1) * step else (this - 1) / step * step).coerceIn(range)
