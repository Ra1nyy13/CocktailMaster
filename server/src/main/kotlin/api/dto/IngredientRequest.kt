package api.dto

import domain.model.IngredientFields
import kotlinx.serialization.Serializable

@Serializable
data class CreateIngredientRequest(
    val id: String,
    val name: String,
    val categoryCode: String,
    val allowedActions: List<String>,
    val assetKey: String? = null
) {
    fun fields() = IngredientFields(name, categoryCode, assetKey, allowedActions)
}

@Serializable
data class UpdateIngredientRequest(
    val name: String,
    val categoryCode: String,
    val allowedActions: List<String>,
    val assetKey: String?
) {
    fun fields() = IngredientFields(name, categoryCode, assetKey, allowedActions)
}
