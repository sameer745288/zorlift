package io.github.sameer745288.zorlift.data.catalogue

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.food.RoomFoodRepository
import io.github.sameer745288.zorlift.data.food.RoomRecipeRepository
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Recipe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RecipeCatalogueTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ZorliftDatabase.inMemory(context)
    private val file = context.assets.open("recipes.json").use { it.readBytes().decodeToString() }
    private val later = Now.plusSeconds(60)

    @After
    fun close() = db.close()

    @Test
    fun `the list shows every recipe with its ingredients and steps`() =
        runTest {
            val recipes = repository().all.first()
            assertEquals(10, recipes.size)
            val curry = recipes.first { it.id == "soya-chunk-curry" }
            assertEquals(
                listOf("Soya chunks" to 100, "Onion" to 100, "Tomato" to 100, "Sunflower oil" to 15),
                curry.ingredients.map { it.food.name to it.grams },
            )
            assertEquals(listOf(8, null, 6, 5, 6), curry.steps.map { it.minutes })
            assertEquals(listOf("Onion", "Sunflower oil"), curry.namesIn(step = 2))
            assertEquals(listOf("Rajma rice"), recipes.filter { it.soaksOvernight }.map { it.name })
        }

    @Test
    fun `every recipe can be cooked and counted`() =
        runTest {
            repository().all.first().forEach { recipe ->
                val ids = recipe.ingredients.map { it.id }
                val used = recipe.steps.flatMap { it.uses }
                assertEquals("${recipe.id} uses each ingredient in a step", ids.toSet(), used.toSet())
                assertEquals("${recipe.id} has no ingredient twice", ids.size, ids.toSet().size)
                assertTrue(recipe.id, recipe.goodFor.isNotEmpty() && recipe.servings in Recipe.Servings)
                // Two steps can go on at the same time, such as the rice and the beans.
                assertTrue(recipe.id, recipe.steps.all { (it.minutes ?: 1) in 1..recipe.minutes })
                assertTrue("${recipe.id} is ${recipe.diet}", recipe.ingredients.all { it.food.diet <= recipe.diet })
                val serving = recipe.serving
                assertTrue(
                    recipe.id,
                    listOf(
                        serving.proteinMilligrams,
                        serving.carbsMilligrams,
                        serving.fatMilligrams,
                    ).none { it == null },
                )
                assertTrue("${recipe.id} is a meal or a snack", checkNotNull(serving.kcalTenths) in 1_500..7_000)
            }
            assertTrue("The order says what contains what", Diet.VEG < Diet.EGG && Diet.EGG < Diet.NON_VEG)
        }

    @Test
    fun `an update without changes writes nothing`() =
        runTest {
            repository(at = Now).all.first()
            repository(at = later).all.first()
            assertTrue(db.recipes().builtIn().all { it.updatedAt == Now })
        }

    @Test
    fun `an update corrects a recipe and keeps what the user saved`() =
        runTest {
            val before = repository(text = file.replace("Paneer bhurji", "Paneer").replace("rubbery", "hard"))
            assertEquals(
                "Paneer",
                before.all
                    .first()
                    .first()
                    .name,
            )
            assertTrue(before.changeSaved("paneer-bhurji", isSaved = true))
            assertFalse(before.changeSaved("no such recipe", isSaved = true))

            val paneer = repository(at = later).all.first().first()
            assertEquals("Paneer bhurji" to true, paneer.name to paneer.isSaved)
            assertTrue(
                paneer.steps
                    .last()
                    .text
                    .endsWith("rubbery."),
            )
        }

    private fun Recipe.namesIn(step: Int) = ingredients.filter { it.id in steps[step].uses }.map { it.food.name }

    private fun repository(
        at: Instant = Now,
        text: String = file,
    ): RoomRecipeRepository {
        val clock = Clock.fixed(at, ZoneOffset.UTC)
        return RoomRecipeRepository(
            db,
            clock,
            RoomFoodRepository(context, db, clock),
            RecipeImporter(db, clock) { text },
        )
    }
}
