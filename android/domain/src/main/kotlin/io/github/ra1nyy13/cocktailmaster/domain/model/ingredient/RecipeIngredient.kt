package io.github.ra1nyy13.cocktailmaster.domain.model.ingredient

/** Строка состава с отдельным UUID и названием, сохранённым независимо от каталога. */
data class RecipeIngredient(
    val id: String,
    val catalogId: String?,
    val name: String,
    val quantity: IngredientQuantity,
    val origin: IngredientOrigin,
)

/** Происхождение строки состава в рамках конкретного рецепта. */
enum class IngredientOrigin { IMPORTED, USER_ADDED }
