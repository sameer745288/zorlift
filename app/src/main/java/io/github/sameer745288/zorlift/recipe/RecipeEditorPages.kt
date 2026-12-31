package io.github.sameer745288.zorlift.recipe

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.SwitchRow
import io.github.sameer745288.zorlift.designsystem.NumberStepper
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallStepper
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StepperLabels
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.Ingredient
import io.github.sameer745288.zorlift.nutrition.AmountEditor
import io.github.sameer745288.zorlift.nutrition.Choice
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.NoMatch
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.SearchField
import io.github.sameer745288.zorlift.nutrition.choices
import io.github.sameer745288.zorlift.nutrition.usualGrams
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.wholeNumber

@Composable
internal fun IngredientPicker(
    state: RecipeEditorState,
    viewModel: RecipeEditorViewModel,
    onBack: () -> Unit,
    onNewFood: (name: String) -> Unit,
) = Column(Modifier.safeDrawingPadding().imePadding()) {
    val field = rememberTextFieldState(state.query)
    val focus = remember { FocusRequester() }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(viewModel::search) }
    Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
        BackButton(onBack)
        PageTitle(stringResource(R.string.recipe_add_ingredient))
        SearchField(
            field = field,
            label = stringResource(R.string.add_food_search),
            example = stringResource(R.string.add_food_search_example),
            modifier = Modifier.padding(top = Spacing.l, bottom = Spacing.m).focusRequester(focus),
        )
    }
    val typed = state.query.trim()
    if (state.foods.isEmpty() && typed.isNotEmpty()) {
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
            // Most of it goes into the pot raw.
            val foods = state.foods.map { Choice.OfFood(it, it.variants.first(), it.variants.first().usualGrams) }
            choices(title = null, "foods", foods) { if (it is Choice.OfFood) viewModel.pick(it.food) }
        }
        QuietButton(
            text = stringResource(R.string.new_food_title),
            onClick = { onNewFood("") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge, vertical = Spacing.m),
        )
    }
}

@Composable
internal fun IngredientAmount(
    state: RecipeEditorState,
    ingredient: IngredientDraft,
    viewModel: RecipeEditorViewModel,
    onBack: () -> Unit,
) {
    val food = state.food ?: return
    val variant = food.variants.find { it.id == ingredient.variantId }
    val isNew =
        state.edit.draft.ingredients
            .none { it.id == ingredient.id }
    val servings = state.recipe.servings
    EditorPage(
        onBack = onBack,
        action = {},
        button = {
            StrongButton(
                text =
                    stringResource(
                        when {
                            variant == null -> R.string.food_needs_form
                            ingredient.grams == 0 -> R.string.food_needs_amount
                            isNew -> R.string.recipe_add_ingredient
                            else -> R.string.done
                        },
                    ),
                onClick = viewModel::done,
                enabled = ingredient.isComplete,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!isNew) RemoveButton(R.string.recipe_remove_ingredient, viewModel)
        },
    ) {
        PageTitle(food.name)
        PageText(pluralStringResource(R.plurals.recipe_for_all, servings, servings))
        AmountEditor(
            food = food,
            variant = variant,
            grams = ingredient.grams,
            nutrition = null,
            onForm = viewModel::choose,
            onGrams = viewModel::changeGrams,
        )
        if (variant == null) return@EditorPage
        if (variant.form == FoodForm.RAW && food.variants.size > 1) {
            Surface(
                shape = RoundedCornerShape(Radius.cardLarge),
                color = ZorliftTheme.colors.card,
                modifier = Modifier.padding(top = Spacing.xxl),
            ) {
                SwitchRow(
                    title = stringResource(R.string.recipe_soak),
                    text = stringResource(R.string.recipe_soak_hint),
                    isOn = ingredient.soaksOvernight,
                    onChange = viewModel::changeSoaking,
                )
            }
        }
        Heading(R.string.recipe_in_one_serving)
        ServingNumbers(variant.nutrition.of(ingredient.grams).parts(1, of = servings))
    }
}

