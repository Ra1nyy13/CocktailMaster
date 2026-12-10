package io.github.ra1nyy13.cocktailmaster.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.domain.repository.SavedRecipeRepository
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.AddToFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.CreateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.DeleteRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.FindSavedExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.ObserveFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.UpdateRecipeUseCase

@Module
@InstallIn(SingletonComponent::class)
internal object LocalRecipeUseCaseModule {
    @Provides
    fun observeFavorites(repository: SavedRecipeRepository): ObserveFavoritesUseCase = ObserveFavoritesUseCase(repository)

    @Provides
    fun getSavedRecipe(repository: SavedRecipeRepository): GetSavedRecipeUseCase = GetSavedRecipeUseCase(repository)

    @Provides
    fun findSavedExternalRecipe(repository: SavedRecipeRepository): FindSavedExternalRecipeUseCase =
        FindSavedExternalRecipeUseCase(repository)

    @Provides
    fun addToFavorites(repository: SavedRecipeRepository): AddToFavoritesUseCase = AddToFavoritesUseCase(repository)

    @Provides
    fun createRecipe(repository: SavedRecipeRepository): CreateRecipeUseCase = CreateRecipeUseCase(repository)

    @Provides
    fun updateRecipe(repository: SavedRecipeRepository): UpdateRecipeUseCase = UpdateRecipeUseCase(repository)

    @Provides
    fun deleteRecipe(repository: SavedRecipeRepository): DeleteRecipeUseCase = DeleteRecipeUseCase(repository)
}
