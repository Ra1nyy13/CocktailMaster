package service

import domain.error.InvalidGenerationResult
import domain.model.*
import domain.model.RecipeDraft
import kotlin.uuid.Uuid

/** Проверяет рецепт по снимку каталога и назначает UUID рецепту и его строкам. */
class RecipeValidator {
    /** Строит готовый рецепт, если все поля, действия и ссылки прошли проверку. */
    fun validate(draft: RecipeDraft, selected: List<CatalogIngredient>): GeneratedRecipe {
        checkRule(draft.name.isNotBlank() && draft.instructions.isNotBlank())
        val method = PreparationMethod.entries.firstOrNull { it.name == draft.method } ?: throw InvalidGenerationResult()
        val catalog = selected.associateBy { it.id.toString() }
        checkRule(draft.ingredients.size in 2..8)
        val ingredients = draft.ingredients.map { portion ->
            checkRule(portion.amount.isFinite() && portion.amount > 0)
            val item = catalog[portion.catalogId] ?: throw InvalidGenerationResult()
            val unit = MeasurementUnit.entries.firstOrNull { it.name == portion.unit } ?: throw InvalidGenerationResult()
            val quantity = IngredientQuantity(portion.amount, unit)
            RecipeIngredient(Uuid.random(), item.id, item.name, quantity)
        }
        val rows = ingredients.associateBy { it.catalogId.toString() }
        checkRule(rows.size == ingredients.size)

        val added = mutableSetOf<String>()
        val steps = draft.steps.map { step ->
            when (step.type) {
                "MIXING" -> {
                    checkRule(method != PreparationMethod.BUILD && step.method == method.name)
                    checkRule(step.action == null && step.catalogId == null)
                    MixingStep(method)
                }
                "INGREDIENT" -> {
                    val id = step.catalogId ?: throw InvalidGenerationResult()
                    val action = step.action ?: throw InvalidGenerationResult()
                    val row = rows[id] ?: throw InvalidGenerationResult()
                    checkRule(step.method == null && action in catalog.getValue(id).allowedActions)
                    if (action == "ADD") checkRule(added.add(id))
                    IngredientStep(row.id, action)
                }
                else -> throw InvalidGenerationResult()
            }
        }
        checkRule(added == rows.keys && (method == PreparationMethod.BUILD || steps.any { it is MixingStep }))
        return GeneratedRecipe(Uuid.random(), draft.name, draft.instructions, method, ingredients, PreparationPlan(steps))
    }

    /** Отклоняет рецепт при нарушении обязательного правила. */
    private fun checkRule(condition: Boolean) {
        if (!condition) throw InvalidGenerationResult()
    }
}
