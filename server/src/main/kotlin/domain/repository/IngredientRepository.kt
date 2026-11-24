package domain.repository

import domain.model.CatalogIngredient
import domain.model.CatalogPage
import kotlin.uuid.Uuid

/**
 * Определяет операции доступа к каталогу ингредиентов.
 */
interface IngredientRepository {

    // Метод получения всех ингредиентов
    suspend fun getPage(limit: Int, offset: Long): CatalogPage

    // Метод получения ингредиента по UUID
    suspend fun getById(id: Uuid): CatalogIngredient?
}