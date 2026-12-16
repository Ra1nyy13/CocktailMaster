package io.github.ra1nyy13.cocktailmaster.domain.model.recipe

// Исходный снимок, проверенный при получении из каталога или при генерации.
// Адаптеры отвечают за соответствие строк исходному ответу.
// Редактор хранит этот снимок и передает пользовательские изменения отдельно через [RecipeEdits].
//
// Свойство `recipe`. Доступный для чтения снимок рецепта для просмотра и редактирования.
class ImportedRecipe internal constructor(
    val recipe: CocktailRecipe,
)
