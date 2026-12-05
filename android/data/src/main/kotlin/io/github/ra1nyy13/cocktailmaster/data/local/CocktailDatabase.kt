package io.github.ra1nyy13.cocktailmaster.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [RecipeEntity::class, RecipeIngredientEntity::class, PreparationStepEntity::class],
    version = 1,
    exportSchema = true,
)
internal abstract class CocktailDatabase : RoomDatabase() {
    abstract fun recipeDao(): RecipeDao
}
