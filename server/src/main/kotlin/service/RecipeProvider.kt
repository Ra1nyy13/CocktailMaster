package service

import domain.model.CatalogIngredient
import domain.model.RecipeDraft

/** Источник черновика рецепта по снимку каталога. */
fun interface RecipeProvider {
    /** Получает черновик, который затем проверит сервис. */
    suspend fun generate(selected: List<CatalogIngredient>): RecipeDraft
}
