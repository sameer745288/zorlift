package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.CardButton
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftMenu
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.Meal

@Composable
fun AddFoodScreen(
    onBack: () -> Unit,
    onFood: (id: String, meal: Meal) -> Unit,
    onNewFood: (name: String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddFoodViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    val field = rememberTextFieldState(state.query)
    val focus = remember { FocusRequester() }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(viewModel::search) }
    Surface(modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
                BackButton(onBack)
                Title(state.meal, viewModel::choose)
                SearchField(field, Modifier.padding(top = Spacing.l, bottom = Spacing.m).focusRequester(focus))
            }
            val content = state.content
            val typed = state.query.trim()
            if (content is AddFoodContent.Ready && content.foods.isEmpty() && typed.isNotEmpty()) {
                NoMatch(
                    typed = typed,
                    onCreate = { onNewFood(typed) },
                    onSearchAgain = {
                        field.clearText()
                        focus.requestFocus()
                    },
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = Spacing.screenEdge),
                ) { content(state, viewModel) { onFood(it.food.id, state.meal) } }
                QuietButton(
                    text = stringResource(R.string.new_food_title),
                    onClick = { onNewFood("") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge, vertical = Spacing.m),
                )
            }
        }
    }
}

private fun LazyListScope.content(
    state: AddFoodState,
    viewModel: AddFoodViewModel,
    onFood: (FoodChoice) -> Unit,
) {
    when (val content = state.content) {
        AddFoodContent.Loading -> {}

        AddFoodContent.Failed -> {
            item(key = "failed") {
                ZorliftCard(color = ZorliftTheme.colors.food, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.add_food_failed), Modifier.padding(bottom = Spacing.l))
                    CardButton(stringResource(R.string.try_again), viewModel::tryAgain)
                }
            }
        }

        is AddFoodContent.Ready -> {
            if (content.hasOwn) {
                item(key = "filter") { Filter(state.onlyOwn, viewModel::showOnlyOwn) }
            }
            content.yesterday?.let {
                item(key = "yesterday") { Yesterday(it, state, viewModel::copyYesterday) }
            }
            val isSearching = state.query.isNotBlank()
            if (content.usual.isNotEmpty()) {
                foods(R.string.add_food_often, "often", content.usual, onFood)
            }
            foods(R.string.add_food_all.takeIf { !isSearching }, "all", content.foods, onFood)
        }
    }
}

private fun LazyListScope.foods(
    title: Int?,
    key: String,
    foods: List<FoodChoice>,
    onFood: (FoodChoice) -> Unit,
) {
    if (title != null) {
        item(key = "$key title") {
            Text(
                text = stringResource(title),
                style = ZorliftType.section,
                modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.s).semantics { heading() },
            )
        }
    }
    itemsIndexed(foods, key = { _, it -> "$key ${it.variant.id}" }) { index, choice ->
        val top = CornerSize(if (index == 0) Radius.cardLarge else 0.dp)
        val bottom = CornerSize(if (index == foods.lastIndex) Radius.cardLarge else 0.dp)
        Column(
            Modifier
                .background(ZorliftTheme.colors.card, RoundedCornerShape(top, top, bottom, bottom))
                .clip(RoundedCornerShape(top, top, bottom, bottom)),
        ) {
            FoodRow(choice, onClick = { onFood(choice) })
            if (index < foods.lastIndex) Box(Modifier.padding(horizontal = Spacing.xl)) { Line() }
        }
    }
}

@Composable
private fun FoodRow(
    choice: FoodChoice,
    onClick: () -> Unit,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = Spacing.xl, vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    DietMark(choice.food.diet)
    Column(Modifier.weight(1f)) {
        Text(choice.food.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        val amount = amountText(choice.grams, choice.variant.portions)
        val form =
            choice.variant.form.label
                ?.let { stringResource(it).lowercase() }
        val kcal =
            kcalText(
                choice.variant.nutrition
                    .of(choice.grams)
                    .kcalTenths,
            )
        Text(
            text =
                if (form == null) {
                    stringResource(R.string.add_food_amount, amount, kcal)
                } else {
                    stringResource(R.string.add_food_amount_and_form, amount, form, kcal)
                },
            color = ZorliftTheme.colors.mut,
        )
    }
    Icon(painterResource(R.drawable.ic_plus), contentDescription = null, tint = ZorliftTheme.colors.hi)
}

/** Says which meal it is for. The clock only guesses it, so a tap changes it. */
@Composable
private fun Title(
    meal: Meal,
    onChoose: (Meal) -> Unit,
) = Box {
    var isOpen by remember { mutableStateOf(false) }
    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(Radius.card))
                .clickable(onClickLabel = stringResource(R.string.add_food_other_meal)) { isOpen = true }
                .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.add_food_title, stringResource(meal.label).lowercase()),
            style = ZorliftType.title,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        )
        Icon(
            painter = painterResource(R.drawable.ic_forward),
            contentDescription = null,
            tint = ZorliftTheme.colors.mut,
            modifier = Modifier.rotate(90f),
        )
    }
    ZorliftMenu(isOpen, onDismiss = { isOpen = false }) {
        Meal.entries.forEach {
            DropdownMenuItem(
                text = { Text(stringResource(it.label), style = ZorliftType.sub) },
                onClick = {
                    isOpen = false
                    onChoose(it)
                },
            )
        }
    }
}

