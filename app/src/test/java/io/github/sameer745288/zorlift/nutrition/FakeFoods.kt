package io.github.sameer745288.zorlift.nutrition

import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DatedTargets
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Drink
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodPortion
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.NewFood
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.WaterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private val Katori = FoodPortion("katori", "katori", grams = 100)

internal val Rice =
    Food(
        id = "rice",
        name = "Rice",
        otherNames = listOf("chawal"),
        detail = null,
        diet = Diet.VEG,
        variants =
            listOf(
                FoodVariant("rice-raw", FoodForm.RAW, Nutrition(3_650, 7_130, 79_950, 660), emptyList()),
                FoodVariant("rice-cooked", FoodForm.COOKED, Nutrition(1_300, 2_690, 28_170, 280), listOf(Katori)),
            ),
        isOwn = false,
    )

internal val Roti =
    Food(
        id = "roti",
        name = "Roti",
        otherNames = emptyList(),
        detail = null,
        diet = Diet.VEG,
        variants =
            listOf(
                FoodVariant(
                    id = "roti-as-sold",
                    form = FoodForm.AS_SOLD,
                    nutrition = Nutrition(3_000, 8_000, 46_000, 9_000),
                    portions = listOf(FoodPortion("medium", "medium", grams = 40)),
                ),
            ),
        isOwn = false,
    )

class FakeFoodRepository(
    vararg foods: Food,
) : FoodRepository {
    var canSave = true

    override val all = MutableStateFlow(foods.toList())

    override suspend fun create(food: NewFood): String? {
        if (!canSave) return null
        val id = food.name.lowercase()
        val variant = FoodVariant("$id-as-sold", FoodForm.AS_SOLD, food.nutrition, emptyList())
        all.value = listOf(Food(id, food.name, emptyList(), null, food.diet, listOf(variant), isOwn = true)) + all.value
        return id
    }
}

class FakeFoodDiaryRepository(
    vararg entries: FoodEntry,
) : FoodDiaryRepository {
    var canSave = true

    val entries = MutableStateFlow(entries.toList())

    override fun since(date: LocalDate): Flow<List<FoodEntry>> =
        entries.map { all -> all.filter { it.date >= date }.sortedBy { it.eatenAt } }

    override suspend fun save(entries: List<FoodEntry>): Boolean {
        val ids = entries.map { it.id }
        if (canSave) this.entries.value = this.entries.value.filterNot { it.id in ids } + entries
        return canSave
    }

    override suspend fun delete(ids: List<String>): Boolean {
        if (canSave) entries.value = entries.value.filterNot { it.id in ids }
        return canSave
    }
}

class FakeWaterRepository : WaterRepository {
    var canSave = true

    val drinks = MutableStateFlow(emptyList<Drink>())

    override fun since(date: LocalDate): Flow<List<Drink>> =
        drinks.map { all -> all.filter { it.date >= date }.sortedBy { it.drunkAt } }

    override suspend fun save(drink: Drink): Boolean {
        if (canSave) drinks.value = drinks.value.filterNot { it.id == drink.id } + drink
        return canSave
    }

    override suspend fun delete(id: String): Boolean {
        val isThere = drinks.value.any { it.id == id }
        if (canSave) drinks.value = drinks.value.filterNot { it.id == id }
        return canSave && isThere
    }
}

class FakeTargetRepository(
    private val today: LocalDate,
    targets: DailyTargets? = null,
) : TargetRepository {
    var canSave = true

    override val all = MutableStateFlow(listOfNotNull(targets?.let { DatedTargets(today, it) }))

    override suspend fun change(targets: DailyTargets): Boolean {
        if (canSave) all.value = all.value.filterNot { it.since == today } + DatedTargets(today, targets)
        return canSave
    }
}

internal fun eaten(
    id: String,
    at: LocalDateTime,
    meal: Meal,
    food: Food,
    grams: Int,
    variant: FoodVariant = food.variants.last(),
) = FoodEntry(
    id = id,
    date = at.toLocalDate(),
    eatenAt = at.atZone(ZoneId.systemDefault()).toInstant(),
    meal = meal,
    name = food.name,
    eaten = Eaten.OfFood(variant.id, grams),
    nutrition = variant.nutrition.of(grams),
)
