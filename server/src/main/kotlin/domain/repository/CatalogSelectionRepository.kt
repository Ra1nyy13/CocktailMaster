package domain.repository

import domain.model.CatalogIngredient
import kotlin.uuid.Uuid

/** Читает выбранные ингредиенты и их действия для генерации рецепта. */
fun interface CatalogSelectionRepository {
    /** Возвращает снимок найденных ингредиентов. */
    suspend fun selection(ids: List<Uuid>): List<CatalogIngredient>
}
