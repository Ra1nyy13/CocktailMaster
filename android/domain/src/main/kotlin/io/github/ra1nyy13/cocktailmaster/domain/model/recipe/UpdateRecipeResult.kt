package io.github.ra1nyy13.cocktailmaster.domain.model.recipe

// Успешные исходы редактирования локального рецепта.
sealed interface UpdateRecipeResult {
    // Записан обновленный рецепт, возвращены признаки значимых изменений.
    data class Updated(
        val edit: RecipeEditResult,
    ) : UpdateRecipeResult

    // Введенные данные эквивалентны сохраненным. Выполнено только чтение.
    data class Unchanged(
        val recipe: CocktailRecipe,
    ) : UpdateRecipeResult
}
