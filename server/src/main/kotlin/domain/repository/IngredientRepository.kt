package domain.repository

import domain.model.CatalogIngredient
import domain.model.CatalogPage
import domain.model.IngredientFields
import kotlin.uuid.Uuid

/**
 * Определяет операции доступа к каталогу ингредиентов.
 */
interface IngredientRepository {

    /** Полностью заменяет поля и разрешения одной транзакцией, возвращает null при отсутствии записи. */
    suspend fun update(id: Uuid, fields: IngredientFields): CatalogIngredient?
    /** Удаляет ингредиент вместе с разрешениями, возвращает признак удаления. */
    suspend fun delete(id: Uuid): Boolean
    /** Сохраняет ингредиент и разрешения одной транзакцией, сообщает о конфликте UUID. */
    suspend fun create(id: Uuid, fields: IngredientFields): CatalogIngredient

    /** Возвращает страницу и размер каталога в одном снимке PostgreSQL. */
    // Метод получения страницы ингредиентов
    suspend fun getPage(limit: Int, offset: Long): CatalogPage

    /** Читает ингредиент вместе с категорией и действиями по UUID. */
    // Метод получения ингредиента по UUID
    suspend fun getById(id: Uuid): CatalogIngredient?
}
