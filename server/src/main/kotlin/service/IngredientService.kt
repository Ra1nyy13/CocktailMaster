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

    /** Полностью заменяет поля и разрешения одной транзакцией, возвращает null при отсутствии записи. */
    suspend fun update(id: Uuid, fields: IngredientFields): CatalogIngredient? {
        validate(fields)
        return repository.update(id, fields)
    }

    /** Удаляет ингредиент вместе с разрешениями, возвращает признак удаления. */
    suspend fun delete(id: Uuid): Boolean = repository.delete(id)

    /** Сохраняет ингредиент и разрешения одной транзакцией, сообщает о конфликте UUID. */
    suspend fun create(id: Uuid, fields: IngredientFields): CatalogIngredient {
        validate(fields)
        return repository.create(id, fields)
    }

    /** Проверяет обязательные поля, уникальность действий и наличие ADD. */
    private fun validate(fields: IngredientFields) {
        val actions = fields.allowedActions
        if (fields.name.isBlank() || fields.categoryCode.isBlank() || fields.assetKey?.isBlank() == true ||
            "ADD" !in actions || actions.distinct().size != actions.size) {
            val (reason, field) = when {
                fields.name.isBlank() -> "EMPTY_NAME" to "name"
                fields.categoryCode.isBlank() -> "EMPTY_CATEGORY" to "categoryCode"
                fields.assetKey?.isBlank() == true -> "EMPTY_ASSET_KEY" to "assetKey"
                "ADD" !in actions -> "ADD_REQUIRED" to "allowedActions"
                else -> "DUPLICATE_ACTION" to "allowedActions"
            }
            throw domain.model.InvalidIngredientData(reason, field, "Проверьте значение поля $field")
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
