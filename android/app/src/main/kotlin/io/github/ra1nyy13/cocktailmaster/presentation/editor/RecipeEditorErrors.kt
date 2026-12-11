package io.github.ra1nyy13.cocktailmaster.presentation.editor

import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidationError
import io.github.ra1nyy13.cocktailmaster.domain.validation.ValidationIssue

/** Ошибки полей формы и строк, привязанных к собственным UUID. */
internal data class RecipeEditorErrors(
    val name: Boolean = false,
    val method: Boolean = false,
    val instructions: Boolean = false,
    val ingredients: Boolean = false,
    val rows: Map<String, IngredientErrors> = emptyMap(),
) {
    /** Снимает ошибки исправленных полей и оставляет ошибки переставленных строк на их UUID. */
    fun afterEdit(
        before: RecipeEditorForm,
        after: RecipeEditorForm,
    ): RecipeEditorErrors {
        val oldRows = before.ingredients.associateBy { it.id }
        return copy(
            name = name && before.name == after.name,
            method = method && before.method == after.method,
            instructions = instructions && before.instructions == after.instructions,
            ingredients = ingredients && before.ingredients.size == after.ingredients.size,
            rows =
                after.ingredients
                    .mapNotNull { row ->
                        val errors = rows[row.id] ?: return@mapNotNull null
                        row.id to errors.copy(quantity = errors.quantity && oldRows[row.id] == row)
                    }.toMap(),
        )
    }

    companion object {
        /** Преобразует индексы доменного валидатора в идентификаторы строк отправленного снимка. */
        fun from(
            issues: List<ValidationIssue>,
            rows: List<IngredientInput>,
        ): RecipeEditorErrors {
            val rowErrors = mutableMapOf<String, IngredientErrors>()

            fun rowError(
                index: Int?,
                quantity: Boolean,
            ) {
                val id = index?.let { rows.getOrNull(it)?.id } ?: return
                val current = rowErrors[id] ?: IngredientErrors()
                rowErrors[id] = if (quantity) current.copy(quantity = true) else current.copy(product = true)
            }
            for (issue in issues) {
                when (issue) {
                    is RecipeValidationError.EmptyIngredientName -> rowError(issue.index, quantity = false)
                    is RecipeValidationError.InvalidIngredientOrigin -> rowError(issue.index, quantity = false)
                    is RecipeValidationError.DuplicateIngredientId -> rowError(issue.index, quantity = false)
                    is RecipeValidationError.InvalidId -> rowError(issue.index, quantity = false)
                    is RecipeValidationError.InvalidQuantity -> rowError(issue.index, quantity = true)
                    is RecipeValidationError.QuantityRequired -> rowError(issue.index, quantity = true)
                    else -> Unit
                }
            }
            return RecipeEditorErrors(
                name = RecipeValidationError.EmptyRecipeName in issues,
                method = RecipeValidationError.PreparationMethodRequired in issues,
                instructions = RecipeValidationError.EmptyInstructions in issues,
                ingredients = RecipeValidationError.NotEnoughIngredients in issues,
                rows = rowErrors,
            )
        }
    }
}

/** Различает ошибку продукта и ошибку меры в одной строке формы. */
internal data class IngredientErrors(
    val product: Boolean = false,
    val quantity: Boolean = false,
)
