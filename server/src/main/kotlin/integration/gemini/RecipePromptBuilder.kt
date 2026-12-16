package integration.gemini

import domain.model.CatalogIngredient
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Формирует инструкции Gemini и снимок выбранных ингредиентов. */
internal class RecipePromptBuilder {
    /** Передаёт состав и действия для одной порции согласно действующей JSON-схеме. */
    fun build(selected: List<CatalogIngredient>): String {
        val catalog = JsonArray(selected.map { item ->
            buildJsonObject {
                put("catalogId", item.id.toString())
                put("name", item.name)
                put("categoryCode", item.categoryCode)
                put("categoryDisplayName", item.categoryDisplayName)
                put("actions", JsonArray(item.allowedActions.sorted().map(::JsonPrimitive)))
            }
        })
        return """
            Составь реалистичный, сбалансированный рецепт коктейля на одну порцию.
            Используй только продукты из каталога ниже, включая лёд, воду и гарнир. Возьми минимум два ингредиента.
            Используй подходящее подмножество. Предпочитай удачные сочетания и избегай примитивных рецептов,
            когда выбранные продукты позволяют сделать более выразительный напиток.
            Учитывай баланс сладости, кислотности и крепости. Указывай положительные реалистичные количества
            с подходящими единицами ML, L, G или PCS. Для кубиков льда предпочитай PCS.
            Выбирай BUILD, STIR или SHAKE по составу. Газированные напитки не встряхивай в закрытом шейкере.
            Для тоника, колы и Sprite предпочитай BUILD или STIR.
            Дай осмысленное название и инструкцию на русском языке. Инструкция должна соответствовать порядку,
            ингредиентам и действиям структурированных шагов.
            Соблюдай JSON-схему. Используй точные catalogId. Для каждого использованного ингредиента укажи ровно один ADD.
            В шаге INGREDIENT укажи catalogId и только разрешённый для него action. Не ссылайся на неиспользуемые продукты.
            Для SHAKE или STIR включи шаг MIXING с тем же методом, для BUILD пропусти MIXING.
            Каталог: $catalog
        """.trimIndent()
    }
}
