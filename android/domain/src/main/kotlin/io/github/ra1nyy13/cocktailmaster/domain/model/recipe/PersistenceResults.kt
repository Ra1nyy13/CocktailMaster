package io.github.ra1nyy13.cocktailmaster.domain.model.recipe

/** Два успешных исхода атомарного создания рецепта. */
sealed interface CreateRecipeResult {
    /** Создана новая запись. */
    data class Created(
        val recipe: CocktailRecipe,
    ) : CreateRecipeResult

    /** Возвращена существующая запись со всеми локальными правками. */
    data class AlreadyExists(
        val recipe: CocktailRecipe,
    ) : CreateRecipeResult
}

/** Исход операции записи в локальном хранилище по исходному снимку. */
enum class RecipeWriteStatus { UPDATED, MISSING, CONFLICT }

/** Итог локального удаления рецепта. */
enum class DeleteRecipeResult { DELETED, ALREADY_ABSENT }
