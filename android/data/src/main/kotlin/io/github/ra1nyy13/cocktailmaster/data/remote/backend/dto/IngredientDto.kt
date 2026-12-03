package io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class IngredientDto(
    val id: String,
    val name: String,
    val category: CategoryDto,
    val allowedActions: List<IngredientActionDto>,
    val assetKey: String?,
)

@Serializable
internal data class CategoryDto(
    val code: String,
    val displayName: String,
)

@Serializable
internal enum class IngredientActionDto { ADD, MUDDLE, SQUEEZE, SLICE }

@Serializable
internal data class IngredientPageDto(
    val items: List<IngredientDto>,
    val limit: Int,
    val offset: Long,
    val total: Long,
)
