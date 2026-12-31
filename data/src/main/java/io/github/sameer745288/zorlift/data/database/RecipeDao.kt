package io.github.sameer745288.zorlift.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import java.time.Instant

@Dao
interface RecipeDao {
    @Upsert
    suspend fun save(recipe: RecipeEntity)

    @Insert
    suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>)

    @Query("DELETE FROM recipe_ingredient WHERE recipe_id = :recipeId")
    suspend fun deleteIngredients(recipeId: String)

    @Insert
    suspend fun insertSteps(steps: List<RecipeStepEntity>)

    @Query("DELETE FROM recipe_step WHERE recipe_id = :recipeId")
    suspend fun deleteSteps(recipeId: String)

    @Query("SELECT * FROM recipe WHERE id = :id")
    suspend fun byId(id: String): RecipeEntity?

    /** Also the archived ones. */
    @Query("SELECT * FROM recipe WHERE is_built_in = 1")
    suspend fun builtIn(): List<RecipeEntity>

    @Query("SELECT * FROM recipe WHERE archived_at IS NULL ORDER BY is_built_in, position, name")
    suspend fun library(): List<RecipeEntity>

    /** Also the archived ones. */
    @Query("SELECT * FROM recipe")
    suspend fun all(): List<RecipeEntity>

    @Query("SELECT * FROM recipe_ingredient ORDER BY recipe_id, position")
    suspend fun ingredients(): List<RecipeIngredientEntity>

    @Query("SELECT * FROM recipe_step ORDER BY recipe_id, position")
    suspend fun steps(): List<RecipeStepEntity>

    /** Returns how many there were. */
    @Query("UPDATE recipe SET is_saved = :isSaved, updated_at = :now WHERE id = :id")
    suspend fun changeSaved(
        id: String,
        isSaved: Boolean,
        now: Instant,
    ): Int

    /** Only an own one. Returns how many there were. */
    @Query("UPDATE recipe SET archived_at = :now, updated_at = :now WHERE id = :id AND is_built_in = 0")
    suspend fun archive(
        id: String,
        now: Instant,
    ): Int
}
