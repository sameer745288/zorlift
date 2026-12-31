package io.github.sameer745288.zorlift.data.food

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.CookedRice
import io.github.sameer745288.zorlift.data.database.CurdRice
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.Rice
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.database.insertFood
import io.github.sameer745288.zorlift.data.database.insertRecipe
import io.github.sameer745288.zorlift.domain.food.ChosenFood
import io.github.sameer745288.zorlift.domain.food.ChosenRecipe
import io.github.sameer745288.zorlift.domain.food.Kitchen
import io.github.sameer745288.zorlift.domain.food.KitchenFood
import io.github.sameer745288.zorlift.domain.food.KitchenStatus
import io.github.sameer745288.zorlift.domain.food.ListedFood
import io.github.sameer745288.zorlift.domain.food.ShoppingChoice
import io.github.sameer745288.zorlift.domain.food.addServings
import io.github.sameer745288.zorlift.domain.food.putAway
import io.github.sameer745288.zorlift.domain.food.tick
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RoomKitchenRepositoryTest {
    private val db = ZorliftDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    private val repository = RoomKitchenRepository(db)
    private val today = LocalDate.of(2026, 12, 26)
    private val list =
        ShoppingChoice(
            madeAt = Now,
            madeOn = today,
            recipes = listOf(ChosenRecipe(CurdRice.id, halfServings = 4, plannedHalves = 2)),
            foods = listOf(ChosenFood(CookedRice.id, plannedGrams = 100, isWanted = false)),
            items = listOf(ListedFood(Rice.id, isAdded = true, tickedGrams = null)),
        )

    @After
    fun close() = db.close()

    @Test
    fun `everything about the kitchen comes back as it was saved`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            assertEquals(Kitchen(), repository.kitchen.first())
            assertTrue(repository.change { it.copy(list = list) })
            assertEquals(Kitchen(list = list), repository.kitchen.first())

            assertTrue(repository.change { it.putAway(setOf(Rice.id), today) })
            val after = repository.kitchen.first()
            assertEquals(listOf(KitchenFood(Rice.id, KitchenStatus.AT_HOME, today)), after.foods)
            assertEquals(list.copy(items = emptyList()), after.list)
            assertTrue(repository.change { Kitchen() })
            assertEquals(Kitchen(), repository.kitchen.first())
        }

    @Test
    fun `changes at the same time all count`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            repository.change { it.copy(list = list) }
            val jobs =
                List(5) { launch { repository.change { it.addServings(CurdRice.id, 2) } } } +
                    launch { repository.change { it.tick(Rice.id, 200, isTicked = true) } }
            jobs.forEach { it.join() }
            val after = checkNotNull(repository.kitchen.first().list)
            assertEquals(14, after.recipes.single().halfServings)
            assertEquals(200, after.items.single().tickedGrams)
        }

    @Test
    fun `an unknown recipe changes nothing`() =
        runTest {
            db.insertFood()
            db.insertRecipe()
            repository.change { it.copy(list = list) }
            assertFalse(repository.change { it.addServings("gone", 2) })
            assertEquals(Kitchen(list = list), repository.kitchen.first())
        }
}
