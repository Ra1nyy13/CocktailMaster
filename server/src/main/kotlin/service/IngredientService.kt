package service

import domain.model.CatalogIngredient
import domain.model.CatalogPage
import domain.repository.IngredientRepository
import kotlin.uuid.Uuid

/**
 * Содержит бизнес-операции над каталогом ингредиентов.
 */
class IngredientService(
    private val repository: IngredientRepository
) {

    /**
     * Возвращает страницу ингредиентов каталога.
     */
    suspend fun getPage(limit: Int, offset: Long): CatalogPage =
        repository.getPage(limit, offset)

    /**
     * Ищет ингредиент по идентификатору.
     *
     * @param id UUID ингредиента.
     * @return Ингредиент или null, если он не найден.
     */
    suspend fun getById(id: Uuid): CatalogIngredient? =
        repository.getById(id)
}
