package io.github.ra1nyy13.cocktailmaster.data.mapper

import io.github.ra1nyy13.cocktailmaster.data.fixture.details
import io.github.ra1nyy13.cocktailmaster.data.fixture.id
import io.github.ra1nyy13.cocktailmaster.data.fixture.preview
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.dto.CocktailDto
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.dto.CocktailPreviewDto
import io.github.ra1nyy13.cocktailmaster.data.remote.network.InvalidPayload
import io.github.ra1nyy13.cocktailmaster.data.remote.network.networkJson
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CocktailDbMapperTest {
    private var next = 1
    private val mapper = CocktailDbMapper(nextId = { id(next++) })

    @Test
    fun mapsPreviewWithOrWithoutImage() {
        val noImage = networkJson.decodeFromString<CocktailPreviewDto>(preview()).toDomain()
        val withImage = networkJson.decodeFromString<CocktailPreviewDto>(preview(image = """"https://example.test/a.jpg"""")).toDomain()
        assertEquals("11000", noImage.id)
        assertEquals("Mojito", noImage.name)
        assertNull(noImage.image)
        assertEquals("https://example.test/a.jpg", withImage.image)
    }

    @ParameterizedTest
    @ValueSource(strings = ["", " ", " 11000"])
    fun rejectsMalformedExternalId(value: String) {
        assertFailsWith<InvalidPayload> { networkJson.decodeFromString<CocktailPreviewDto>(preview(id = value)).toDomain() }
    }

    @Test
    fun rejectsBlankName() {
        assertFailsWith<InvalidPayload> { networkJson.decodeFromString<CocktailPreviewDto>(preview(title = " ")).toDomain() }
    }

    @Test
    fun preservesOriginalTextAndPairIndicesAcrossGaps() {
        val recipe = mapper.details(networkJson.decodeFromString(details()))
        assertEquals(id(1), recipe.id)
        assertEquals("11000", recipe.sourceRecipeId)
        assertEquals(RecipeSource.THECOCKTAILDB, recipe.source)
        assertEquals("Shake the drink.", recipe.instructions)
        assertEquals("https://example.test/mojito.jpg", recipe.imageUrl)
        assertNull(recipe.method)
        assertNull(recipe.savedAt)
        assertEquals(PreparationPlan.SequentialPlan, recipe.plan)
        assertEquals(listOf("Lime", "Mint", "Soda", "Sugar"), recipe.ingredients.map { it.name })
        assertEquals((2..5).map(::id), recipe.ingredients.map { it.id })
        assertTrue(recipe.ingredients.all { it.catalogId == null && it.origin == IngredientOrigin.IMPORTED })
        assertEquals(
            listOf(
                IngredientQuantity.OriginalText("1/2 cup"),
                IngredientQuantity.Unknown,
                IngredientQuantity.OriginalText("30 ml"),
                IngredientQuantity.OriginalText("To taste"),
            ),
            recipe.ingredients.map { it.quantity },
        )
    }

    @Test
    fun mapsAllFifteenPairsInOriginalOrder() {
        val pairs = (1..15).joinToString { """"strIngredient$it":"Ingredient $it","strMeasure$it":"$it oz"""" }
        val recipe = mapper.details(networkJson.decodeFromString(details(pairs = pairs)))
        assertEquals((1..15).map { "Ingredient $it" }, recipe.ingredients.map { it.name })
        assertEquals((1..15).map { IngredientQuantity.OriginalText("$it oz") }, recipe.ingredients.map { it.quantity })
    }

    @Test
    fun rejectsIncompleteRecipe() {
        assertFailsWith<InvalidPayload> { mapper.details(networkJson.decodeFromString<CocktailDto>(details(instructions = " "))) }
        assertFailsWith<InvalidPayload> {
            mapper.details(networkJson.decodeFromString<CocktailDto>(details(pairs = """"strIngredient1":"Lime"""")))
        }
    }
}