@Composable
private fun SearchField(
    field: TextFieldState,
    modifier: Modifier,
) {
    val label = stringResource(R.string.add_food_search)
    BasicTextField(
        state = field,
        textStyle = ZorliftType.sub.copy(color = ZorliftTheme.colors.ink),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        cursorBrush = SolidColor(ZorliftTheme.colors.hi),
        decorator = { typed ->
            Row(
                modifier = Modifier.heightIn(min = 54.dp).padding(horizontal = 18.dp, vertical = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = ZorliftTheme.colors.mut,
                    modifier = Modifier.size(22.dp),
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (field.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.add_food_search_example),
                            style = ZorliftType.sub,
                            color = ZorliftTheme.colors.mut,
                        )
                    }
                    typed()
                }
            }
        },
        modifier =
            modifier
                .fillMaxWidth()
                .background(ZorliftTheme.colors.card, CircleShape)
                .semantics { contentDescription = label },
    )
}

@Composable
private fun Filter(
    onlyOwn: Boolean,
    onChoose: (onlyOwn: Boolean) -> Unit,
) = Row(
    modifier = Modifier.selectableGroup().horizontalScroll(rememberScrollState()).padding(bottom = Spacing.m),
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    ZorliftChip(stringResource(R.string.add_food_recent), selected = !onlyOwn, onClick = { onChoose(false) })
    ZorliftChip(stringResource(R.string.add_food_own), selected = onlyOwn, onClick = { onChoose(true) })
}

@Composable
private fun Yesterday(
    yesterday: YesterdaysMeal,
    state: AddFoodState,
    onCopy: () -> Unit,
) = ZorliftCard(color = ZorliftTheme.colors.food, modifier = Modifier.fillMaxWidth()) {
    val words: @Composable (Modifier) -> Unit = {
        Column(it) {
            Text(
                text = stringResource(R.string.add_food_yesterday, stringResource(state.meal.label).lowercase()),
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(
                    R.string.add_food_amount,
                    yesterday.entries
                        .map { entry -> entry.name }
                        .distinct()
                        .joinToString(),
                    kcalText(yesterday.total.nutrition.kcalTenths),
                ),
            )
        }
    }
    if (LocalDensity.current.fontScale > 1.3f) {
        words(Modifier.padding(bottom = Spacing.m))
        CardButton(stringResource(R.string.add_food_copy), onCopy)
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            words(Modifier.weight(1f))
            CardButton(stringResource(R.string.add_food_copy), onCopy)
        }
    }
    if (state.copyFailed) {
        Text(
            text = stringResource(R.string.past_not_saved),
            modifier = Modifier.padding(top = Spacing.m).semantics { liveRegion = LiveRegionMode.Assertive },
        )
    }
}

@Composable
private fun NoMatch(
    typed: String,
    onCreate: () -> Unit,
    onSearchAgain: () -> Unit,
) = Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.screenEdge),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(120.dp).background(ZorliftTheme.colors.food, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.size(62.dp))
        }
        Text(
            text = stringResource(R.string.add_food_no_match, typed),
            style = ZorliftType.heading,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.padding(top = 26.dp).semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Text(
            text = stringResource(R.string.add_food_no_match_text),
            style = ZorliftType.sub,
            color = ZorliftTheme.colors.mut,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = Spacing.s),
        )
    }
    StrongButton(stringResource(R.string.add_food_create, typed), onCreate, Modifier.fillMaxWidth())
    PlainButton(stringResource(R.string.add_food_search_again), onSearchAgain, Modifier.fillMaxWidth())
}
