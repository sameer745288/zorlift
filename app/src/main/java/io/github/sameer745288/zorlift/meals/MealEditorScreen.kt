package io.github.sameer745288.zorlift.meals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.NameBox
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuestionSheet
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.name
import io.github.sameer745288.zorlift.domain.food.nutrition
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.nutrition.AmountEditor
import io.github.sameer745288.zorlift.nutrition.EatenRow
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.Missing
import io.github.sameer745288.zorlift.nutrition.NoMatch
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.SaveFailed
import io.github.sameer745288.zorlift.nutrition.SearchField
import io.github.sameer745288.zorlift.nutrition.Servings
import io.github.sameer745288.zorlift.nutrition.findsNothing
import io.github.sameer745288.zorlift.nutrition.foodLists
import io.github.sameer745288.zorlift.nutrition.gramsText
import io.github.sameer745288.zorlift.nutrition.label
import io.github.sameer745288.zorlift.recipe.ServingNumbers
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.routine.Question

/** Makes a meal or changes one. Its pages belong together, because nothing is saved before the end. */
@Composable
fun MealEditorScreen(
    /** Null makes a new one, and a meal of the app an own version of it. */
    mealId: String?,
    place: PlanPlace,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    onRemoved: () -> Unit,
    onNewFood: (name: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MealEditorViewModel =
        hiltViewModel<MealEditorViewModel, MealEditorViewModel.Factory>(
            creationCallback = { it.create(mealId, place) },
        ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val end by viewModel.end.collectAsStateWithLifecycle()
    LaunchedEffect(end) {
        when (end) {
            MealEditorEnd.Saved -> {
                onSaved()
            }

            MealEditorEnd.Removed -> {
                onRemoved()
            }

            MealEditorEnd.Gone -> {
                onClose()
            }

            null -> {}
        }
    }
    var asksToLeave by rememberSaveable { mutableStateOf(false) }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val page = current.edit.page
        val back = {
            when {
                page != MealEdit.Page.Overview -> viewModel.back()
                current.edit.isChanged -> asksToLeave = true
                else -> onClose()
            }
        }
        BackHandler(enabled = page != MealEdit.Page.Overview || current.edit.isChanged, onBack = back)
        when (page) {
            MealEdit.Page.Overview -> Overview(current, viewModel, back)
            MealEdit.Page.Picker -> PartPicker(current.search, viewModel, back, onNewFood)
            is MealEdit.Page.Amount -> PartAmount(current, page.part, viewModel, back)
        }
        if (asksToLeave) LeaveQuestion(current, viewModel, onLeave = onClose, onDismiss = { asksToLeave = false })
    }
}

@Composable
private fun LeaveQuestion(
    state: MealEditorState,
    viewModel: MealEditorViewModel,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val canSave = state.missing == null
    Question(
        title = stringResource(if (canSave) R.string.routine_leave_title else R.string.routine_leave_unfinished),
        confirm = stringResource(if (canSave) R.string.meal_save else R.string.routine_keep_editing),
        onConfirm = { if (canSave) viewModel.save() },
        other = stringResource(R.string.routine_leave),
        onOther = onLeave,
        onDismiss = onDismiss,
    )
}

@Composable
private fun Overview(
    state: MealEditorState,
    viewModel: MealEditorViewModel,
    onBack: () -> Unit,
) {
    val draft = state.edit.draft
    var asksToRemove by rememberSaveable { mutableStateOf(false) }
    EditorPage(
        onBack = onBack,
        action = {},
        button = {
            if (state.saveFailed) SaveFailed()
            MainButton(
                text = stringResource(state.missing ?: R.string.meal_save),
                onClick = viewModel::save,
                enabled = state.missing == null,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.edit.isInList) {
                PlainButton(stringResource(R.string.meal_remove), { asksToRemove = true }, Modifier.fillMaxWidth())
            }
        },
    ) {
        val isNew = !state.edit.isInList && draft.copiedFromId == null
        PageTitle(stringResource(if (isNew) R.string.meal_new else R.string.meal_change))
        if (!isNew && !state.edit.isInList) PageText(stringResource(R.string.meal_change_hint))
        Spacer(Modifier.height(Spacing.l))
        NameBox(stringResource(R.string.new_food_name), draft.name, viewModel::rename)
        Text(
            text = stringResource(R.string.recipe_good_for),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = Spacing.l, bottom = Spacing.xs).semantics { heading() },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Meal.entries.forEach {
                ZorliftChip(stringResource(it.label), it in draft.goodFor, { viewModel.changeGoodFor(it) })
            }
        }
        Parts(state.meal, viewModel)
    }
    if (asksToRemove) {
        RemoveQuestion(state, viewModel::removeMeal, onDismiss = { asksToRemove = false })
    }
}

