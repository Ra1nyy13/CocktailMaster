package domain.model

import kotlin.uuid.Uuid

/**
 * Представляет ингредиент серверного каталога
 * и набор разрешённых действий над ним.
 */

data class CatalogIngredient (
    val id: Uuid,
    val name: String,
    val categoryCode: String,
    val categoryDisplayName: String,
    val assetKey: String?,
    val allowedActions: Set<String>
)

/** Содержит страницу ингредиентов и общее число записей. */
data class CatalogPage(val items: List<CatalogIngredient>, val total: Long)
