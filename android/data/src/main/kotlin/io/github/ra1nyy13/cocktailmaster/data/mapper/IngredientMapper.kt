package io.github.ra1nyy13.cocktailmaster.data.mapper

import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.IngredientDto
import io.github.ra1nyy13.cocktailmaster.data.remote.network.InvalidPayload
import io.github.ra1nyy13.cocktailmaster.data.remote.network.expectPayload
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.IngredientCategory
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction

internal fun IngredientDto.toDomain(): CatalogIngredient {
    val canonical = InternalId.canonical(id) ?: throw InvalidPayload()
    expectPayload(name.isNotBlank() && category.code.isNotBlank() && category.displayName.isNotBlank())
    expectPayload(assetKey == null || assetKey.isNotBlank())
    val actions = allowedActions.map { IngredientAction.valueOf(it.name) }.toSet()
    expectPayload(IngredientAction.ADD in actions && actions.size == allowedActions.size)
    return CatalogIngredient(canonical, name, IngredientCategory(category.code, category.displayName), actions, assetKey)
}
