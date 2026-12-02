package io.github.ra1nyy13.cocktailmaster.domain.validation

/** Ошибки рецепта с индексом строки там, где результат относится к конкретному ингредиенту. */
sealed interface RecipeValidationError : ValidationIssue {
    /** Название отсутствует. */
    data object EmptyRecipeName : RecipeValidationError

    /** Инструкция отсутствует. */
    data object EmptyInstructions : RecipeValidationError

    /** Рецепт содержит меньше двух строк. */
    data object NotEnoughIngredients : RecipeValidationError

    /** Название ингредиента отсутствует. */
    data class EmptyIngredientName(
        val index: Int,
    ) : RecipeValidationError

    /** Число неположительное или оригинальная текстовая мера пуста. */
    data class InvalidQuantity(
        val index: Int,
    ) : RecipeValidationError

    /** Операция требует числового количества либо сохранения исходной импортированной меры. */
    data class QuantityRequired(
        val index: Int,
    ) : RecipeValidationError

    /** Требуется известный метод приготовления. */
    data object PreparationMethodRequired : RecipeValidationError

    /** Указывает, какой вид идентификатора не соответствует полному формату UUID. */
    enum class IdField { RECIPE, INGREDIENT, CATALOG }

    /** Невалидный UUID рецепта либо строки состава или каталога. */
    data class InvalidId(
        val field: IdField,
        val index: Int? = null,
    ) : RecipeValidationError

    /** Индекс строки с уже встречавшимся UUID. */
    data class DuplicateIngredientId(
        val index: Int,
    ) : RecipeValidationError

    /** Происхождение или идентичность строки не соответствует операции. */
    data class InvalidIngredientOrigin(
        val index: Int,
    ) : RecipeValidationError

    /** Внешний идентификатор отсутствует или изменён. */
    data object InvalidSourceRecipeId : RecipeValidationError

    /** Источник рецепта не соответствует операции. */
    data object InvalidSource : RecipeValidationError

    /** Изменены внутренний ID или дата первого сохранения. */
    data object ImmutableMetadata : RecipeValidationError

    /** Режим плана, ссылка на строку или операция смешивания невалидны. */
    data object InvalidPreparationPlan : RecipeValidationError

    /** Ответ генерации нарушает ограничения на каталоговые ингредиенты или состояние сохранения. */
    data object InvalidGeneratedIngredients : RecipeValidationError
}
