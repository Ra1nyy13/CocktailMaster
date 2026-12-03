package io.github.ra1nyy13.cocktailmaster.data.mapper

import io.github.ra1nyy13.cocktailmaster.data.fixture.generatedJson
import io.github.ra1nyy13.cocktailmaster.data.fixture.id
import io.github.ra1nyy13.cocktailmaster.data.fixture.selectedIds
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.GeneratedRecipeDto
import io.github.ra1nyy13.cocktailmaster.data.remote.network.InvalidPayload
import io.github.ra1nyy13.cocktailmaster.data.remote.network.networkJson
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import kotlinx.serialization.SerializationException
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class GeneratedRecipeMapperTest {
    @Test
    fun preservesIdentityOrderAndPrecision() {
        val recipe = decode(generatedJson()).toDomain()
        assertEquals(id(50), recipe.id)
        assertEquals(RecipeSource.GEMINI, recipe.source)
        assertNull(recipe.savedAt)
        assertNull(recipe.imageUrl)
        assertNull(recipe.sourceRecipeId)
        assertEquals(listOf(id(51), id(52)), recipe.ingredients.map { it.id })
        assertEquals(selectedIds, recipe.ingredients.map { it.catalogId })
        assertTrue(recipe.ingredients.all { it.origin == IngredientOrigin.IMPORTED })
        assertEquals(BigDecimal("30.123456789012345678901"), assertIs<IngredientQuantity.Measured>(recipe.ingredients[0].quantity).amount)
        val steps = assertIs<PreparationPlan.StructuredPlan>(recipe.plan).steps
        assertEquals(
            listOf(
                PreparationStep.IngredientStep(id(52), IngredientAction.SQUEEZE),
                PreparationStep.IngredientStep(id(51), IngredientAction.ADD),
                PreparationStep.IngredientStep(id(52), IngredientAction.ADD),
                PreparationStep.MixingStep(MixingMethod.STIR),
            ),
            steps,
        )
    }

    @ParameterizedTest
    @ValueSource(strings = ["1", "3e-4", "1.25E+7", "0.000000000001"])
    fun acceptsExactNumbers(value: String) {
        val amount = decode(generatedJson(value)).ingredients[0].quantity.amount
        assertEquals(BigDecimal(value), amount)
    }

    @ParameterizedTest
    @ValueSource(strings = ["\"30\"", "null", "NaN", "01", "1e9999999999999999999999", "{}"])
    fun rejectsNonJsonOrUnrepresentableNumbers(value: String) {
        assertFailsWith<SerializationException> { decode(generatedJson(value)) }
    }

    @ParameterizedTest
    @ValueSource(strings = ["ML", "L", "G", "PCS"])
    fun mapsKnownUnits(unit: String) {
        val measure = decode(generatedJson(unit = unit)).toDomain().ingredients[0].quantity
        assertEquals(MeasurementUnit.valueOf(unit), assertIs<IngredientQuantity.Measured>(measure).unit)
    }

    @ParameterizedTest
    @ValueSource(strings = ["STRUCTURED", "INGREDIENT", "MIXING", "GEMINI", "ML"])
    fun rejectsUnknownDiscriminatorsAndEnums(token: String) {
        assertFailsWith<SerializationException> { decode(generatedJson().replace(token, "OTHER")) }
    }

    @Test
    fun rejectsNonPositiveAmountBeforeDomain() {
        assertFailsWith<InvalidPayload> { decode(generatedJson("0")).toDomain() }
    }

    private fun decode(json: String): GeneratedRecipeDto = networkJson.decodeFromString(json)
}
