package api.dto

import kotlinx.serialization.Serializable

@Serializable
data class IngredientResponse (
    val id: String,
    val name: String,
    val category: CategoryResponse,
    val assetKey: String?,
    val allowedActions: List<String>
)

@Serializable
data class CategoryResponse(val code: String, val displayName: String)
