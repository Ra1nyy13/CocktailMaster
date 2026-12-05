package io.github.ra1nyy13.cocktailmaster.di

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.domain.repository.SettingsRepository
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.AddToFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.CreateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.DeleteRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.ObserveFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.UpdateRecipeUseCase

// Запрашивает локальные привязки при компиляции debug, пока экраны CRUD не подключены.
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface LocalGraphCheck {
    fun favorites(): ObserveFavoritesUseCase

    fun savedRecipe(): GetSavedRecipeUseCase

    fun saveImported(): AddToFavoritesUseCase

    fun createRecipe(): CreateRecipeUseCase

    fun updateRecipe(): UpdateRecipeUseCase

    fun deleteRecipe(): DeleteRecipeUseCase

    fun settings(): SettingsRepository
}
