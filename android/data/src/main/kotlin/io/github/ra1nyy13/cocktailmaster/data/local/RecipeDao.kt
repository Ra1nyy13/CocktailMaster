package io.github.ra1nyy13.cocktailmaster.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

@Dao
internal abstract class RecipeDao {
    @Transaction
    open suspend fun readAll(): List<RecipeWithDetails> {
        val recipes = allRecipes()
        val ingredientsByRecipe = allIngredients().groupBy { it.recipeId.lowercase() }
        val stepsByRecipe = allSteps().groupBy { it.recipeId.lowercase() }
        return recipes.map { recipe ->
            val key = recipe.id.lowercase()
            RecipeWithDetails(recipe, ingredientsByRecipe[key].orEmpty(), stepsByRecipe[key].orEmpty())
        }
    }

    @Transaction
    open suspend fun readById(id: String): RecipeWithDetails? = byId(id)?.let { details(it) }

    @Transaction
    open suspend fun readBySource(
        source: String,
        sourceRecipeId: String,
    ): RecipeWithDetails? = bySource(source, sourceRecipeId)?.let { details(it) }

    @Insert
    abstract suspend fun insertRecipe(recipe: RecipeEntity)

    @Insert
    abstract suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>)

    @Insert
    abstract suspend fun insertSteps(steps: List<PreparationStepEntity>)

    @Update
    abstract suspend fun updateRecipe(recipe: RecipeEntity)

    @Query("DELETE FROM preparation_steps WHERE recipe_id = :id")
    abstract suspend fun deleteSteps(id: String)

    @Query("DELETE FROM recipe_ingredients WHERE recipe_id = :id")
    abstract suspend fun deleteIngredients(id: String)

    @Query("DELETE FROM recipes WHERE id = :id")
    abstract suspend fun deleteRecipe(id: String): Int

    @Query("SELECT * FROM recipes ORDER BY saved_at DESC, id ASC")
    protected abstract suspend fun allRecipes(): List<RecipeEntity>

    @Query("SELECT * FROM recipe_ingredients ORDER BY recipe_id, position")
    protected abstract suspend fun allIngredients(): List<RecipeIngredientEntity>

    @Query("SELECT * FROM preparation_steps ORDER BY recipe_id, position")
    protected abstract suspend fun allSteps(): List<PreparationStepEntity>

    @Query("SELECT * FROM recipes WHERE id = :id")
    protected abstract suspend fun byId(id: String): RecipeEntity?

    @Query("SELECT * FROM recipes WHERE source = :source AND source_recipe_id = :sourceRecipeId")
    protected abstract suspend fun bySource(
        source: String,
        sourceRecipeId: String,
    ): RecipeEntity?

    @Query("SELECT * FROM recipe_ingredients WHERE recipe_id = :id ORDER BY position")
    protected abstract suspend fun ingredients(id: String): List<RecipeIngredientEntity>

    @Query("SELECT * FROM preparation_steps WHERE recipe_id = :id ORDER BY position")
    protected abstract suspend fun steps(id: String): List<PreparationStepEntity>

    private suspend fun details(recipe: RecipeEntity): RecipeWithDetails =
        RecipeWithDetails(recipe, ingredients(recipe.id), steps(recipe.id))
}
