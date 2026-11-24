package domain.repository

import domain.model.CatalogIngredient
import domain.model.CatalogPage
import domain.model.IngredientFields
import kotlin.uuid.Uuid

/**
 * Определяет операции доступа к каталогу ингредиентов.
 */
interface IngredientRepository {

    suspend fun update(id: Uuid, fields: IngredientFields): CatalogIngredient?
    suspend fun delete(id: Uuid): Boolean
    suspend fun create(id: Uuid, fields: IngredientFields): CatalogIngredient

    // Метод получения страницы ингредиентов
    suspend fun getPage(limit: Int, offset: Long): CatalogPage

    // Метод получения ингредиента по UUID
    suspend fun getById(id: Uuid): CatalogIngredient?
}