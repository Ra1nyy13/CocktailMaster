package io.github.ra1nyy13.cocktailmaster.domain.usecase

import app.cash.turbine.test
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeSavedRecipeRepository
import io.github.ra1nyy13.cocktailmaster.domain.fixture.amount
import io.github.ra1nyy13.cocktailmaster.domain.fixture.external
import io.github.ra1nyy13.cocktailmaster.domain.fixture.generated
import io.github.ra1nyy13.cocktailmaster.domain.fixture.loadImport
import io.github.ra1nyy13.cocktailmaster.domain.fixture.manual
import io.github.ra1nyy13.cocktailmaster.domain.fixture.row
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEditResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEdits
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.UpdateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.AddToFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.CreateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.DeleteRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.UpdateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidationError
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Проверяет локальное редактирование и сохранение или сброс структурированных шагов. */
class UpdateRecipeUseCaseTest {
    private val repository = FakeSavedRecipeRepository()
    private val clock = Clock.fixed(Instant.ofEpochMilli(1000), ZoneOffset.UTC)
    private val add = AddToFavoritesUseCase(repository, clock)
    private val create = CreateRecipeUseCase(repository, clock)
    private val get = GetSavedRecipeUseCase(repository)
    private val update = UpdateRecipeUseCase(repository)
    private val delete = DeleteRecipeUseCase(repository)

    private suspend fun saved(recipe: CocktailRecipe) = assertIs<DomainResult.Success<CocktailRecipe>>(get(recipe.id)).data

    private suspend fun persist(recipe: CocktailRecipe): CocktailRecipe {
        val result =
            if (recipe.source == RecipeSource.MANUAL) create(recipe.id, RecipeEdits.from(recipe)) else add(loadImport(recipe))
        return assertIs<CreateRecipeResult.Created>(assertIs<DomainResult.Success<CreateRecipeResult>>(result).data).recipe
    }

    private suspend fun applyEdit(
        recipe: CocktailRecipe,
        edits: RecipeEdits,
    ): RecipeEditResult {
        val result = assertIs<DomainResult.Success<UpdateRecipeResult>>(update(recipe, edits)).data
        val edit = assertIs<UpdateRecipeResult.Updated>(result).edit
        assertEquals(edit.recipe, saved(recipe))
        return edit
    }

    private suspend fun invalidate(
        review: Boolean = true,
        change: (RecipeEdits) -> RecipeEdits,
    ) {
        val original = persist(generated(size = 3))
        val edits = change(RecipeEdits.from(original))
        val result = applyEdit(original, edits)
        assertTrue(result.planInvalidated)
        assertEquals(review, result.shouldReviewInstructions)
        assertEquals(original.instructions, result.recipe.instructions)
        assertEquals(PreparationPlan.SequentialPlan, result.recipe.plan)
    }

    @Test
    internal fun editsManualRecipe() =
        runTest {
            val original = persist(manual())
            val edit = applyEdit(original, RecipeEdits.from(original).copy(instructions = "Новая инструкция"))
            assertEquals(original.copy(instructions = "Новая инструкция"), edit.recipe)
            assertFalse(edit.shouldReviewInstructions)
        }

    @Test
    internal fun preservesMetadataAndImportedMeasures() =
        runTest {
            val original = persist(external())
            val edit = applyEdit(original, RecipeEdits.from(original).copy(name = "Локальный вариант"))
            assertEquals(original.copy(name = "Локальный вариант"), edit.recipe)
            assertEquals(original.id, edit.recipe.id)
            assertEquals(RecipeSource.THECOCKTAILDB, edit.recipe.source)
            assertEquals(original.sourceRecipeId, edit.recipe.sourceRecipeId)
            assertEquals(original.savedAt, edit.recipe.savedAt)
            assertEquals(original.ingredients, edit.recipe.ingredients)
            assertNull(edit.recipe.method)
        }

    @Test
    internal fun editsGeminiNameWithoutInvalidating() =
        runTest {
            val original = persist(generated())
            val edit = applyEdit(original, RecipeEdits.from(original).copy(name = "Новое имя"))
            assertEquals(original.plan, edit.recipe.plan)
            assertFalse(edit.planInvalidated)
        }

    @Test
    internal fun editsGeminiInstructionsWithoutInvalidating() =
        runTest {
            val original = persist(generated())
            val edit = applyEdit(original, RecipeEdits.from(original).copy(instructions = "Новая инструкция"))
            assertEquals(original.plan, edit.recipe.plan)
            assertFalse(edit.planInvalidated)
        }

    @Test
    internal fun editsGeminiImageWithoutInvalidating() =
        runTest {
            val original = persist(generated())
            val edit = applyEdit(original, RecipeEdits.from(original).copy(imageUrl = "https://example.test/new.png"))
            assertEquals(original.plan, edit.recipe.plan)
            assertFalse(edit.planInvalidated)
        }

    @Test
    internal fun changesQuantity() =
        runTest {
            invalidate { edits ->
                edits.copy(
                    ingredients =
                        listOf(edits.ingredients[0].copy(quantity = amount("35"))) + edits.ingredients.drop(1),
                )
            }
        }

    @Test
    internal fun changesUnit() =
        runTest {
            invalidate { edits ->
                val first = edits.ingredients.first().copy(quantity = amount("0.03").copy(unit = MeasurementUnit.L))
                edits.copy(ingredients = listOf(first) + edits.ingredients.drop(1))
            }
        }

    @Test
    internal fun addsIngredient() =
        runTest {
            invalidate { edits -> edits.copy(ingredients = edits.ingredients + row(20)) }
        }

