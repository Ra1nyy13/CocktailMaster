package io.github.ra1nyy13.cocktailmaster.data.local

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class RecipeStorageMapperTest {
    @ParameterizedTest
    @EnumSource(RecipeSource::class)
    fun preservesExactDomainSnapshot(source: RecipeSource) {
        val original = storedSample(source)
        val stored = original.toStoredRecipe()
        assertEquals(original, stored.toDomainRecipe())
        if (source != RecipeSource.THECOCKTAILDB) {
            assertEquals(listOf("30.00", "1E+3"), stored.ingredients.map { it.amount })
        }
        assertEquals(source == RecipeSource.GEMINI, stored.steps.isNotEmpty())
    }

    @Test
    fun restoresEditedGeminiWithSequentialPlan() {
        val original = storedSample(RecipeSource.GEMINI)
        val revised = original.ingredients.first().copy(catalogId = null, origin = IngredientOrigin.USER_ADDED)
        val edited = original.copy(ingredients = listOf(revised, original.ingredients.last()), plan = PreparationPlan.SequentialPlan)
        assertEquals(edited, edited.toStoredRecipe().toDomainRecipe())
    }

    @Test
    fun detectsCorruptQuantitiesAndPositions() {
        val stored = storedSample().toStoredRecipe()
        val first = stored.ingredients.first()
        for (invalid in listOf(
            first.copy(amount = "broken"),
            first.copy(amount = "0"),
            first.copy(unit = "UNKNOWN_UNIT"),
            first.copy(originalText = "extra"),
            first.copy(quantityType = "UNKNOWN"),
            first.copy(position = 1),
            first.copy(recipeId = storedId(99)),
        )) {
            assertFailsWith<InvalidStoredRecipe> { stored.copy(ingredients = listOf(invalid, stored.ingredients.last())).toDomainRecipe() }
        }
    }

    @Test
    fun detectsCorruptStepTypesReferencesAndMetadata() {
        val stored = storedSample(RecipeSource.GEMINI).toStoredRecipe()
        val first = stored.steps.first()
        for (invalid in listOf(
            first.copy(stepType = "UNKNOWN"),
            first.copy(action = "UNKNOWN"),
            first.copy(mixingMethod = "STIR"),
            first.copy(recipeIngredientId = storedId(99)),
            first.copy(position = 4),
        )) {
            assertFailsWith<InvalidStoredRecipe> { stored.copy(steps = listOf(invalid) + stored.steps.drop(1)).toDomainRecipe() }
        }
        for (invalid in listOf(
            stored.recipe.copy(planType = "SEQUENTIAL"),
            stored.recipe.copy(source = "UNKNOWN"),
            stored.recipe.copy(sourceRecipeId = "unexpected"),
            stored.recipe.copy(method = "UNKNOWN"),
        )) {
            assertFailsWith<InvalidStoredRecipe> { stored.copy(recipe = invalid).toDomainRecipe() }
        }
    }

    @Test
    fun rejectsUnsavedRecipe() {
        assertFailsWith<InvalidStoredRecipe> { storedSample(savedAt = null).toStoredRecipe() }
    }
}
