package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Meal
import java.time.Instant

@Entity(
    tableName = "recipe",
    foreignKeys = [ForeignKey(RecipeEntity::class, parentColumns = ["id"], childColumns = ["copied_from_id"])],
    indices = [Index("copied_from_id")],
)
data class RecipeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val diet: Diet,
    /** How many the ingredients are for. */
    val servings: Int,
    val minutes: Int,
    /** The most usual meal comes first. */
    @ColumnInfo("good_for") val goodFor: List<Meal>,
    @ColumnInfo("to_taste") val toTaste: String?,
    /** Null when nobody has weighed the full pot. */
    @ColumnInfo("cooked_g") val cookedGrams: Int?,
    val position: Int,
    @ColumnInfo("is_saved") val isSaved: Boolean,
    @ColumnInfo("is_built_in") val isBuiltIn: Boolean,
    @ColumnInfo("copied_from_id") val copiedFromId: String?,
    @ColumnInfo("archived_at") val archivedAt: Instant?,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

@Entity(
    tableName = "recipe_ingredient",
    foreignKeys = [
        ForeignKey(RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipe_id"]),
        ForeignKey(FoodVariantEntity::class, parentColumns = ["id"], childColumns = ["food_variant_id"]),
    ],
    indices = [Index("recipe_id", "position", unique = true), Index("food_variant_id")],
)
data class RecipeIngredientEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("recipe_id") val recipeId: String,
    val position: Int,
    @ColumnInfo("food_variant_id") val foodVariantId: String,
    /** For all servings together. */
    val grams: Int,
    @ColumnInfo("soaks_overnight") val soaksOvernight: Boolean,
)

@Entity(
    tableName = "recipe_step",
    primaryKeys = ["recipe_id", "position"],
    foreignKeys = [ForeignKey(RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipe_id"])],
)
data class RecipeStepEntity(
    @ColumnInfo("recipe_id") val recipeId: String,
    val position: Int,
    val text: String,
    /** Null when there is nothing to wait for. */
    val minutes: Int?,
    /** The IDs of the ingredients that it needs, one on each line. */
    val uses: String,
)
