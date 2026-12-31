package io.github.sameer745288.zorlift.data.catalogue

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.RiceForLunch
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.database.insertFood
import io.github.sameer745288.zorlift.data.food.RoomFoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodPortion
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.domain.food.SoldBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class FoodCatalogueTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ZorliftDatabase.inMemory(context)
    private val file = context.assets.open("foods.json").use { it.readBytes().decodeToString() }
    private val catalogue = Json.decodeFromString<FoodCatalogue>(file)
    private val later = Now.plusSeconds(60)

    @After
    fun close() = db.close()

    @Test
    fun `the list shows the whole catalogue in its order`() =
        runTest {
            val foods = repository().all.first()
            assertEquals(catalogue.foods.map { it.id }, foods.map { it.id })
            val rice = foods.first()
            assertEquals(listOf(FoodForm.RAW, FoodForm.COOKED), rice.variants.map { it.form })
            val cooked = rice.variants.last()
            assertEquals(Nutrition(1_300, 2_690, 28_170, 280), cooked.nutrition)
            assertEquals(FoodPortion("katori", "katori", 100), cooked.portions.first())
        }

    @Test
    fun `every food can be true`() {
        val variants = catalogue.foods.flatMap { food -> food.variants.map { food.id to it } }
        assertEquals(catalogue.foods.size, catalogue.foods.distinctBy { it.id }.size)
        assertEquals(variants.size, variants.distinctBy { (id, it) -> id to it.form }.size)
        assertTrue(catalogue.foods.all { it.variants.isNotEmpty() })
        val impossible =
            variants.filter { (_, it) ->
                val parts = listOfNotNull(it.proteinMg, it.carbsMg, it.fatMg)
                parts.any { mg -> mg < 0 } || parts.sum() > 105_000 || (it.kcalTenths ?: 0) !in 0..9_020 ||
                    it.portions.any { portion -> portion.grams <= 0 }
            }
        assertEquals(emptyList<Any>(), impossible)
    }

    @Test
    fun `what is made at home says what to buy for it`() =
        runTest {
            val foods = repository().all.first()
            val made = foods.filter { it.madeFromId != null }.associate { it.id to it.madeFromId }
            assertEquals(
                mapOf(
                    "roti" to "atta",
                    "paratha" to "atta",
                    "puri" to "atta",
                    "dal" to "toor-dal",
                    "rajma-curry" to "rajma",
                    "chole" to "chickpeas",
                    "fried-egg" to "egg",
                    "omelette" to "egg",
                    "scrambled-egg" to "egg",
                ),
                made,
            )
            val bought = foods.filter { it.id in made.values }
            assertEquals("Each is in the list", made.values.toSet().size, bought.size)
            assertTrue(
                "Its energy says how much",
                bought.all { food ->
                    food.madeFromId == null &&
                        food.variants.any { it.form != FoodForm.COOKED && it.nutrition.kcalTenths != null }
                },
            )
        }

    @Test
    fun `milk is sold by the litre, and eggs by the piece`() =
        runTest {
            val foods = repository().all.first()
            val soldBy = foods.associate { it.id to it.soldBy }
            assertEquals(SoldBy(SaleUnit.LITRE, grams = 1_031), soldBy["cow-milk"])
            assertEquals(SoldBy(SaleUnit.LITRE, grams = 921), soldBy["sunflower-oil"])
            assertEquals(SoldBy(SaleUnit.PORTION, grams = 50), soldBy["egg"])
            assertNull("By its weight", soldBy["rice"])

            val pieces = foods.filter { it.soldBy?.unit == SaleUnit.PORTION }
            assertEquals(
                "One piece is one portion of what is bought",
                pieces.associate { it.id to it.soldBy?.grams },
                pieces.associate {
                    it.id to
                        it.variants
                            .first()
                            .portions
                            .first()
                            .grams
                },
            )
            assertTrue(foods.filter { it.madeFromId != null }.all { it.soldBy == null })
        }

    @Test
    fun `an update without changes writes nothing`() =
        runTest {
            repository(at = Now).all.first()
            repository(at = later).all.first()
            assertTrue(db.food().builtIn().all { it.updatedAt == Now })
        }

    @Test
    fun `an update corrects a food and leaves old days alone`() =
        runTest {
            db.insertFood()
            val rice = repository(at = later).all.first().first { it.id == "rice" }
            assertEquals(
                280,
                rice.variants
                    .last()
                    .nutrition.fatMilligrams,
            )
            assertEquals(
                later,
                db
                    .food()
                    .builtIn()
                    .first { it.id == "rice" }
                    .updatedAt,
            )
            assertEquals(listOf(RiceForLunch), db.food().entriesSince(RiceForLunch.localDate))
        }

    @Test
    fun `a food that left the catalogue is no longer offered`() =
        runTest {
            db.insertFood()
            val withoutRice = Json.encodeToString(FoodCatalogue(catalogue.foods.filter { it.id != "rice" }))
            val foods = repository(at = later, withoutRice).all.first()
            assertEquals(catalogue.foods.size - 1, foods.size)
            assertEquals(listOf(RiceForLunch), db.food().entriesSince(RiceForLunch.localDate))

            assertEquals(
                "It can come back",
                "rice",
                repository(at = later)
                    .all
                    .first()
                    .first()
                    .id,
            )
        }

    private fun repository(
        at: Instant = Now,
        text: String = file,
    ): RoomFoodRepository {
        val clock = Clock.fixed(at, ZoneOffset.UTC)
        return RoomFoodRepository(db, clock, FoodImporter(db, clock) { text })
    }
}
