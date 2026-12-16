package integration.gemini

import domain.model.CatalogIngredient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

class RecipePromptBuilderTest {
    @Test
    fun includesIdentityCategoriesAndActionsWithoutGraphicMetadata() {
        val lime = CatalogIngredient(
            Uuid.parse("31e2ef63-9f34-4597-8eba-8487da741efb"),
            "Лайм",
            "FRUIT",
            "Фрукты",
            "lime-asset",
            setOf("SLICE", "ADD", "SQUEEZE")
        )
        val prompt = RecipePromptBuilder().build(listOf(lime))
        val row = Json.parseToJsonElement(prompt.substringAfter("Каталог: ")).jsonArray.single().jsonObject
        assertEquals(setOf("catalogId", "name", "categoryCode", "categoryDisplayName", "actions"), row.keys)
        assertEquals(lime.id.toString(), row.getValue("catalogId").jsonPrimitive.content)
        assertEquals(lime.name, row.getValue("name").jsonPrimitive.content)
        assertEquals(lime.categoryCode, row.getValue("categoryCode").jsonPrimitive.content)
        assertEquals(lime.categoryDisplayName, row.getValue("categoryDisplayName").jsonPrimitive.content)
        assertEquals(lime.allowedActions, row.getValue("actions").jsonArray.map { it.jsonPrimitive.content }.toSet())
        assertFalse(prompt.contains("lime-asset"))
    }

    @Test
    fun requestsOneBalancedPortionAndAppliesExistingStepContract() {
        val prompt = RecipePromptBuilder().build(emptyList())
        for (requirement in listOf(
            "одну порцию", "минимум два", "подмножество", "сладости, кислотности и крепости",
            "ML, L, G или PCS", "кубиков льда предпочитай PCS", "тоника, колы и Sprite",
            "не встряхивай в закрытом шейкере", "на русском языке", "ровно один ADD",
            "MIXING с тем же методом", "BUILD пропусти MIXING", "только продукты из каталога"
        )) {
            assertTrue(prompt.contains(requirement), requirement)
        }
    }
}
