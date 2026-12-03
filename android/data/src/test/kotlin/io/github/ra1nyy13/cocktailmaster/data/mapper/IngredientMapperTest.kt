package io.github.ra1nyy13.cocktailmaster.data.mapper

import io.github.ra1nyy13.cocktailmaster.data.fixture.id
import io.github.ra1nyy13.cocktailmaster.data.fixture.ingredient
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.IngredientDto
import io.github.ra1nyy13.cocktailmaster.data.remote.network.InvalidPayload
import io.github.ra1nyy13.cocktailmaster.data.remote.network.networkJson
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import kotlinx.serialization.SerializationException
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

internal class IngredientMapperTest {
    @Test
    fun mapsCategoryActionsAndNullableAsset() {
        val value = ingredient(uuid = id(1).uppercase()).replace("""["ADD"]""", """["ADD","MUDDLE","SQUEEZE","SLICE"]""")
        val item = decode(value).toDomain()
        assertEquals(id(1), item.id)
        assertEquals("Основа", item.category.displayName)
        assertEquals(IngredientAction.entries.toSet(), item.allowedActions)
        assertNull(item.assetKey)
        assertEquals("gin", decode(value.replace("null", "\"gin\"")).toDomain().assetKey)
    }

    @ParameterizedTest
    @ValueSource(strings = ["""["MUDDLE"]""", """["ADD","ADD"]""", "[]"])
    fun requiresAddAndUniqueActions(actions: String) {
        assertFailsWith<InvalidPayload> { decode(ingredient().replace("""["ADD"]""", actions)).toDomain() }
    }

    @ParameterizedTest
    @ValueSource(strings = ["Джин", "BASE", "Основа"])
    fun rejectsBlankRequiredFields(value: String) {
        assertFailsWith<InvalidPayload> { decode(ingredient().replace(value, " ")).toDomain() }
    }

    @Test
    fun rejectsInvalidUuidAndAssetKey() {
        assertFailsWith<InvalidPayload> { decode(ingredient(uuid = "1-1-1-1-1")).toDomain() }
        assertFailsWith<InvalidPayload> { decode(ingredient().replace("null", "\" \"")).toDomain() }
    }

    @Test
    fun rejectsUnknownActionAndMissingRequiredNullableField() {
        assertFailsWith<SerializationException> { decode(ingredient().replace("ADD", "CHOP")) }
        assertFailsWith<SerializationException> { decode(ingredient().replace(""","assetKey":null""", "")) }
    }

    private fun decode(json: String): IngredientDto = networkJson.decodeFromString(json)
}
