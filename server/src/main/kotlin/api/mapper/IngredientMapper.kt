package api.mapper

import api.dto.IngredientResponse
import api.dto.CategoryResponse
import domain.model.CatalogIngredient

/**
 * Преобразует доменный ингредиент в DTO для HTTP-ответа.
 *
 * @return Представление ингредиента для JSON-сериализации.
 */
fun CatalogIngredient.toResponse(): IngredientResponse {
    return IngredientResponse(
        id = id.toString(),
        name = name,
        category = CategoryResponse(categoryCode, categoryDisplayName),
        assetKey = assetKey,
        allowedActions = allowedActions.sorted()
    )
}
