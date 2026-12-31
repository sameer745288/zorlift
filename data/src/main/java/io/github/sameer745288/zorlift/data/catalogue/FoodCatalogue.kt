package io.github.sameer745288.zorlift.data.catalogue

import io.github.sameer745288.zorlift.data.database.FoodEntity
import io.github.sameer745288.zorlift.data.database.FoodPortionEntity
import io.github.sameer745288.zorlift.data.database.FoodSourceEntity
import io.github.sameer745288.zorlift.data.database.FoodVariantEntity
import io.github.sameer745288.zorlift.data.database.NutritionColumns
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.domain.food.ShopSection
import kotlinx.serialization.Serializable
import java.time.Instant

/** The built-in foods, as `tools/import_foods.py` writes them to `catalogue/foods.json`. */
@Serializable
internal data class FoodCatalogue(
    val foods: List<CatalogueFood>,
)

@Serializable
internal data class CatalogueFood(
    val id: String,
    val name: String,
    val otherNames: List<String>,
    val detail: String?,
    val diet: Diet,
    val shopSection: ShopSection,
    /** The food to buy for a dish that is made at home, such as wheat flour for roti. */
    val madeFrom: String? = null,
    val soldBy: CatalogueSoldBy? = null,
    val variants: List<CatalogueVariant>,
    val source: String,
    val licence: String,
    val reviewStatus: String,
    val checkedBy: String? = null,
) {
    fun sourceEntity() = FoodSourceEntity(id = source.lowercase().replace(' ', '-'), name = source, licence = licence)

    fun toEntity(
        position: Int,
        now: Instant,
    ) = FoodEntity(
        id = id,
        name = name,
        otherNames = otherNames.joinToString("\n"),
        detail = detail,
        diet = diet,
        shopSection = shopSection,
        madeFromId = madeFrom,
        soldBy = soldBy?.unit,
        soldGrams = soldBy?.grams,
        sourceId = sourceEntity().id,
        position = position,
        isBuiltIn = true,
        copiedFromId = null,
        archivedAt = null,
        createdAt = now,
        updatedAt = now,
    )
}

/** For a food that is not sold by its weight. */
@Serializable
internal data class CatalogueSoldBy(
    val unit: SaleUnit,
    /** What a litre or a piece weighs. */
    val grams: Int,
)

/** Values of 100 g. Null is unknown. */
@Serializable
internal data class CatalogueVariant(
    val form: FoodForm,
    val usdaId: Int,
    val usdaName: String,
    val kcalTenths: Int?,
    val proteinMg: Int?,
    val carbsMg: Int?,
    val fatMg: Int?,
    val portions: List<CataloguePortion>,
) {
    /** The same in every version of the app, because entries point to it. */
    private fun id(foodId: String) = "$foodId-${form.name.lowercase().replace('_', '-')}"

    fun toEntity(foodId: String) =
        FoodVariantEntity(id(foodId), foodId, form, NutritionColumns(kcalTenths, proteinMg, carbsMg, fatMg))

    fun portionEntities(foodId: String) =
        portions.mapIndexed { position, it -> FoodPortionEntity(id(foodId), position, it.name, it.plural, it.grams) }
}

@Serializable
internal data class CataloguePortion(
    val name: String,
    val plural: String,
    val grams: Int,
)
