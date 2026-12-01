package domain.model

import kotlin.uuid.Uuid

/** Строка рецепта с отдельным идентификатором и ссылкой на каталог. */
data class RecipeIngredient(val id: Uuid, val catalogId: Uuid, val name: String, val quantity: IngredientQuantity)
