package io.github.sameer745288.zorlift.shopping

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.nutrition.Choice
import io.github.sameer745288.zorlift.nutrition.FoodPicker

@Composable
fun FindFoodScreen(
    purpose: FindFoodFor,
    onNewFood: (name: String) -> Unit,
    onPrice: (foodId: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FindFoodViewModel =
        hiltViewModel<FindFoodViewModel, FindFoodViewModel.Factory>(creationCallback = { it.create(purpose) }),
) {
    val search by viewModel.search.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    val isDone by viewModel.isDone.collectAsStateWithLifecycle()
    val priceOf by viewModel.priceOf.collectAsStateWithLifecycle()
    LaunchedEffect(isDone) { if (isDone) onBack() }
    LaunchedEffect(priceOf) { priceOf?.let(onPrice) }
    Surface(modifier.fillMaxSize()) {
        FoodPicker(
            title = stringResource(R.string.shopping_add_food),
            search = search ?: return@Surface,
            onSearch = viewModel::search,
            onFilter = viewModel::choose,
            onPick = { if (it is Choice.OfFood) viewModel.pick(it.food) },
            onNewFood = onNewFood,
            onBack = onBack,
            saveFailed = saveFailed,
        )
    }
}