@Composable
private fun Parts(
    meal: SetMeal,
    viewModel: MealEditorViewModel,
) {
    if (meal.parts.isNotEmpty()) {
        Text(
            text = stringResource(R.string.meal_parts),
            style = ZorliftType.section,
            modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.xs).semantics { heading() },
        )
        RowCard {
            meal.parts.forEachIndexed { index, part ->
                if (index > 0) Line()
                EatenRow(part.name, partText(part), part.nutrition, onClick = { viewModel.openPart(part.id) })
            }
        }
    }
    QuietButton(
        text = stringResource(R.string.meal_add_part),
        onClick = viewModel::openPicker,
        modifier = Modifier.fillMaxWidth().padding(top = if (meal.parts.isEmpty()) Spacing.xl else Spacing.m),
    )
    if (meal.parts.isEmpty()) return
    val total = meal.parts.map { it.nutrition }.total()
    FlowRow(
        modifier = Modifier.padding(vertical = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(44.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        BigNumber(kcalNumber(total.nutrition.kcalTenths), stringResource(R.string.unit_kcal))
        BigNumber(
            number = gramsText(total.nutrition.proteinMilligrams),
            text = stringResource(R.string.protein).lowercase(),
        )
    }
    Missing(total)
}

@Composable
private fun PartPicker(
    search: PartSearch,
    viewModel: MealEditorViewModel,
    onBack: () -> Unit,
    onNewFood: (name: String) -> Unit,
) = Column(Modifier.safeDrawingPadding().imePadding()) {
    val field = rememberTextFieldState(search.query)
    val focus = remember { FocusRequester() }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(viewModel::search) }
    Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
        BackButton(onBack)
        PageTitle(stringResource(R.string.meal_add_part))
        SearchField(
            field = field,
            label = stringResource(R.string.add_food_search),
            example = stringResource(R.string.add_food_search_example),
            modifier = Modifier.padding(top = Spacing.l, bottom = Spacing.m).focusRequester(focus),
        )
    }
    val typed = search.query.trim()
    if (search.content.findsNothing && typed.isNotEmpty()) {
        NoMatch(
            typed = typed,
            onCreate = { onNewFood(typed) },
            onSearchAgain = {
                field.clearText()
                focus.requestFocus()
            },
        )
    } else {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = Spacing.screenEdge)) {
            foodLists(search.content, search.filter, typed.isNotEmpty(), viewModel::choose, viewModel::pick)
        }
        QuietButton(
            text = stringResource(R.string.new_food_title),
            onClick = { onNewFood("") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge, vertical = Spacing.m),
        )
    }
}

@Composable
private fun PartAmount(
    state: MealEditorState,
    draft: PartDraft,
    viewModel: MealEditorViewModel,
    onBack: () -> Unit,
) {
    val part = state.part
    val food = state.food
    val isNew =
        state.edit.draft.parts
            .none { it.id == draft.id }
    val missing =
        when {
            part == null -> R.string.food_needs_form
            part is MealPart.OfFood && part.grams == 0 -> R.string.food_needs_amount
            else -> null
        }
    EditorPage(
        onBack = onBack,
        action = {},
        button = {
            StrongButton(
                text = stringResource(missing ?: if (isNew) R.string.meal_add else R.string.done),
                onClick = viewModel::done,
                enabled = missing == null,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!isNew) {
                PlainButton(stringResource(R.string.meal_remove_part), viewModel::removePart, Modifier.fillMaxWidth())
            }
        },
    ) {
        PageTitle(part?.name ?: food?.name.orEmpty())
        PageText(stringResource(R.string.meal_for_one))
        if (food != null) {
            AmountEditor(
                food = food,
                variant = (part as? MealPart.OfFood)?.variant,
                grams = (draft as PartDraft.OfFood).grams,
                nutrition = part?.nutrition,
                onForm = viewModel::choose,
                onGrams = viewModel::changeGrams,
            )
        } else if (part is MealPart.OfRecipe) {
            Servings(part.halfServings, viewModel::changeServings)
            ServingNumbers(part.nutrition, Modifier.padding(top = Spacing.xxl))
        }
    }
}

@Composable
private fun RemoveQuestion(
    state: MealEditorState,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) = QuestionSheet(
    title = stringResource(R.string.edit_exercise_remove_question, state.edit.start.name),
    text =
        if (state.plannedDays == 0) {
            stringResource(R.string.meal_remove_text)
        } else {
            pluralStringResource(R.plurals.meal_remove_planned, state.plannedDays, state.plannedDays)
        },
    onDismiss = onDismiss,
) {
    StrongButton(
        text = stringResource(R.string.edit_exercise_remove_yes),
        onClick = {
            onDismiss()
            onRemove()
        },
        large = true,
        modifier = Modifier.fillMaxWidth(),
    )
    PlainButton(stringResource(R.string.edit_exercise_remove_no), onDismiss, Modifier.fillMaxWidth())
}
