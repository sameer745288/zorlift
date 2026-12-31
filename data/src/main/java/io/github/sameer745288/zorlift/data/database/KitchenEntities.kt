package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey
import io.github.sameer745288.zorlift.domain.food.KitchenStatus
import java.time.Instant
import java.time.LocalDate

@Entity(
    tableName = "kitchen_item",
    foreignKeys = [ForeignKey(FoodEntity::class, parentColumns = ["id"], childColumns = ["food_id"])],
)
data class KitchenItemEntity(
    @PrimaryKey @ColumnInfo("food_id") val foodId: String,
    val status: KitchenStatus,
    @ColumnInfo("since_date") val sinceDate: LocalDate,
)

/** There is one list, so this has one row. Without it the other tables of the list are empty. */
@Entity(tableName = "shopping_list")
data class ShoppingListEntity(
    @ColumnInfo("made_at") val madeAt: Instant,
    @ColumnInfo("local_date") val localDate: LocalDate,
    @PrimaryKey val id: String = "list",
)

/** What to cook. How much there is to buy for it is worked out each time. */
@Entity(
    tableName = "shopping_recipe",
    foreignKeys = [ForeignKey(RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipe_id"])],
)
data class ShoppingRecipeEntity(
    @PrimaryKey @ColumnInfo("recipe_id") val recipeId: String,
    @ColumnInfo("half_servings") val halfServings: Int,
    /** What the plan asked for when the list was made. */
    @ColumnInfo("planned_half_servings") val plannedHalfServings: Int,
)

/** What planned meals have next to their recipes. */
@Entity(
    tableName = "shopping_food",
    foreignKeys = [ForeignKey(FoodVariantEntity::class, parentColumns = ["id"], childColumns = ["food_variant_id"])],
)
data class ShoppingFoodEntity(
    @PrimaryKey @ColumnInfo("food_variant_id") val foodVariantId: String,
    @ColumnInfo("planned_grams") val plannedGrams: Int,
    @ColumnInfo("is_wanted") val isWanted: Boolean,
)

/** Only for a food that is ticked or was added by hand. */
@Entity(
    tableName = "shopping_item",
    foreignKeys = [ForeignKey(FoodEntity::class, parentColumns = ["id"], childColumns = ["food_id"])],
)
data class ShoppingItemEntity(
    @PrimaryKey @ColumnInfo("food_id") val foodId: String,
    @ColumnInfo("is_added") val isAdded: Boolean,
    /** How much was needed when it went into the bag, or 0 when no meal needed it. */
    @ColumnInfo("ticked_grams") val tickedGrams: Int?,
)
