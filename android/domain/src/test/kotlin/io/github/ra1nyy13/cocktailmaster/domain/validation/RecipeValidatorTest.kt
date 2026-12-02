package io.github.ra1nyy13.cocktailmaster.domain.validation

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.fixture.amount
import io.github.ra1nyy13.cocktailmaster.domain.fixture.external
import io.github.ra1nyy13.cocktailmaster.domain.fixture.generated
import io.github.ra1nyy13.cocktailmaster.domain.fixture.id
import io.github.ra1nyy13.cocktailmaster.domain.fixture.manual
import io.github.ra1nyy13.cocktailmaster.domain.fixture.row
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEditResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEdits
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.editRecipe
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Проверяет правила ручного ввода, импорта и редактирования по исходному снимку. */
class RecipeValidatorTest {
    private val validator = RecipeValidator()

    @Test
    internal fun acceptsManual() {
        assertTrue(validator.validateForManualCreation(manual()).isEmpty())
    }

    @Test
    internal fun reportsWhitespaceFieldsTogether() {
        val recipe = manual().copy(name = " ", instructions = " ", ingredients = listOf(row(10).copy(name = " ")))
        assertEquals(
            setOf(
                RecipeValidationError.EmptyRecipeName,
                RecipeValidationError.EmptyInstructions,
                RecipeValidationError.NotEnoughIngredients,
                RecipeValidationError.EmptyIngredientName(0),
            ),
            validator.validateForManualCreation(recipe).toSet(),
        )
    }

    @Test
    internal fun allowsNineRowsInManualRecipe() {
        assertTrue(validator.validateForManualCreation(manual().copy(ingredients = (10..18).map { row(it) })).isEmpty())
    }

    @Test
    internal fun rejectsZero() {
        assertContains(validator.validateForManualCreation(withMeasure(amount("0"))), RecipeValidationError.InvalidQuantity(0))
    }

    @Test
    internal fun rejectsNegative() {
        assertContains(validator.validateForManualCreation(withMeasure(amount("-1"))), RecipeValidationError.InvalidQuantity(0))
    }

    @Test
    internal fun allowsPreciseFraction() {
        assertTrue(validator.validateForManualCreation(withMeasure(amount("0.00000000001"))).isEmpty())
    }

    @Test
    internal fun rejectsUnknownForManual() {
        assertContains(
            validator.validateForManualCreation(withMeasure(IngredientQuantity.Unknown)),
            RecipeValidationError.QuantityRequired(0),
        )
    }

    @Test
    internal fun rejectsTextForManual() {
        assertContains(
            validator.validateForManualCreation(withMeasure(IngredientQuantity.OriginalText("1 dash"))),
            RecipeValidationError.QuantityRequired(0),
        )
    }

    @Test
    internal fun rejectsUnknownMethodForManual() {
        assertContains(validator.validateForManualCreation(manual().copy(method = null)), RecipeValidationError.PreparationMethodRequired)
    }

    @Test
    internal fun acceptsUnknownMethodAndMeasuresForExternal() {
        val recipe = external()
        assertTrue(validator.validateForImport(recipe).isEmpty())
        assertEquals(IngredientQuantity.Unknown, recipe.ingredients[0].quantity)
        assertEquals(IngredientQuantity.OriginalText("1 dash"), recipe.ingredients[1].quantity)
    }

    @Test
    internal fun rejectsBlankExternalMeasure() {
        val recipe = external()
        val imported = recipe.ingredients[0].copy(quantity = IngredientQuantity.OriginalText(" "))
        assertContains(
            validator.validateForImport(recipe.copy(ingredients = listOf(imported, recipe.ingredients[1]))),
            RecipeValidationError.InvalidQuantity(0),
        )
    }

    @Test
    internal fun rejectsMissingExternalId() {
        assertContains(validator.validateForImport(external(" ")), RecipeValidationError.InvalidSourceRecipeId)
    }

    @Test
    internal fun rejectsDuplicateRowIgnoringCase() {
        val recipe = manual().copy(ingredients = listOf(row(10), row(10).copy(id = id(10).uppercase())))
        assertContains(validator.validateForManualCreation(recipe), RecipeValidationError.DuplicateIngredientId(1))
    }

    @Test
    internal fun rejectsShortIngredientAndCatalogIds() {
        val recipe = manual().copy(ingredients = listOf(row(10, "foo").copy(id = "1-1-1-1-1"), row(11)))
        val issues = validator.validateForManualCreation(recipe)
        assertContains(issues, RecipeValidationError.InvalidId(RecipeValidationError.IdField.INGREDIENT, 0))
        assertContains(issues, RecipeValidationError.InvalidId(RecipeValidationError.IdField.CATALOG, 0))
    }

