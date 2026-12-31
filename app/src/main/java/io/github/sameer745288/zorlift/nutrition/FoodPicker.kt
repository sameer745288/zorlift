package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing

data class FoodSearch(
    val query: String,
    val filter: AddFoodFilter,
    val content: AddFoodContent.Ready,
)

/** Finds a food, and a recipe if there are any to choose from, for something else than the diary. */
@Composable
internal fun FoodPicker(
    title: String,
    search: FoodSearch,
    onSearch: (String) -> Unit,
    onFilter: (AddFoodFilter) -> Unit,
    onPick: (Choice) -> Unit,
    onNewFood: (name: String) -> Unit,
    onBack: () -> Unit,
    saveFailed: Boolean = false,
) = Column(Modifier.safeDrawingPadding().imePadding()) {
    val field = rememberTextFieldState(search.query)
    val focus = remember { FocusRequester() }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(onSearch) }
    Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
        BackButton(onBack)
        PageTitle(title)
        SearchField(
            field = field,
            label = stringResource(R.string.add_food_search),
            example = stringResource(R.string.add_food_search_example),
            modifier = Modifier.padding(top = Spacing.l, bottom = Spacing.m).focusRequester(focus),
        )
        if (saveFailed) SaveFailed()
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
            foodLists(search.content, search.filter, typed.isNotEmpty(), onFilter, onPick)
        }
        QuietButton(
            text = stringResource(R.string.new_food_title),
            onClick = { onNewFood("") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge, vertical = Spacing.m),
        )
    }
}
