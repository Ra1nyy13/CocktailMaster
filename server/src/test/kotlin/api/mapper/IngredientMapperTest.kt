package api.mapper

import domain.model.CatalogIngredient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.uuid.Uuid

/**
 * Проверяет преобразование ингредиента в DTO серверного API.
 */
class IngredientMapperTest {
    /** Сверяет вложенную категорию и порядок разрешённых действий. */
    @Test
    fun mapsCatalogIngredientToResponse(){
        val testIngredient = CatalogIngredient(
            id = Uuid.parse("c456647a-1398-4236-97a8-57729a3ea065"),
            name = "Лайм",
            categoryCode = "FRUIT",
            categoryDisplayName = "Фрукты",
            assetKey = null,
            allowedActions = setOf("SLICE", "ADD", "SQUEEZE")
        )

        val response = testIngredient.toResponse()

        assertEquals(testIngredient.id.toString(), response.id)
        assertEquals("Лайм", response.name)
        assertEquals("FRUIT", response.category.code)
        assertEquals("Фрукты", response.category.displayName)
        assertNull(response.assetKey)

        assertEquals(
            listOf("ADD", "SLICE", "SQUEEZE"),
            response.allowedActions
        )
    }
}
