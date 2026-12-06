package io.github.ra1nyy13.cocktailmaster.data.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.data.local.CocktailDatabase
import io.github.ra1nyy13.cocktailmaster.data.local.MIGRATION_1_2
import io.github.ra1nyy13.cocktailmaster.data.local.RecipeDao
import io.github.ra1nyy13.cocktailmaster.data.repository.SavedRecipeRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.repository.SavedRecipeRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object LocalStorageModule {
    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): CocktailDatabase =
        Room
            .databaseBuilder(context, CocktailDatabase::class.java, "cocktailmaster-recipes.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun recipeDao(database: CocktailDatabase): RecipeDao = database.recipeDao()

    @Provides
    @Singleton
    fun savedRecipes(repository: SavedRecipeRepositoryImpl): SavedRecipeRepository = repository
}
