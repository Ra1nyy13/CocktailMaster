package io.github.ra1nyy13.cocktailmaster.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.api.GenerationApi
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.api.IngredientApi
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.api.CocktailDbApi
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.repository.CocktailCatalogRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.data.repository.IngredientCatalogRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.data.repository.RecipeGenerationRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.repository.CocktailCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.IngredientCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.RecipeGenerationRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object RepositoryModule {
    @Provides
    @Singleton
    fun ingredientCatalog(
        api: IngredientApi,
        executor: NetworkExecutor,
        connectivity: ConnectivityObserver,
    ): IngredientCatalogRepository = IngredientCatalogRepositoryImpl(api, executor, connectivity = connectivity)

    @Provides
    @Singleton
    fun recipeGeneration(
        api: GenerationApi,
        executor: NetworkExecutor,
    ): RecipeGenerationRepository = RecipeGenerationRepositoryImpl(api, executor)

    @Provides
    @Singleton
    fun cocktailCatalog(
        api: CocktailDbApi,
        executor: NetworkExecutor,
    ): CocktailCatalogRepository = CocktailCatalogRepositoryImpl(api, executor)
}
