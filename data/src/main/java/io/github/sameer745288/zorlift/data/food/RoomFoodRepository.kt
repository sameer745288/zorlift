package io.github.sameer745288.zorlift.data.food

import android.content.Context
import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.catalogue.FoodImporter
import io.github.sameer745288.zorlift.data.database.FoodEntity
import io.github.sameer745288.zorlift.data.database.FoodPortionEntity
import io.github.sameer745288.zorlift.data.database.FoodVariantEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodPortion
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.NewFood
import io.github.sameer745288.zorlift.domain.food.SoldBy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID

/** Updates the built-in foods before the first read. */
class RoomFoodRepository internal constructor(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    private val catalogue: FoodImporter,
) : FoodRepository {
    constructor(context: Context, database: ZorliftDatabase, clock: Clock) : this(
        database = database,
        clock = clock,
        catalogue =
            FoodImporter(database, clock) {
                context.assets.open(CATALOGUE_FILE).use { it.readBytes().decodeToString() }
            },
    )

    private val dao = database.food()

    override val all: Flow<List<Food>> =
        flow {
            catalogue.update()
            emitAll(
                database.invalidationTracker
                    .createFlow("food", "food_variant", "food_portion")
                    .map { database.withReadTransaction { read() } }
                    .distinctUntilChanged(),
            )
        }

    private suspend fun read(): List<Food> {
        val portions = dao.portions().groupBy { it.foodVariantId }
        val variants = dao.variants().groupBy { it.foodId }
        return dao.library().map { it.toFood(variants[it.id].orEmpty(), portions) }
    }

    override suspend fun create(food: NewFood): String? {
        val now = clock.instant()
        val id = UUID.randomUUID().toString()
        val entity =
            FoodEntity(
                id = id,
                name = food.name.trim(),
                otherNames = "",
                detail = null,
                diet = food.diet,
                shopSection = null,
                madeFromId = null,
                soldBy = null,
                soldGrams = null,
                sourceId = null,
                position = 0,
                isBuiltIn = false,
                copiedFromId = null,
                archivedAt = null,
                createdAt = now,
                updatedAt = now,
            )
        return try {
            database.withWriteTransaction {
                dao.save(entity)
                dao.save(
                    FoodVariantEntity(UUID.randomUUID().toString(), id, FoodForm.AS_SOLD, food.nutrition.toColumns()),
                )
            }
            id
        } catch (_: SQLException) {
            null
        }
    }

    /** After a restore, because a backup brings the foods of its own time. */
    suspend fun updateAgain() = catalogue.updateAgain()

    private companion object {
        const val CATALOGUE_FILE = "foods.json"
    }
}

private fun FoodEntity.toFood(
    variants: List<FoodVariantEntity>,
    portions: Map<String, List<FoodPortionEntity>>,
) = Food(
    id = id,
    name = name,
    otherNames = otherNames.lines().filter { it.isNotBlank() },
    detail = detail,
    diet = diet,
    variants =
        variants.sortedBy { it.form }.map { variant ->
            FoodVariant(
                id = variant.id,
                form = variant.form,
                nutrition = variant.nutrition.toNutrition(),
                portions = portions[variant.id].orEmpty().map { FoodPortion(it.name, it.plural, it.grams) },
            )
        },
    isOwn = !isBuiltIn,
    shopSection = shopSection,
    madeFromId = madeFromId,
    soldBy = soldBy?.let { SoldBy(it, checkNotNull(soldGrams)) },
)
