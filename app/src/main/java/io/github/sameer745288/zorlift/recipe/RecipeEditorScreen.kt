package io.github.sameer745288.zorlift.recipe

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.NameBox
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuestionSheet
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallStepper
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.asButton
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Ingredient
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.diet
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.SaveFailed
import io.github.sameer745288.zorlift.nutrition.kcalText
import io.github.sameer745288.zorlift.nutrition.label
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.routine.Question
import io.github.sameer745288.zorlift.wholeNumber

/** Makes a recipe or changes one. Its pages belong together, because nothing is saved before the end. */
@Composable
fun RecipeEditorScreen(
    /** Null makes a new one, and a recipe of the app an own version of it. */
    recipeId: String?,
    onClose: () -> Unit,
    onSaved: (id: String) -> Unit,
    onRemoved: () -> Unit,
    onNewFood: (name: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecipeEditorViewModel =
        hiltViewModel<RecipeEditorViewModel, RecipeEditorViewModel.Factory>(
            creationCallback = { it.create(recipeId) },
        ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val end by viewModel.end.collectAsStateWithLifecycle()
    LaunchedEffect(end) {
        when (val now = end) {
            is RecipeEditorEnd.Saved -> {
                onSaved(now.id)
            }

            RecipeEditorEnd.Removed -> {
                onRemoved()
            }

            RecipeEditorEnd.Gone -> {
                onClose()
            }

            null -> {}
        }
    }
    var asksToLeave by rememberSaveable { mutableStateOf(false) }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val page = current.edit.page
        val isStart = page == RecipeEdit.Page.Overview || page == RecipeEdit.Page.Details(isFirst = true)
        val back = {
            when {
                !isStart -> viewModel.back()
                current.edit.isChanged -> asksToLeave = true
                else -> onClose()
            }
        }
        BackHandler(enabled = !isStart || current.edit.isChanged, onBack = back)
        when (page) {
            RecipeEdit.Page.Overview -> Overview(current, viewModel, back)
            is RecipeEdit.Page.Details -> Details(current, page, viewModel, back)
            RecipeEdit.Page.Picker -> IngredientPicker(current, viewModel, back, onNewFood)
            is RecipeEdit.Page.Amount -> IngredientAmount(current, page.ingredient, viewModel, back)
            is RecipeEdit.Page.Step -> StepEditor(current, page, viewModel, back)
            is RecipeEdit.Page.Weight -> CookedWeight(current, page.grams, viewModel, back)
        }
        if (asksToLeave) LeaveQuestion(current, viewModel, onLeave = onClose, onDismiss = { asksToLeave = false })
    }
}

@Composable
private fun LeaveQuestion(
    state: RecipeEditorState,
    viewModel: RecipeEditorViewModel,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val canSave = state.missing == null
    Question(
        title = stringResource(if (canSave) R.string.routine_leave_title else R.string.routine_leave_unfinished),
        confirm = stringResource(if (canSave) R.string.recipe_save else R.string.routine_keep_editing),
        onConfirm = { if (canSave) viewModel.save() },
        other = stringResource(R.string.routine_leave),
        onOther = onLeave,
        onDismiss = onDismiss,
    )
}

@Composable
private fun Overview(
    state: RecipeEditorState,
    viewModel: RecipeEditorViewModel,
    onBack: () -> Unit,
) = EditorPage(
    onBack = onBack,
    action = { PlainButton(stringResource(R.string.recipe_details), viewModel::openDetails) },
    button = {
        if (state.saveFailed) SaveFailed()
        MainButton(
            text = stringResource(state.missing ?: R.string.recipe_save),
            onClick = viewModel::save,
            enabled = state.missing == null,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
    },
) {
    val recipe = state.recipe
    PageTitle(recipe.name.ifEmpty { stringResource(R.string.recipe_new) })
    PageText(pluralStringResource(R.plurals.recipe_makes, recipe.servings, recipe.servings))
    val showsSteps = state.edit.showsSteps
    Row(
        modifier = Modifier.selectableGroup().padding(top = Spacing.l, bottom = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        ZorliftChip(stringResource(R.string.recipe_ingredients), !showsSteps, { viewModel.showSteps(false) })
        ZorliftChip(stringResource(R.string.recipe_steps), showsSteps, { viewModel.showSteps(true) })
    }
    if (showsSteps) Steps(state, viewModel) else Ingredients(state, viewModel)
}

@Composable
private fun Ingredients(
    state: RecipeEditorState,
    viewModel: RecipeEditorViewModel,
) {
    val recipe = state.recipe
    if (recipe.ingredients.isNotEmpty()) {
        RowCard {
            recipe.ingredients.forEachIndexed { index, ingredient ->
                if (index > 0) Line()
                OpenRow(onClick = { viewModel.openIngredient(ingredient.id) }) {
                    val kcal =
                        kcalText(
                            ingredient.variant.nutrition
                                .of(ingredient.grams)
                                .kcalTenths,
                        )
                    NameAndAmount(
                        name = ingredient.food.name,
                        amount = stringResource(R.string.add_food_amount, weightText(ingredient), kcal),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    QuietButton(
        text = stringResource(R.string.recipe_add_ingredient),
        onClick = viewModel::openPicker,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.s),
    )
    if (recipe.ingredients.isEmpty()) return
    PotWeight(recipe.cookedGrams, viewModel::openWeight)
    OneServing(recipe, state.paise, Modifier.padding(top = Spacing.xxl, bottom = Spacing.l))
}

/** For example "150 g raw". Only says raw when the food also exists cooked. */
@Composable
private fun weightText(ingredient: Ingredient): String {
    val weight = stringResource(R.string.grams, wholeNumber(ingredient.grams))
    val form =
        ingredient.variant.form.label
            ?.takeIf { ingredient.food.variants.size > 1 } ?: return weight
    return stringResource(R.string.food_amount_and_form, weight, stringResource(form).lowercase())
}

@Composable
private fun PotWeight(
    grams: Int?,
    onClick: () -> Unit,
) = Surface(
    onClick = onClick,
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.water,
    modifier = Modifier.fillMaxWidth().asButton(),
) {
    Row(
        modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.recipe_weight), fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.recipe_weight_hint))
        }
        if (grams == null) {
            Text(stringResource(R.string.recipe_weight_add), style = ZorliftType.section)
        } else {
            Text(stringResource(R.string.grams, wholeNumber(grams)), style = ZorliftType.heading)
        }
    }
}

@Composable
private fun Steps(
    state: RecipeEditorState,
    viewModel: RecipeEditorViewModel,
) {
    val steps = state.edit.draft.steps
    if (steps.isNotEmpty()) {
        RowCard {
            steps.forEachIndexed { index, step ->
                if (index > 0) Line()
                OpenRow(onClick = { viewModel.openStep(step.id) }, Modifier.padding(vertical = Spacing.s)) {
                    StepNumber(index + 1)
                    Column(Modifier.weight(1f)) {
                        Text(step.text)
                        step.minutes?.let {
                            Text(stringResource(R.string.recipe_minutes, it), color = ZorliftTheme.colors.mut)
                        }
                    }
                }
            }
        }
    }
    QuietButton(
        text = stringResource(R.string.recipe_add_step),
        onClick = { viewModel.openStep(null) },
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.s),
    )
    Text(
        text = stringResource(R.string.recipe_steps_hint),
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** A row that opens a page of its own. */
@Composable
private fun OpenRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .then(modifier),
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    verticalAlignment = Alignment.CenterVertically,
) {
    content()
    Icon(
        painter = painterResource(R.drawable.ic_forward),
        contentDescription = null,
        tint = ZorliftTheme.colors.mut,
        modifier = Modifier.size(20.dp),
    )
}

@Composable
private fun Details(
    state: RecipeEditorState,
    page: RecipeEdit.Page.Details,
    viewModel: RecipeEditorViewModel,
    onBack: () -> Unit,
) {
    var asksToRemove by rememberSaveable { mutableStateOf(false) }
    val draft = state.edit.draft
    EditorPage(
        onBack = onBack,
        action = {},
        button = {
            if (state.saveFailed) SaveFailed()
            val name = if (page.isFirst) R.string.recipe_add_ingredients else R.string.done
            StrongButton(
                text = stringResource(if (draft.name.isBlank()) R.string.routine_needs_name else name),
                onClick = viewModel::done,
                enabled = draft.name.isNotBlank(),
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.edit.isInList) {
                PlainButton(
                    text = stringResource(R.string.recipe_remove),
                    onClick = { asksToRemove = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        PageTitle(stringResource(if (page.isFirst) R.string.recipe_new else R.string.recipe_details))
        if (page.isFirst) PageText(stringResource(R.string.recipe_new_text))
        Spacer(Modifier.height(Spacing.xl))
        NameBox(stringResource(R.string.new_food_name), draft.name, viewModel::rename)
        DietChips(chosen = draft.diet, atLeast = state.recipe.ingredients.diet) { diet ->
            viewModel.change { it.copy(diet = diet) }
        }
        HowMuch(draft, viewModel)
        Text(
            text = stringResource(R.string.recipe_good_for),
            style = ZorliftType.section,
            modifier = Modifier.padding(top = Spacing.xxl, bottom = Spacing.s).semantics { heading() },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            listOf(Meal.BREAKFAST, Meal.LUNCH, Meal.DINNER, Meal.SNACK).forEach {
                ZorliftChip(
                    text = stringResource(it.label),
                    selected = it in draft.goodFor,
                    onClick = { viewModel.changeGoodFor(it) },
                    role = Role.Checkbox,
                )
            }
        }
        TextBox(
            label = stringResource(R.string.recipe_spices),
            text = draft.toTaste,
            onText = { text -> viewModel.change { it.copy(toTaste = text) } },
            mostLetters = 120,
            modifier = Modifier.padding(top = Spacing.xxl),
        )
        Text(
            text = stringResource(R.string.recipe_spices_hint),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.xs),
        )
    }
    if (asksToRemove) {
        RemoveQuestion(state.recipe.name, viewModel::removeRecipe, onDismiss = { asksToRemove = false })
    }
}

/** What is in the recipe decides which marks are possible. */
@Composable
private fun DietChips(
    chosen: Diet?,
    /** Null without ingredients. */
    atLeast: Diet?,
    onChoose: (Diet) -> Unit,
) {
    FlowRow(
        modifier = Modifier.selectableGroup().padding(top = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Diet.entries.forEach {
            ZorliftChip(
                text = stringResource(it.label),
                selected = it == listOfNotNull(chosen, atLeast).maxOrNull(),
                onClick = { onChoose(it) },
                enabled = atLeast == null || it >= atLeast,
            )
        }
    }
    if (atLeast != null && atLeast > Diet.VEG) {
        Text(
            text = stringResource(R.string.recipe_diet_follows),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

@Composable
private fun HowMuch(
    draft: RecipeDraft,
    viewModel: RecipeEditorViewModel,
) = RowCard(Modifier.padding(top = Spacing.l)) {
    SmallStepper(
        name = stringResource(R.string.servings),
        text = stringResource(R.string.recipe_servings_hint),
        value = draft.servings.toString(),
        decreaseLabel = stringResource(R.string.recipe_fewer_servings),
        increaseLabel = stringResource(R.string.recipe_more_servings),
        onDecrease = { viewModel.change { it.copy(servings = (it.servings - 1).coerceIn(Recipe.Servings)) } },
        onIncrease = { viewModel.change { it.copy(servings = (it.servings + 1).coerceIn(Recipe.Servings)) } },
        canDecrease = draft.servings > Recipe.Servings.first,
        canIncrease = draft.servings < Recipe.Servings.last,
        fill = ZorliftTheme.colors.surf,
    )
    Line()
    SmallStepper(
        name = stringResource(R.string.recipe_time),
        text = stringResource(R.string.recipe_time_hint),
        value = draft.minutes.toString(),
        decreaseLabel = stringResource(R.string.recipe_less_time),
        increaseLabel = stringResource(R.string.recipe_more_time),
        onDecrease = { viewModel.change { it.copy(minutes = it.minutes.nextFive(up = false)) } },
        onIncrease = { viewModel.change { it.copy(minutes = it.minutes.nextFive(up = true)) } },
        canDecrease = draft.minutes > 5,
        canIncrease = draft.minutes < MOST_MINUTES,
        fill = ZorliftTheme.colors.surf,
    )
}

@Composable
private fun RemoveQuestion(
    name: String,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) = QuestionSheet(
    title = stringResource(R.string.edit_exercise_remove_question, name),
    text = stringResource(R.string.recipe_remove_text),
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