@Composable
internal fun StepEditor(
    state: RecipeEditorState,
    page: RecipeEdit.Page.Step,
    viewModel: RecipeEditorViewModel,
    onBack: () -> Unit,
) {
    val step = page.step
    val steps = state.edit.draft.steps
    val isNew = steps.none { it.id == step.id }
    val count = if (isNew) steps.size + 1 else steps.size
    EditorPage(
        onBack = onBack,
        action = {},
        button = {
            StrongButton(
                text = stringResource(if (step.text.isBlank()) R.string.recipe_step_needs_text else R.string.done),
                onClick = viewModel::done,
                enabled = step.text.isNotBlank(),
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!isNew) RemoveButton(R.string.recipe_remove_step, viewModel)
        },
    ) {
        PageTitle(stringResource(R.string.cook_other_step, page.place + 1))
        TextBox(
            label = stringResource(R.string.recipe_step_question),
            text = step.text,
            onText = { text -> viewModel.changeStep { it.copy(text = text) } },
            mostLetters = 400,
            lines = 3,
            modifier = Modifier.padding(top = 6.dp),
        )
        RowCard(Modifier.padding(top = Spacing.l)) {
            val none = stringResource(R.string.recipe_step_no_timer)
            SmallStepper(
                name = stringResource(R.string.cook_timer),
                text = stringResource(R.string.recipe_step_timer_hint),
                value = step.minutes?.let { stringResource(R.string.recipe_minutes, it) } ?: none,
                decreaseLabel = stringResource(R.string.recipe_less_time),
                increaseLabel = stringResource(R.string.recipe_more_time),
                onDecrease = { viewModel.changeStep { it.copy(minutes = it.minutes.nextMinutes(up = false)) } },
                onIncrease = { viewModel.changeStep { it.copy(minutes = it.minutes.nextMinutes(up = true)) } },
                canDecrease = step.minutes != null,
                canIncrease = (step.minutes ?: 0) < MOST_MINUTES,
                fill = ZorliftTheme.colors.surf,
            )
            if (count > 1) {
                Line()
                SmallStepper(
                    name = stringResource(R.string.recipe_step_place),
                    text = stringResource(R.string.recipe_step_place_hint),
                    value = stringResource(R.string.recipe_step_place_of, page.place + 1, count),
                    decreaseLabel = stringResource(R.string.recipe_step_earlier),
                    increaseLabel = stringResource(R.string.recipe_step_later),
                    onDecrease = { viewModel.moveStep(-1) },
                    onIncrease = { viewModel.moveStep(1) },
                    canDecrease = page.place > 0,
                    canIncrease = page.place < count - 1,
                    fill = ZorliftTheme.colors.surf,
                )
            }
        }
        if (state.recipe.ingredients.isNotEmpty()) Needs(state.recipe.ingredients, step, viewModel)
    }
}

