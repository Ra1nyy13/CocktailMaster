package api.dto

import kotlinx.serialization.Serializable

/** Представляет ингредиент в публичном API. */
@Serializable
data class IngredientResponse (
    val id: String,
    val name: String,
    val category: CategoryResponse,
    val assetKey: String?,
    val allowedActions: List<String>
)

/** Передаёт код и отображаемое имя категории. */
@Serializable
data class CategoryResponse(val code: String, val displayName: String)

/** Возвращает записи каталога и параметры страницы. */
@Serializable
data class IngredientPageResponse(val items: List<IngredientResponse>, val limit: Int, val offset: Long, val total: Long)
