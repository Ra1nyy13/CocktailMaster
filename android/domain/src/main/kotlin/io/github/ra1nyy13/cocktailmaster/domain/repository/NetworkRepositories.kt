package io.github.ra1nyy13.cocktailmaster.domain.repository

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe

// Чтение справочника ингредиентов собственного сервера.
interface IngredientCatalogRepository {
    // Получает весь доступный справочник. Обход страниц относится к адаптеру.
    suspend fun getAll(): DomainResult<List<CatalogIngredient>>

    // Читает ингредиент по внутреннему UUID. Успех с null означает отсутствие записи.
    suspend fun getById(id: String): DomainResult<CatalogIngredient?>
}

// Получение рецептов TheCocktailDB без записи в локальную коллекцию.
interface CocktailCatalogRepository {
    // Ищет по названию. Отсутствие результатов представлено пустым списком.
    suspend fun searchByName(query: String): DomainResult<List<CocktailPreview>>

    // Ищет по одному ингредиенту. Отсутствие результатов представлено пустым списком.
    suspend fun searchByIngredient(ingredient: String): DomainResult<List<CocktailPreview>>

    // Возвращает подробный рецепт по ID и фильтру или null при отсутствии совпадения.
    suspend fun getDetails(
        sourceRecipeId: String,
        filter: AlcoholFilter = AlcoholFilter.ALL,
    ): DomainResult<CocktailRecipe?>

    // Возвращает начальную подборку каталога.
    suspend fun getFeatured(filter: AlcoholFilter = AlcoholFilter.ALL): DomainResult<List<CocktailPreview>>
}

// Получение результата генерации через собственный сервер.
interface RecipeGenerationRepository {
    // Передает UUID выбранных ингредиентов и возвращает несохраненный рецепт.
    suspend fun generate(ingredientIds: List<String>): DomainResult<CocktailRecipe>
}
