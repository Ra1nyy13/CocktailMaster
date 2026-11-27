package api.dto

import domain.model.IngredientFields
import kotlinx.serialization.Serializable

/** Содержит UUID и начальные значения нового ингредиента. */
@Serializable
data class CreateIngredientRequest(
    val id: String,
    val name: String,
    val categoryCode: String,
    val allowedActions: List<String>,
    val assetKey: String? = null
) {
    /** Преобразует поля HTTP-запроса в команду для сервиса каталога. */
    fun fields() = IngredientFields(name, categoryCode, assetKey, allowedActions)
}

/** Описывает полную замену, включая обязательное nullable-поле assetKey. */
@Serializable
data class UpdateIngredientRequest(
    val name: String,
    val categoryCode: String,
    val allowedActions: List<String>,
    val assetKey: String?
) {
    /** Преобразует поля HTTP-запроса в команду для сервиса каталога. */
    fun fields() = IngredientFields(name, categoryCode, assetKey, allowedActions)
}

/** Передаёт выбранные клиентом UUID каталога. */
@Serializable
data class GenerateRequest(val ingredientIds: List<String>)
