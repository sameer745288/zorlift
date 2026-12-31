package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.sameer745288.zorlift.domain.food.Meal
import java.time.Instant
import java.time.LocalDate

/** Foods and recipes that go together. */
@Entity(
    tableName = "meal",
    foreignKeys = [ForeignKey(MealEntity::class, parentColumns = ["id"], childColumns = ["copied_from_id"])],
    indices = [Index("copied_from_id")],
)
data class MealEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo("good_for") val goodFor: List<Meal>,
    val position: Int,
    @ColumnInfo("is_built_in") val isBuiltIn: Boolean,
    @ColumnInfo("copied_from_id") val copiedFromId: String?,
    @ColumnInfo("archived_at") val archivedAt: Instant?,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

/** A food with its grams, or a recipe with its servings, for one person. */
@Entity(
    tableName = "meal_item",
    foreignKeys = [
        ForeignKey(MealEntity::class, parentColumns = ["id"], childColumns = ["meal_id"]),
        ForeignKey(FoodVariantEntity::class, parentColumns = ["id"], childColumns = ["food_variant_id"]),
        ForeignKey(RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipe_id"]),
    ],
    indices = [
        Index("meal_id", "position", unique = true),
        Index("food_variant_id"),
        Index("recipe_id"),
    ],
)
data class MealItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("meal_id") val mealId: String,
    val position: Int,
    @ColumnInfo("food_variant_id") val foodVariantId: String?,
    val grams: Int?,
    @ColumnInfo("recipe_id") val recipeId: String?,
    @ColumnInfo("half_servings") val halfServings: Int?,
)

/** Either a meal or one serving of a recipe. It is eaten once a food entry points to it. */
@Entity(
    tableName = "planned_meal",
    foreignKeys = [
        ForeignKey(MealEntity::class, parentColumns = ["id"], childColumns = ["meal_id"]),
        ForeignKey(RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipe_id"]),
    ],
    indices = [Index("local_date", "slot", unique = true), Index("meal_id"), Index("recipe_id")],
)
data class PlannedMealEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("local_date") val localDate: LocalDate,
    val slot: Meal,
    @ColumnInfo("meal_id") val mealId: String?,
    @ColumnInfo("recipe_id") val recipeId: String?,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)
