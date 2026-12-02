package io.github.ra1nyy13.cocktailmaster.domain.model

import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.sameMeasureAs
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Проверяет снимки состава, шагов и правила сравнения значений. */
class DomainModelsTest {
    @Test
    internal fun canonicalizesFullUuid() {
        assertEquals("abcdabcd-0000-0000-0000-000000000001", InternalId.canonical("ABCDABCD-0000-0000-0000-000000000001"))
    }

    @Test
    internal fun rejectsShortOrPaddedUuid() {
        assertNull(InternalId.canonical("1-1-1-1-1"))
        assertNull(InternalId.canonical(" " + InternalId.generate()))
    }

    @Test
    internal fun comparesNumericValueAndUnit() {
        val a = IngredientQuantity.Measured(BigDecimal("30"), MeasurementUnit.ML)
        assertTrue(a.sameMeasureAs(a.copy(amount = BigDecimal("30.00"))))
        assertFalse(a.sameMeasureAs(a.copy(unit = MeasurementUnit.L)))
        assertFalse(a.sameMeasureAs(IngredientQuantity.OriginalText("30")))
    }

    @Test
    internal fun snapshotsCollections() {
        val id = "abcdabcd-0000-0000-0000-000000000001"
        val row = RecipeIngredient(id, null, "Лайм", IngredientQuantity.Unknown, IngredientOrigin.IMPORTED)
        val rows = mutableListOf(row)
        val step = PreparationStep.IngredientStep(id, IngredientAction.ADD)
        val steps = mutableListOf<PreparationStep>(step)
        val plan = PreparationPlan.StructuredPlan(steps)
        val recipe = CocktailRecipe(id, "Тест", RecipeSource.GEMINI, null, "Текст", null, rows, plan, null, null)

        rows.clear()
        steps.clear()

        assertEquals(listOf(row), recipe.ingredients)
        assertEquals(listOf(step), plan.steps)
        assertFailsWith<UnsupportedOperationException> { (recipe.ingredients as MutableList).clear() }
        assertFailsWith<UnsupportedOperationException> { (plan.steps as MutableList).clear() }
    }
}
