package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.domain.food.ShopSection
import java.time.Instant
import java.time.LocalDate

/** Where the values of a food come from. */
@Entity(tableName = "food_source")
data class FoodSourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val licence: String,
)

@Entity(
    tableName = "food",
    foreignKeys = [
        ForeignKey(FoodSourceEntity::class, parentColumns = ["id"], childColumns = ["source_id"]),
        ForeignKey(FoodEntity::class, parentColumns = ["id"], childColumns = ["copied_from_id"]),
    ],
    indices = [Index("source_id"), Index("copied_from_id")],
)
data class FoodEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** One on each line. */
    @ColumnInfo("other_names") val otherNames: String,
    val detail: String?,
    val diet: Diet,
    /** Null when the user did not say. */
    @ColumnInfo("shop_section") val shopSection: ShopSection?,
    /** What to buy for it. Null when it is bought as it is. The list of the app brings both in any order. */
    @ColumnInfo("made_from_id") val madeFromId: String?,
    /** Null when it is sold by its weight. */
    @ColumnInfo("sold_by") val soldBy: SaleUnit?,
    /** What a litre or a piece weighs. Null when it is sold by its weight. */
    @ColumnInfo("sold_grams") val soldGrams: Int?,
    /** Null for a food of the user. */
    @ColumnInfo("source_id") val sourceId: String?,
    val position: Int,
    @ColumnInfo("is_built_in") val isBuiltIn: Boolean,
    @ColumnInfo("copied_from_id") val copiedFromId: String?,
    @ColumnInfo("archived_at") val archivedAt: Instant?,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

/** Null is unknown. */
data class NutritionColumns(
    @ColumnInfo("kcal_tenths") val kcalTenths: Int?,
    @ColumnInfo("protein_mg") val proteinMilligrams: Int?,
    @ColumnInfo("carbs_mg") val carbsMilligrams: Int?,
    @ColumnInfo("fat_mg") val fatMilligrams: Int?,
)

@Entity(
    tableName = "food_variant",
    foreignKeys = [ForeignKey(FoodEntity::class, parentColumns = ["id"], childColumns = ["food_id"])],
    indices = [Index("food_id", "form", unique = true)],
)
data class FoodVariantEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("food_id") val foodId: String,
    val form: FoodForm,
    /** Of 100 g. */
    @Embedded val nutrition: NutritionColumns,
)

@Entity(
    tableName = "food_portion",
    primaryKeys = ["food_variant_id", "position"],
    foreignKeys = [ForeignKey(FoodVariantEntity::class, parentColumns = ["id"], childColumns = ["food_variant_id"])],
)
data class FoodPortionEntity(
    @ColumnInfo("food_variant_id") val foodVariantId: String,
    val position: Int,
    val name: String,
    val plural: String,
    val grams: Int,
)

@Entity(
    tableName = "food_entry",
    foreignKeys = [
        ForeignKey(FoodVariantEntity::class, parentColumns = ["id"], childColumns = ["food_variant_id"]),
        ForeignKey(RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipe_id"]),
        ForeignKey(PlannedMealEntity::class, parentColumns = ["id"], childColumns = ["planned_meal_id"]),
    ],
    indices = [Index("local_date"), Index("food_variant_id"), Index("recipe_id"), Index("planned_meal_id")],
)
data class FoodEntryEntity(
    @PrimaryKey val id: String,
    /** The date the user saw. It stays the same after a change of time zone. */
    @ColumnInfo("local_date") val localDate: LocalDate,
    @ColumnInfo("eaten_at") val eatenAt: Instant,
    val meal: Meal,
    val name: String,
    @ColumnInfo("food_variant_id") val foodVariantId: String?,
    /** Null for a recipe. */
    val grams: Int?,
    @ColumnInfo("recipe_id") val recipeId: String?,
    /** Null for a food. */
    @ColumnInfo("half_servings") val halfServings: Int?,
    /** Of all of it together, copied when it was logged. */
    @Embedded val nutrition: NutritionColumns,
    /** Null when it was not eaten as planned. */
    @ColumnInfo("planned_meal_id") val plannedMealId: String?,
    /** What it cost on that day. Null is unknown. */
    val paise: Int?,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

@Entity(tableName = "water_entry", indices = [Index("local_date")])
data class WaterEntryEntity(
    @PrimaryKey val id: String,
    /** The date the user saw. It stays the same after a change of time zone. */
    @ColumnInfo("local_date") val localDate: LocalDate,
    @ColumnInfo("drunk_at") val drunkAt: Instant,
    val millilitres: Int,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

/** Carbs are worked out from the other three. */
@Entity(tableName = "nutrition_target")
data class NutritionTargetEntity(
    /** A new target is a new row, so that old days keep the one they had. */
    @PrimaryKey @ColumnInfo("since_date") val sinceDate: LocalDate,
    val kcal: Int?,
    @ColumnInfo("protein_g") val proteinGrams: Int?,
    @ColumnInfo("fat_g") val fatGrams: Int?,
    @ColumnInfo("water_ml") val waterMillilitres: Int?,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

/** What the user paid. A new price is a new row, so that the one before stays known. */
@Entity(
    tableName = "food_price",
    primaryKeys = ["food_id", "since_date"],
    foreignKeys = [ForeignKey(FoodEntity::class, parentColumns = ["id"], childColumns = ["food_id"])],
)
data class FoodPriceEntity(
    @ColumnInfo("food_id") val foodId: String,
    @ColumnInfo("since_date") val sinceDate: LocalDate,
    val paise: Int,
    val unit: SaleUnit,
    /** Grams, millilitres or pieces, as the user typed it. */
    val amount: Int,
    /** What that weighs. */
    val grams: Int,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

@Entity(tableName = "food_budget")
data class FoodBudgetEntity(
    /** A new budget is a new row, so that old weeks keep the one they had. */
    @PrimaryKey @ColumnInfo("since_date") val sinceDate: LocalDate,
    /** Null without a limit. */
    @ColumnInfo("rupees_a_month") val rupeesAMonth: Int?,
    val diet: DietFilter,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)
