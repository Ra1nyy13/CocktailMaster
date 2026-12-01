package service

import domain.model.*
import service.model.RecipeDraft
import kotlin.uuid.Uuid

/** Проверяет рецепт по снимку каталога и назначает UUID рецепту и его строкам. */
class RecipeValidator {
    /** Строит готовый рецепт, если все поля, действия и ссылки прошли проверку. */
    fun validate(draft: RecipeDraft, selected: List<CatalogIngredient>): GeneratedRecipe {
        require(draft.name.isNotBlank() && draft.instructions.isNotBlank())
        val method = PreparationMethod.valueOf(draft.method)
        val catalog = selected.associateBy { it.id.toString() }
        require(draft.ingredients.size in 2..8)
        val ingredients = draft.ingredients.map { portion ->
            require(portion.amount.isFinite() && portion.amount > 0)
            val item = catalog.getValue(portion.catalogId)
            val quantity = IngredientQuantity(portion.amount, MeasurementUnit.valueOf(portion.unit))
            RecipeIngredient(Uuid.random(), item.id, item.name, quantity)
        }
        val rows = ingredients.associateBy { it.catalogId.toString() }
        require(rows.size == ingredients.size)

        val added = mutableSetOf<String>()
        val steps = draft.steps.map { step ->
            when (step.type) {
                "MIXING" -> {
                    require(method != PreparationMethod.BUILD && step.method == method.name)
                    require(step.action == null && step.catalogId == null)
                    MixingStep(method)
                }
                "INGREDIENT" -> {
                    val id = requireNotNull(step.catalogId)
                    val action = requireNotNull(step.action)
                    require(step.method == null && action in catalog.getValue(id).allowedActions)
                    if (action == "ADD") require(added.add(id))
                    IngredientStep(rows.getValue(id).id, action)
                }
                else -> error("Неизвестный тип шага")
            }
        }
        require(added == rows.keys && (method == PreparationMethod.BUILD || steps.any { it is MixingStep }))
        return GeneratedRecipe(Uuid.random(), draft.name, draft.instructions, method, ingredients, PreparationPlan(steps))
    }
}
