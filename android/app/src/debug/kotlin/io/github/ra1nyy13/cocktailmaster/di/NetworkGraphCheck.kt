package io.github.ra1nyy13.cocktailmaster.di

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetFeaturedCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.SearchCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GenerateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GetIngredientsUseCase

// Компиляция debug запрашивает все привязки, даже пока у них нет потребителей в UI.
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface NetworkGraphCheck {
    fun ingredients(): GetIngredientsUseCase

    fun generation(): GenerateRecipeUseCase

    fun search(): SearchCocktailsUseCase

    fun details(): GetExternalRecipeUseCase

    fun featured(): GetFeaturedCocktailsUseCase

    fun connectivity(): ConnectivityObserver
}