    @Test
    internal fun rejectsNewUnknownRow() {
        val original = external()
        val edited = original.copy(ingredients = original.ingredients + row(12).copy(quantity = IngredientQuantity.Unknown))
        assertContains(validator.validateForUpdate(original, edited), RecipeValidationError.QuantityRequired(2))
    }

    @Test
    internal fun rejectsSpoofedImportedRow() {
        val original = external()
        val spoof = row(12, origin = IngredientOrigin.IMPORTED).copy(quantity = IngredientQuantity.Unknown)
        assertContains(
            validator.validateForUpdate(original, original.copy(ingredients = original.ingredients + spoof)),
            RecipeValidationError.InvalidIngredientOrigin(2),
        )
    }

    @Test
    internal fun rejectsReplacingProductUnderExistingId() {
        val original = external()
        val replaced = original.ingredients.first().copy(name = "Другой продукт")
        assertContains(
            validator.validateForUpdate(original, original.copy(ingredients = listOf(replaced, original.ingredients.last()))),
            RecipeValidationError.InvalidIngredientOrigin(0),
        )
    }

    @Test
    internal fun allowsReplacementWithNewIdAndKnownMeasure() {
        val original = external()
        val updated = original.copy(ingredients = listOf(row(12), original.ingredients.last()))
        assertTrue(validator.validateForUpdate(original, updated).isEmpty())
    }

    @Test
    internal fun preservesExternalTextInsteadOfInventingAnotherMeasure() {
        val original = external()
        val altered = original.ingredients.last().copy(quantity = IngredientQuantity.OriginalText("2 dashes"))
        assertContains(
            validator.validateForUpdate(original, original.copy(ingredients = listOf(original.ingredients.first(), altered))),
            RecipeValidationError.QuantityRequired(1),
        )
    }

    @Test
    internal fun comparesMeasuresWithoutScale() {
        val original = generated()
        val changed = original.ingredients.first().copy(quantity = amount("30.000"))
        val edits = RecipeEdits.from(original).copy(ingredients = listOf(changed, original.ingredients.last()))
        val result = assertIs<DomainResult.Success<*>>(editRecipe(original, edits)).data
        val change = assertIs<RecipeEditResult>(result)
        assertFalse(change.changed)
        assertFalse(change.planInvalidated)
        assertEquals(original, change.recipe)
    }

    @Test
    internal fun invalidatesUnsavedGeneratedPlanAfterChangingQuantity() {
        val original = generated()
        val changed = original.ingredients.first().copy(quantity = amount("31"))
        val edits = RecipeEdits.from(original).copy(ingredients = listOf(changed, original.ingredients.last()))
        val result = assertIs<DomainResult.Success<RecipeEditResult>>(editRecipe(original, edits)).data
        assertTrue(result.planInvalidated)
        assertTrue(result.shouldReviewInstructions)
        assertEquals(PreparationPlan.SequentialPlan, result.recipe.plan)
        assertEquals(original.instructions, result.recipe.instructions)
        assertTrue(validator.validateForImport(result.recipe).isEmpty())
    }

    @Test
    internal fun rejectsAnyExternalIdForManualRecipe() {
        for (externalId in listOf("", " ", "12345")) {
            val errors = validator.validateForManualCreation(manual(sourceRecipeId = externalId))
            assertEquals(listOf(RecipeValidationError.InvalidSourceRecipeId), errors)
        }
    }

    @Test
    internal fun rejectsExternalIdForGeminiRegardlessOfPlan() {
        val generated = generated(sourceRecipeId = "external-id")
        val edited = generated.copy(plan = PreparationPlan.SequentialPlan)
        for (recipe in listOf(generated, edited)) {
            assertEquals(listOf(RecipeValidationError.InvalidSourceRecipeId), validator.validateForImport(recipe))
            assertEquals(listOf(RecipeValidationError.InvalidSourceRecipeId), validator.validateForUpdate(recipe, recipe))
        }
    }

    @Test
    internal fun rejectsExternalIdInOriginalGeneration() {
        val recipe = generated(sourceRecipeId = "external-id")
        val selection = recipe.ingredients.map { requireNotNull(it.catalogId) }.toSet()
        assertEquals(listOf(RecipeValidationError.InvalidSourceRecipeId), validator.validateGenerated(recipe, selection))
    }

    private fun withMeasure(quantity: IngredientQuantity): CocktailRecipe =
        manual().copy(ingredients = listOf(row(10).copy(quantity = quantity), row(11)))
}
