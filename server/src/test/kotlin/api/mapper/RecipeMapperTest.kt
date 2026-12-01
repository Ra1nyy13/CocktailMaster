package api.mapper

import kotlinx.serialization.json.*
import service.RecipeValidator
import support.catalog
import support.recipeDraft
import kotlin.test.*

/** Проверяет JSON готового рецепта по контракту. */
class RecipeMapperTest {
    /** Сверяет дискриминаторы, поля шагов, идентификаторы и вложенное количество. */
    @Test fun preservesRecipeContract() {
        val selected = catalog(2)
        val recipe = RecipeValidator().validate(recipeDraft(selected, "STIR"), selected)
        val response = Json.encodeToJsonElement(recipe.toResponse()).jsonObject
        assertEquals(setOf("id", "source", "name", "instructions", "method", "ingredients", "plan"), response.keys)
        assertEquals(JsonPrimitive("GEMINI"), response["source"])
        val plan = response.getValue("plan").jsonObject
        assertEquals(JsonPrimitive("STRUCTURED"), plan["type"])
        val (first, second, mixing) = plan.getValue("steps").jsonArray.map { it.jsonObject }
        val ingredients = response.getValue("ingredients").jsonArray.map { it.jsonObject }
        for ((ingredient, step) in ingredients.zip(listOf(first, second))) {
            assertEquals(setOf("type", "recipeIngredientId", "action"), step.keys)
            assertEquals(JsonPrimitive("INGREDIENT"), step["type"])
            assertEquals(ingredient["id"], step["recipeIngredientId"])
            assertEquals(setOf("amount", "unit"), ingredient.getValue("quantity").jsonObject.keys)
        }
        assertEquals(mapOf("type" to JsonPrimitive("MIXING"), "method" to JsonPrimitive("STIR")), mixing.toMap())
    }
}
