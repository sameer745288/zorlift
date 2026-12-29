package io.github.sameer745288.zorlift.recipe

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.designsystem.R as DesignR

/** A plate seen from above. The name of the recipe is always next to it. */
@Composable
internal fun DishPicture(
    recipe: Recipe,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val drawing = recipe.drawing
    if (drawing != null) {
        Image(painterResource(drawing), contentDescription = null, modifier = modifier.size(size))
    } else {
        // An empty plate. It stays white in the dark, like the drawn ones.
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Box(Modifier.size(size * 0.94f).background(Color.White, CircleShape))
            Box(Modifier.size(size * 0.82f).background(Color(0xFFDDE5DE), CircleShape))
            Box(Modifier.size(size * 0.3f)) {
                Icon(
                    painter = painterResource(DesignR.drawable.ic_tab_nutrition),
                    contentDescription = null,
                    tint = Color(0xFF55685C),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** The colour behind the plate. */
internal val Recipe.ground: Color
    @Composable get() =
        with(ZorliftTheme.colors) {
            when (startedAs) {
                "besan-chilla-and-curd", "rajma-rice" -> acc
                "soya-chunk-curry", "dal-tadka", "chicken-curry", "peanut-banana-oats" -> water
                "paneer-bhurji", "egg-bhurji", "curd-rice", "moong-sprout-chaat" -> food
                else -> water
            }
        }

/** The user's copy looks like the recipe of the app. */
private val Recipe.startedAs: String get() = copiedFromId ?: id

@get:DrawableRes
private val Recipe.drawing: Int?
    get() =
        when (startedAs) {
            "besan-chilla-and-curd" -> R.drawable.dish_besan_chilla_and_curd
            "chicken-curry" -> R.drawable.dish_chicken_curry
            "curd-rice" -> R.drawable.dish_curd_rice
            "dal-tadka" -> R.drawable.dish_dal_tadka
            "egg-bhurji" -> R.drawable.dish_egg_bhurji
            "moong-sprout-chaat" -> R.drawable.dish_moong_sprout_chaat
            "paneer-bhurji" -> R.drawable.dish_paneer_bhurji
            "peanut-banana-oats" -> R.drawable.dish_peanut_banana_oats
            "rajma-rice" -> R.drawable.dish_rajma_rice
            "soya-chunk-curry" -> R.drawable.dish_soya_chunk_curry
            else -> null
        }
