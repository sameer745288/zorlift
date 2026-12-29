package io.github.sameer745288.zorlift.data.food

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.Meal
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
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomRecipeRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ZorliftDatabase.inMemory(context)
    private val clock = Clock.fixed(Now, ZoneOffset.UTC)
    private val foods = RoomFoodRepository(context, db, clock)
    private val recipes = RoomRecipeRepository(context, db, clock, foods)

    @After
    fun close() = db.close()

    @Test
    fun `an own version comes first and leaves the one of the app alone`() =
        runTest {
            val soya = recipes.all.first().single { it.id == "soya-chunk-curry" }
            val own = soya.copyAs("own")
            assertTrue(recipes.save(own))
            assertEquals(listOf(own), recipes.all.first().filter { it.isOwn })
            assertEquals(own, recipes.all.first().first())
            assertTrue(soya in recipes.all.first())

            val shorter = own.copy(name = "Curry", ingredients = own.ingredients.drop(1), steps = own.steps.take(1))
            assertTrue(recipes.save(shorter))
            assertEquals(shorter, recipes.all.first().first())
        }

    @Test
    fun `what cannot be saved changes nothing`() =
        runTest {
            val soya = recipes.all.first().single { it.id == "soya-chunk-curry" }
            assertFalse("One of the app", recipes.save(soya.copy(name = "Mine")))
            assertFalse("One of the app", recipes.remove(soya.id))

            val own = soya.copyAs("own")
            assertTrue(recipes.save(own))
            val first = own.ingredients.first()
            val unknown = first.copy(variant = first.variant.copy(id = "no such food"))
            assertFalse(recipes.save(own.copy(name = "Broken", ingredients = listOf(unknown))))
            assertEquals(own, recipes.all.first().first())
        }

    @Test
    fun `a removed recipe leaves the list, but not the day it was eaten`() =
        runTest {
            val own =
                recipes.all
                    .first()
                    .first()
                    .copyAs("own")
            assertTrue(recipes.save(own))
            val diary = RoomFoodDiaryRepository(db, clock)
            val today = LocalDate.ofInstant(Now, ZoneOffset.UTC)
            val entry = FoodEntry("1", today, Now, Meal.DINNER, own.name, Eaten.OfRecipe("own", 2), own.serving)
            assertTrue(diary.save(listOf(entry)))

            assertTrue(recipes.remove("own"))
            assertFalse(recipes.remove("no such recipe"))
            assertFalse(recipes.all.first().any { it.isOwn })
            assertEquals(listOf(entry), diary.since(today).first())
        }

    private fun Recipe.copyAs(id: String): Recipe {
        fun own(ingredientId: String) = "$id $ingredientId"
        return copy(
            id = id,
            cookedGrams = 460,
            isOwn = true,
            copiedFromId = this.id,
            ingredients = ingredients.map { it.copy(id = own(it.id)) },
            steps = steps.map { step -> step.copy(uses = step.uses.map(::own)) },
        )
    }
}
