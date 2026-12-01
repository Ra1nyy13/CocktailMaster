package service

import domain.model.CatalogIngredient
import kotlinx.serialization.json.*
import service.model.RecipeDraft
import kotlin.uuid.Uuid

/** Проверяет черновик рецепта по снимку каталога. */
class RecipeValidator {
    /** Проверяет ссылки и действия, подставляет имена из БД и создаёт UUID строк. */
    fun validate(draft: RecipeDraft, selected: List<CatalogIngredient>): JsonObject = with(draft) {
        require(name.isNotBlank() && instructions.isNotBlank() && method in setOf("BUILD","STIR","SHAKE"))
        val catalog = selected.associateBy { it.id.toString() }
        val rows = ingredients.associate { it.catalogId to Uuid.random().toString() }
        require(rows.size in 2..8 && rows.size == ingredients.size)
        val portions = ingredients.map { item ->
            require(item.amount.isFinite() && item.amount > 0 && item.unit in setOf("ML","L","G","PCS"))
            buildJsonObject {
                put("id", rows.getValue(item.catalogId))
                put("catalogId", item.catalogId)
                put("name", catalog.getValue(item.catalogId).name)
                putJsonObject("quantity") { put("amount", item.amount); put("unit", item.unit) }
            }
        }
        val added = mutableSetOf<String>()
        var mixed = false
        val plan = steps.map { step -> buildJsonObject {
            put("type", step.type)
            when (step.type) {
                "MIXING" -> {
                    require(method != "BUILD" && step.method == method && step.action == null && step.catalogId == null)
                    mixed = true
                    put("method", method)
                }
                "INGREDIENT" -> {
                    val id = requireNotNull(step.catalogId)
                    require(step.method == null && step.action in catalog.getValue(id).allowedActions)
                    if (step.action == "ADD") require(added.add(id))
                    put("recipeIngredientId", rows.getValue(id))
                    put("action", step.action)
                }
                else -> error("Неизвестный тип шага")
            }
        } }
        require(added == rows.keys && (method == "BUILD" || mixed))
        buildJsonObject {
            put("id", Uuid.random().toString())
            put("source","GEMINI")
            put("name",name)
            put("instructions",instructions)
            put("method",method)
            put("ingredients", JsonArray(portions))
            putJsonObject("plan") { put("type","STRUCTURED"); put("steps",JsonArray(plan)) }
        }
    }
}