    @Test
    internal fun removesIngredient() =
        runTest {
            invalidate { edits -> edits.copy(ingredients = edits.ingredients.dropLast(1)) }
        }

    @Test
    internal fun replacesIngredient() =
        runTest {
            invalidate { edits -> edits.copy(ingredients = listOf(row(20)) + edits.ingredients.drop(1)) }
        }

    @Test
    internal fun reordersIngredients() =
        runTest {
            invalidate { edits -> edits.copy(ingredients = edits.ingredients.reversed()) }
        }

    @Test
    internal fun changesMethod() =
        runTest {
            invalidate(review = false) { edits -> edits.copy(method = PreparationMethod.BUILD) }
        }

    @Test
    internal fun scaleChangeIsUnchangedAndDoesNotWrite() =
        runTest {
            val original = persist(generated())
            val edits =
                RecipeEdits.from(original).copy(
                    ingredients =
                        listOf(original.ingredients.first().copy(quantity = amount("30.0"))) + original.ingredients.drop(1),
                )
            assertEquals(DomainResult.Success(UpdateRecipeResult.Unchanged(original)), update(original, edits))
            assertEquals(0, repository.updateCalls)
            assertEquals(original, saved(original))
        }

    @Test
    internal fun retainsSequentialAfterLaterEdits() =
        runTest {
            val original = persist(generated())
            val first = applyEdit(original, RecipeEdits.from(original).copy(method = PreparationMethod.STIR)).recipe
            val second = applyEdit(first, RecipeEdits.from(first).copy(method = original.method))
            assertEquals(PreparationPlan.SequentialPlan, second.recipe.plan)
            assertFalse(second.planInvalidated)
        }

    @Test
    internal fun rejectsNewUnknownWithoutWriting() =
        runTest {
            val original = persist(external())
            val edits =
                RecipeEdits
                    .from(
                        original,
                    ).copy(ingredients = original.ingredients + row(40).copy(quantity = IngredientQuantity.Unknown))
            val error = assertIs<DomainError.Validation>(assertIs<DomainResult.Failure>(update(original, edits)).error)
            assertContains(error.issues, RecipeValidationError.QuantityRequired(2))
            assertEquals(0, repository.updateCalls)
            assertEquals(original, saved(original))
        }

    @Test
    internal fun rejectsInvalidIdBeforeRead() =
        runTest {
            val original = manual(identifier = "wrong")
            assertIs<DomainError.Validation>(assertIs<DomainResult.Failure>(update(original, RecipeEdits.from(original))).error)
            assertEquals(0, repository.reads)
        }

    @Test
    internal fun missingRecipeIsNotInserted() =
        runTest {
            val recipe = manual()
            assertEquals(DomainResult.Failure(DomainError.NotFound), update(recipe, RecipeEdits.from(recipe)))
            assertEquals(0, repository.writes)
        }

    @Test
    internal fun deletionBetweenReadAndWriteDoesNotRecreate() =
        runTest {
            val original = persist(manual())
            repository.beforeUpdate = { delete(original.id) }
            assertEquals(
                DomainResult.Failure(DomainError.NotFound),
                update(original, RecipeEdits.from(original).copy(name = "Изменение")),
            )
            assertEquals(DomainResult.Failure(DomainError.NotFound), get(original.id))
        }

    @Test
    internal fun writeConflictProtectsNewerVersion() =
        runTest {
            val original = persist(generated())
            val newerEdits = RecipeEdits.from(original).copy(method = PreparationMethod.STIR)
            repository.beforeUpdate = {
                repository.beforeUpdate = {}
                applyEdit(original, newerEdits)
            }
            assertEquals(
                DomainResult.Failure(DomainError.WriteConflict),
                update(original, RecipeEdits.from(original).copy(name = "Старые сведения")),
            )
            assertEquals(PreparationMethod.STIR, saved(original).method)
            assertEquals(PreparationPlan.SequentialPlan, saved(original).plan)
        }

    @Test
    internal fun rejectsEditsFromSecondFormAfterFirstSaves() =
        runTest {
            val recipe = persist(manual())
            val first = saved(recipe)
            val second = saved(recipe)
            val updated = applyEdit(first, RecipeEdits.from(first).copy(name = "Название из первой формы"))
            val staleEdits = RecipeEdits.from(second).copy(instructions = "Инструкция из второй формы")

            assertEquals(DomainResult.Failure(DomainError.WriteConflict), update(second, staleEdits))

            assertEquals(updated.recipe, saved(recipe))
            assertEquals(1, repository.updateCalls)
        }

    @Test
    internal fun reportsConflictForUnchangedStaleForm() =
        runTest {
            val original = persist(manual())
            applyEdit(original, RecipeEdits.from(original).copy(name = "Новое название"))

            assertEquals(DomainResult.Failure(DomainError.WriteConflict), update(original, RecipeEdits.from(original)))
            assertEquals(1, repository.updateCalls)
        }

    @Test
    internal fun propagatesStorageFailureFromRead() =
        runTest {
            repository.readError = DomainError.Storage
            assertEquals(DomainResult.Failure(DomainError.Storage), update(manual(), RecipeEdits.from(manual())))
            assertEquals(0, repository.updateCalls)
        }

    @Test
    internal fun propagatesStorageFailureFromWrite() =
        runTest {
            val original = persist(generated())
            repository.writeError = DomainError.Storage
            assertEquals(
                DomainResult.Failure(DomainError.Storage),
                update(original, RecipeEdits.from(original).copy(name = "Изменение")),
            )
            assertEquals(original, saved(original))
        }
}
