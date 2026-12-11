package io.github.ra1nyy13.cocktailmaster.presentation.editor

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEdits
import java.math.BigDecimal

/** Хранит незавершённый текстовый ввод независимо от сохранённого снимка рецепта. */
internal data class RecipeEditorForm(
    val name: String = "",
    val ingredients: List<IngredientInput> = emptyList(),
    val method: PreparationMethod? = null,
    val instructions: String = "",
) {
    /** Собирает поля для доменной проверки и сохраняет текущее изображение. */
    fun toEdits(imageUrl: String?): RecipeEdits = RecipeEdits(name, instructions, method, ingredients.map(IngredientInput::toRow), imageUrl)

    companion object {
        /** Восстанавливает поля формы из локального снимка. */
        fun from(recipe: CocktailRecipe): RecipeEditorForm =
            RecipeEditorForm(recipe.name, recipe.ingredients.map(IngredientInput::from), recipe.method, recipe.instructions)
    }
}

/** Поля строки состава и исходная мера, пока пользователь не перешёл к точному количеству. */
internal data class IngredientInput(
    val id: String,
    val catalogId: String?,
    val name: String,
    val origin: IngredientOrigin = IngredientOrigin.USER_ADDED,
    val amount: String = "",
    val unit: MeasurementUnit = MeasurementUnit.ML,
    val preservedMeasure: IngredientQuantity? = null,
) {
    /** Передаёт пустой и нечисловой ввод валидатору как недопустимое количество. */
    fun toRow(): RecipeIngredient {
        val quantity =
            preservedMeasure ?: IngredientQuantity.Measured(amount.trim().replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO, unit)
        return RecipeIngredient(id, catalogId, name, quantity, origin)
    }

    companion object {
        /** Сохраняет происхождение и исходную меру строки. */
        fun from(row: RecipeIngredient): IngredientInput {
            val input = IngredientInput(row.id, row.catalogId, row.name, row.origin)
            return when (val quantity = row.quantity) {
                is IngredientQuantity.Measured -> input.copy(amount = quantity.amount.toString().replace('.', ','), unit = quantity.unit)
                is IngredientQuantity.OriginalText, IngredientQuantity.Unknown -> input.copy(preservedMeasure = quantity)
            }
        }
    }
}
