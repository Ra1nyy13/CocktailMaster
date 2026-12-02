package io.github.ra1nyy13.cocktailmaster.domain.usecase

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.fixture.external
import io.github.ra1nyy13.cocktailmaster.domain.fixture.generated
import io.github.ra1nyy13.cocktailmaster.domain.fixture.id
import io.github.ra1nyy13.cocktailmaster.domain.fixture.manual
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidationError
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Проверяет порядок действий, режимы смешивания и отклонение повреждённого плана. */
class PreparationSequenceUseCaseTest {
    private val build = BuildPreparationSequenceUseCase()

    private fun addSteps(recipe: CocktailRecipe): List<PreparationStep> =
        recipe.ingredients.map { PreparationStep.IngredientStep(it.id, IngredientAction.ADD) }

    private fun steps(recipe: CocktailRecipe): List<PreparationStep> =
        assertIs<DomainResult.Success<List<PreparationStep>>>(build(recipe)).data

    private fun assertInvalidPlan(recipe: CocktailRecipe) {
        val failure = assertIs<DomainResult.Failure>(build(recipe))
        assertContains(assertIs<DomainError.Validation>(failure.error).issues, RecipeValidationError.InvalidPreparationPlan)
    }

    @Test
    internal fun structuredPreservesExactOrder() {
        val recipe = generated()
        val original = assertIs<PreparationPlan.StructuredPlan>(recipe.plan)
        assertEquals(original.steps, steps(recipe))
    }

    @Test
    internal fun structuredPreservesSpecialActions() {
        val recipe = generated()
        val special =
            listOf(IngredientAction.MUDDLE, IngredientAction.SQUEEZE, IngredientAction.SLICE)
                .map { PreparationStep.IngredientStep(recipe.ingredients.first().id, it) }
        val original = assertIs<PreparationPlan.StructuredPlan>(recipe.plan)
        assertEquals(special + original.steps, steps(recipe.copy(plan = PreparationPlan.StructuredPlan(special + original.steps))))
    }

    @Test
    internal fun makesShakeSequence() {
        val recipe = manual().copy(method = PreparationMethod.SHAKE)
        assertEquals(addSteps(recipe) + PreparationStep.MixingStep(MixingMethod.SHAKE), steps(recipe))
    }

    @Test
    internal fun makesStirSequence() {
        val recipe = manual().copy(method = PreparationMethod.STIR)
        assertEquals(addSteps(recipe) + PreparationStep.MixingStep(MixingMethod.STIR), steps(recipe))
    }

    @Test
    internal fun buildNeedsNoMixing() {
        val recipe = manual()
        assertEquals(addSteps(recipe), steps(recipe))
    }

    @Test
    internal fun unknownExternalMethodNeedsNoMixing() {
        val recipe = external()
        assertEquals(null, recipe.method)
        assertEquals(addSteps(recipe), steps(recipe))
    }

    @Test
    internal fun preservesOrderAndOriginalMeasures() {
        val original = external()
        val reordered = original.copy(ingredients = original.ingredients.reversed())
        assertEquals(addSteps(reordered), steps(reordered))
        assertEquals(original.ingredients, reordered.ingredients.reversed())
    }

    @Test
    internal fun rejectsDanglingReference() {
        val recipe = generated()
        val original = assertIs<PreparationPlan.StructuredPlan>(recipe.plan)
        val dangling = PreparationStep.IngredientStep(id(333), IngredientAction.SQUEEZE)
        assertInvalidPlan(recipe.copy(plan = PreparationPlan.StructuredPlan(original.steps + dangling)))
    }

    @Test
    internal fun rejectsUnexpectedMixing() {
        val recipe = generated().copy(method = PreparationMethod.BUILD)
        assertInvalidPlan(recipe)
    }

    @Test
    internal fun rejectsMissingRequiredMixing() {
        val recipe = generated()
        assertInvalidPlan(recipe.copy(plan = PreparationPlan.StructuredPlan(addSteps(recipe))))
    }

    @Test
    internal fun rejectsDuplicateAdd() {
        val recipe = generated()
        val original = assertIs<PreparationPlan.StructuredPlan>(recipe.plan)
        assertInvalidPlan(recipe.copy(plan = PreparationPlan.StructuredPlan(original.steps + original.steps.first())))
    }

    @Test
    internal fun rejectsStructuredPlanForManualRecipe() {
        val recipe = manual()
        val structured = recipe.copy(plan = PreparationPlan.StructuredPlan(addSteps(recipe)))
        assertInvalidPlan(structured)
    }

    @Test
    internal fun rejectsPreparationWithoutEnoughIngredients() {
        val recipe = manual().copy(ingredients = emptyList())
        val failure = assertIs<DomainResult.Failure>(build(recipe))
        assertContains(assertIs<DomainError.Validation>(failure.error).issues, RecipeValidationError.NotEnoughIngredients)
    }
}
