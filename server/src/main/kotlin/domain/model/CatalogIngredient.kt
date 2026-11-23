package com.cocktailmaster.domain.model

import kotlin.uuid.Uuid

/**
 * Представляет ингредиент серверного каталога
 * и набор разрешённых действий над ним.
 */

data class CatalogIngredient (
    val id: Uuid,
    val name: String,
    val categoryCode: String,
    val assetKey: String?,
    val allowedActions: Set<String>
)