@Composable
private fun Needs(
    ingredients: List<Ingredient>,
    step: StepDraft,
    viewModel: RecipeEditorViewModel,
) {
    Heading(R.string.recipe_step_needs)
    Text(stringResource(R.string.recipe_step_needs_hint), color = ZorliftTheme.colors.mut)
    FlowRow(
        modifier = Modifier.padding(top = Spacing.s, bottom = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        ingredients.forEach { (id, food) ->
            ZorliftChip(
                text = food.name,
                selected = id in step.uses,
                onClick = {
                    viewModel.changeStep { it.copy(uses = if (id in it.uses) it.uses - id else it.uses + id) }
                },
                role = Role.Checkbox,
            )
        }
    }
}

@Composable
internal fun CookedWeight(
    state: RecipeEditorState,
    grams: Int,
    viewModel: RecipeEditorViewModel,
    onBack: () -> Unit,
) = EditorPage(
    onBack = onBack,
    action = {},
    button = {
        StrongButton(
            text = stringResource(if (grams == 0) R.string.food_needs_amount else R.string.done),
            onClick = viewModel::done,
            enabled = grams > 0,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.edit.draft.cookedGrams != null) RemoveButton(R.string.recipe_remove_weight, viewModel)
    },
) {
    PageTitle(stringResource(R.string.recipe_weight))
    PageText(stringResource(R.string.recipe_weight_text))
    NumberStepper(
        value = grams.toString(),
        unit = stringResource(R.string.unit_g),
        labels =
            StepperLabels(
                decrease = stringResource(R.string.food_less),
                increase = stringResource(R.string.food_more),
                type = stringResource(R.string.food_type),
            ),
        onDecrease = { viewModel.changeWeight(grams.nextTen(up = false)) },
        onIncrease = { viewModel.changeWeight(grams.nextTen(up = true)) },
        onTyped = { viewModel.changeWeight(it.toIntOrNull() ?: 0) },
        modifier = Modifier.padding(vertical = Spacing.xxl),
    )
    val serving = state.recipe.copy(cookedGrams = grams).servingGrams
    if (serving != null && serving > 0) {
        ZorliftCard(color = ZorliftTheme.colors.water, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.recipe_weight_serving, wholeNumber(serving)),
                fontWeight = FontWeight.SemiBold,
            )
            Text(stringResource(R.string.recipe_weight_serving_text))
        }
    }
}

@Composable
private fun RemoveButton(
    text: Int,
    viewModel: RecipeEditorViewModel,
) = PlainButton(stringResource(text), viewModel::removeFromRecipe, Modifier.fillMaxWidth())

@Composable
private fun Heading(text: Int) =
    Text(
        text = stringResource(text),
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.xxl, bottom = Spacing.xs).semantics { heading() },
    )

/** Text of more than a name, in a white box below its label. */
@Composable
internal fun TextBox(
    label: String,
    text: String,
    onText: (String) -> Unit,
    mostLetters: Int,
    modifier: Modifier = Modifier,
    /** How high it is before it has more. */
    lines: Int = 1,
) = Column(modifier) {
    val field = rememberTextFieldState(text)
    val latest by rememberUpdatedState(onText)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { latest(it) } }
    // The field says it too.
    Text(label, color = ZorliftTheme.colors.mut, modifier = Modifier.clearAndSetSemantics {})
    BasicTextField(
        state = field,
        inputTransformation = InputTransformation.maxLength(mostLetters),
        textStyle = ZorliftType.sub.copy(color = ZorliftTheme.colors.ink),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = lines),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        cursorBrush = SolidColor(ZorliftTheme.colors.hi),
        decorator = { typed ->
            Box(
                modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = Spacing.xl, vertical = Spacing.l),
                contentAlignment = if (lines > 1) Alignment.TopStart else Alignment.CenterStart,
            ) { typed() }
        },
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .background(ZorliftTheme.colors.card, RoundedCornerShape(Radius.cardLarge))
                .semantics { contentDescription = label },
    )
}

internal const val MOST_MINUTES = 180

/** For a whole pot, where single grams would take forever. */
internal fun Int.nextTen(up: Boolean): Int = if (up) (this / 10 + 1) * 10 else (this - 1).coerceAtLeast(0) / 10 * 10

internal fun Int.nextFive(up: Boolean): Int =
    (if (up) (this / 5 + 1) * 5 else (this - 1) / 5 * 5).coerceIn(5, MOST_MINUTES)

/** Single minutes up to ten, then in fives. Null is no timer. */
internal fun Int?.nextMinutes(up: Boolean): Int? {
    val now = this ?: 0
    val next =
        when {
            up -> if (now < 10) now + 1 else now.nextFive(up = true)
            now <= 10 -> now - 1
            else -> now.nextFive(up = false)
        }
    return next.takeIf { it > 0 }
}
