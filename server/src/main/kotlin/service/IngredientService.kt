package service

import domain.model.CatalogIngredient
import domain.model.CatalogPage
import domain.model.IngredientFields
import domain.repository.IngredientRepository
import kotlin.uuid.Uuid

/**
 * Содержит бизнес-операции над каталогом ингредиентов.
 */
class IngredientService(
    private val repository: IngredientRepository
) {

    suspend fun update(id: Uuid, fields: IngredientFields): CatalogIngredient? {
        validate(fields)
        return repository.update(id, fields)
    }

    suspend fun delete(id: Uuid): Boolean = repository.delete(id)

    suspend fun create(id: Uuid, fields: IngredientFields): CatalogIngredient {
        validate(fields)
        return repository.create(id, fields)
    }

    private fun validate(fields: IngredientFields) {
        val actions = fields.allowedActions
        if (fields.name.isBlank() || fields.categoryCode.isBlank() || fields.assetKey?.isBlank() == true ||
            "ADD" !in actions || actions.distinct().size != actions.size) {
            throw domain.model.InvalidIngredientData()
        }
    }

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
