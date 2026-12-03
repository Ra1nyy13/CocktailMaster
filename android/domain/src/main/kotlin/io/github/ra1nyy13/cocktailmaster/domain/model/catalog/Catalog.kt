package io.github.ra1nyy13.cocktailmaster.domain.model.catalog

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction

/** Ингредиент серверного справочника с доступными действиями и ключом графики. */
data class CatalogIngredient(
    val id: String,
    val name: String,
    val category: IngredientCategory,
    val allowedActions: Set<IngredientAction>,
    val assetKey: String?,
)

/** Категория справочника со стабильным кодом и отображаемым названием. */
data class IngredientCategory(
    val code: String,
    val displayName: String,
)

/** Краткая карточка TheCocktailDB. Идентификатор относится к внешнему каталогу. */
data class CocktailPreview(
    val id: String,
    val name: String,
    val image: String?,
    val alcoholType: AlcoholType = AlcoholType.UNKNOWN,
)

/** Поиск по названию рецепта или по одному ингредиенту. */
enum class SearchMode { NAME, INGREDIENT }

/** Характеристика коктейля, предоставленная внешним каталогом. */
enum class AlcoholType { ALCOHOLIC, NON_ALCOHOLIC, OPTIONAL, UNKNOWN }

/** Условие самостоятельной начальной подборки каталога. */
enum class AlcoholFilter { ALL, ALCOHOLIC, NON_ALCOHOLIC }
