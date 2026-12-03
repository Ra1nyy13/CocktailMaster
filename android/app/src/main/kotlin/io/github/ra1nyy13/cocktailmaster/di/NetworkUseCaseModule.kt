package io.github.ra1nyy13.cocktailmaster.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.domain.repository.CocktailCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.IngredientCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.RecipeGenerationRepository
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetFeaturedCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.SearchCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GenerateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GetIngredientsUseCase

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkUseCaseModule {
    @Provides
    fun ingredients(repository: IngredientCatalogRepository): GetIngredientsUseCase = GetIngredientsUseCase(repository)

    @Provides
    fun generation(repository: RecipeGenerationRepository): GenerateRecipeUseCase = GenerateRecipeUseCase(repository)

    @Provides
    fun search(repository: CocktailCatalogRepository): SearchCocktailsUseCase = SearchCocktailsUseCase(repository)

    @Provides
    fun details(repository: CocktailCatalogRepository): GetExternalRecipeUseCase = GetExternalRecipeUseCase(repository)

    @Provides
    fun featured(repository: CocktailCatalogRepository): GetFeaturedCocktailsUseCase = GetFeaturedCocktailsUseCase(repository)
}
