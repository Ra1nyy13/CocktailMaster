package io.github.ra1nyy13.cocktailmaster.domain.usecase

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeGeneration
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeIngredientCatalog
import io.github.ra1nyy13.cocktailmaster.domain.fixture.amount
import io.github.ra1nyy13.cocktailmaster.domain.fixture.generated
import io.github.ra1nyy13.cocktailmaster.domain.fixture.id
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.IngredientCategory
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GenerateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GetIngredientsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame

/** Проверяет границы выбора и проверку ответа без сетевых вызовов. */
class ConstructorUseCasesTest {
    private val catalog = FakeIngredientCatalog()
    private val generation = FakeGeneration { DomainResult.Success(generated()) }
    private val generate = GenerateRecipeUseCase(generation)
    private val selected = listOf(id(100), id(101))

    private fun respond(recipe: CocktailRecipe) {
        generation.produce = { DomainResult.Success(recipe) }
    }

    @Test
    internal fun getsAllIngredients() =
        runTest {
            val item = CatalogIngredient(id(100), "Лайм", IngredientCategory("fruit", "Фрукты"), setOf(IngredientAction.ADD), null)
            catalog.response = DomainResult.Success(listOf(item))
            assertEquals(DomainResult.Success(listOf(item)), GetIngredientsUseCase(catalog)())
        }

    @Test
    internal fun acceptsEmptyIngredients() =
        runTest {
            assertEquals(DomainResult.Success(emptyList()), GetIngredientsUseCase(catalog)())
        }

    @Test
    internal fun propagatesCatalogFailure() =
        runTest {
            catalog.response = DomainResult.Failure(DomainError.Timeout)
            assertSame(catalog.response, GetIngredientsUseCase(catalog)())
        }

    @Test
    internal fun generatesWithTwoIds() =
        runTest {
            assertEquals(generated(), assertIs<DomainResult.Success<ImportedRecipe>>(generate(selected)).data.recipe)
            assertEquals(listOf(selected), generation.requests)
        }

    @Test
    internal fun generatesWithEightIds() =
        runTest {
            val recipe = generated(size = 8)
            respond(recipe)
            assertEquals(recipe, assertIs<DomainResult.Success<ImportedRecipe>>(generate((100..107).map(::id))).data.recipe)
        }

    @Test
    internal fun rejectsOneSelection() =
        runTest {
            assertEquals(
                DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.InvalidSelectionSize(1)))),
                generate(selected.take(1)),
            )
            assertEquals(0, generation.requests.size)
        }

    @Test
    internal fun rejectsNineSelections() =
        runTest {
            assertEquals(
                DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.InvalidSelectionSize(9)))),
                generate((100..108).map(::id)),
            )
            assertEquals(0, generation.requests.size)
        }

    @Test
    internal fun rejectsDuplicateSelectionIgnoringCase() =
        runTest {
            assertEquals(
                DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.DuplicateSelectedId(1)))),
                generate(listOf(selected.first(), selected.first().uppercase())),
            )
            assertEquals(0, generation.requests.size)
        }

    @Test
    internal fun rejectsMalformedUuid() =
        runTest {
            assertEquals(
                DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.InvalidSelectedId(0)))),
                generate(listOf("1-2-3-4-5", selected.last())),
            )
            assertEquals(0, generation.requests.size)
        }

    @Test
    internal fun acceptsSubsetWithoutChangingResponseIds() =
        runTest {
            val recipe = generated()
            respond(recipe)
            assertEquals(
                recipe,
                assertIs<DomainResult.Success<ImportedRecipe>>(generate(selected.map { it.uppercase() } + id(102))).data.recipe,
            )
            assertEquals(listOf(selected + id(102)), generation.requests)
        }

    @Test
    internal fun rejectsForeignCatalogId() =
        runTest {
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), generate(listOf(id(100), id(103))))
        }

    @Test
    internal fun rejectsDuplicateCatalogId() =
        runTest {
            val recipe = generated()
            respond(
                recipe.copy(
                    ingredients = listOf(recipe.ingredients.first(), recipe.ingredients.last().copy(catalogId = id(100).uppercase())),
                ),
            )
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), generate(selected))
        }

    @Test
    internal fun rejectsMissingAddStep() =
        runTest {
            val recipe = generated()
            val original = recipe.plan as PreparationPlan.StructuredPlan
            respond(recipe.copy(plan = PreparationPlan.StructuredPlan(original.steps.drop(1))))
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), generate(selected))
        }

    @Test
    internal fun rejectsMixedMethod() =
        runTest {
            val recipe = generated()
            val original = recipe.plan as PreparationPlan.StructuredPlan
            respond(
                recipe.copy(
                    plan = PreparationPlan.StructuredPlan(original.steps.dropLast(1) + PreparationStep.MixingStep(MixingMethod.STIR)),
                ),
            )
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), generate(selected))
        }

    @Test
    internal fun rejectsNonPositiveGeneratedAmount() =
        runTest {
            val recipe = generated()
            respond(recipe.copy(ingredients = listOf(recipe.ingredients.first().copy(quantity = amount("0")), recipe.ingredients.last())))
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), generate(selected))
        }

    @Test
    internal fun rejectsAlreadySavedGeneration() =
        runTest {
            respond(generated().copy(savedAt = 123))
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), generate(selected))
        }

    @Test
    internal fun permitsRepeatedGeneration() =
        runTest {
            val first = generated(n = 3)
            val second = generated(n = 4)
            respond(first)
            assertEquals(first, assertIs<DomainResult.Success<ImportedRecipe>>(generate(selected)).data.recipe)
            respond(second)
            assertEquals(second, assertIs<DomainResult.Success<ImportedRecipe>>(generate(selected)).data.recipe)
            assertEquals(listOf(selected, selected), generation.requests)
        }

    @Test
    internal fun propagatesRepositoryError() =
        runTest {
            val failure = DomainResult.Failure(DomainError.RateLimited(60))
            generation.produce = { failure }
            assertSame(failure, generate(selected))
        }

    @Test
    internal fun propagatesCancellation() =
        runTest {
            val cancellation = CancellationException("Тест отмены")
            generation.produce = { throw cancellation }
            assertSame(cancellation, assertFailsWith<CancellationException> { generate(selected) })
        }
}
