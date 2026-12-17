package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.IngredientCategory
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.repository.IngredientCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.RecipeGenerationRepository
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GenerateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GetIngredientsUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.PresentationPolicy

internal fun fixtureId(number: Int): String = "abcdef00-1234-4321-8765-" + number.toString(16).padStart(12, '0')

internal val ingredientList =
    listOf("Джин", "Лайм", "Мята", "Лимон", "Апельсин", "Тоник", "Розмарин", "Ром", "Содовая").mapIndexed { index, name ->
        val category =
            when (index) {
                1, 3, 4 -> IngredientCategory("FRUIT", "Фрукты")
                2, 6 -> IngredientCategory("HERB", "Зелень")
                else -> IngredientCategory("BASE", "Основа")
            }
        CatalogIngredient(
            fixtureId(index + 1),
            name,
            category,
            setOf(IngredientAction.ADD),
            listOf("gin", "lime", "mint").getOrNull(index),
        )
    }

internal fun recipeFixture(
    ids: List<String>,
    number: Int = 100,
): CocktailRecipe {
    val ingredients =
        ids.mapIndexed { index, id ->
            RecipeIngredient(
                fixtureId(200 + index),
                id,
                ingredientList.first { it.id.equals(id, ignoreCase = true) }.name,
                IngredientQuantity.Measured("30.00".toBigDecimal(), MeasurementUnit.ML),
                IngredientOrigin.IMPORTED,
            )
        }
    return CocktailRecipe(
        fixtureId(number),
        "Тестовый коктейль",
        RecipeSource.GEMINI,
        null,
        "Смешайте ингредиенты и встряхните.",
        PreparationMethod.SHAKE,
        ingredients,
        PreparationPlan.StructuredPlan(
            ingredients.map { PreparationStep.IngredientStep(it.id, IngredientAction.ADD) } +
                PreparationStep.MixingStep(MixingMethod.SHAKE),
        ),
        null,
        null,
    )
}

internal class ConstructorFixture(
    private val clock: ElapsedClock = ElapsedClock { 0 },
    private val presentation: PresentationPolicy = PresentationPolicy(false),
) {
    val sessions = RecipeSessionStore()
    var reads = 0
        private set
    val generations = mutableListOf<List<String>>()
    var load: suspend () -> DomainResult<List<CatalogIngredient>> = { DomainResult.Success(ingredientList) }
    var generate: suspend (List<String>) -> DomainResult<CocktailRecipe> = { DomainResult.Success(recipeFixture(it)) }

    val generationUseCase =
        GenerateRecipeUseCase(
            object : RecipeGenerationRepository {
                override suspend fun generate(ingredientIds: List<String>): DomainResult<CocktailRecipe> {
                    generations += ingredientIds
                    return this@ConstructorFixture.generate(ingredientIds)
                }
            },
        )

    val model by lazy(::newModel)

    fun newModel(): ConstructorViewModel =
        ConstructorViewModel(
            GetIngredientsUseCase(
                object : IngredientCatalogRepository {
                    override suspend fun getAll(): DomainResult<List<CatalogIngredient>> {
                        reads++
                        return load()
                    }

                    override suspend fun getById(id: String): DomainResult<CatalogIngredient?> =
                        error("Конструктор получает справочник одним запросом")
                },
            ),
            generationUseCase,
            sessions,
            clock,
            presentation = presentation,
        )
}
