package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep

/** Позиция строки состава и её графика на полке. */
internal data class ShelfIngredient(
    val row: RecipeIngredient,
    val index: Int,
    val visual: IngredientVisual,
)

/** Условная порция внутри рабочей ёмкости. */
internal data class DepositedPortion(
    val ingredient: ShelfIngredient,
    val addition: AdditionVisual,
    val prepared: PreparedForm?,
)

/** Состояние до начала шага и данные для отрисовки его промежуточного кадра. */
internal data class SceneStep(
    val shelf: List<ShelfIngredient>,
    val portions: List<DepositedPortion>,
    val focus: ShelfIngredient?,
    val prepared: PreparedForm?,
    val addition: DepositedPortion?,
    val action: IngredientAction?,
    val mixing: MixingMethod?,
    val muddleInVessel: Boolean,
    val shaker: Boolean,
)

/** Восстанавливает сцену из проверенного плана, включая перемотку и повтор. */
internal class SceneStateBuilder(
    ingredients: List<RecipeIngredient>,
    private val steps: List<PreparationStep>,
    registry: IngredientVisualRegistry,
) {
    private val shelf = ingredients.mapIndexed { index, row -> ShelfIngredient(row, index, registry.resolve(row)) }
    private val byId = shelf.associateBy { rowKey(it.row.id) }
    private val shaker = steps.any { it == PreparationStep.MixingStep(MixingMethod.SHAKE) }

    /** Возвращает исходный кадр шага либо итоговое наполнение после последнего шага. */
    fun at(index: Int): SceneStep {
        require(index in 0..steps.size)
        val prepared = mutableMapOf<String, PreparedForm>()
        val added = linkedMapOf<String, DepositedPortion>()
        for (i in 0 until index) {
            val step = steps[i] as? PreparationStep.IngredientStep ?: continue
            val key = rowKey(step.recipeIngredientId)
            val item = byId[key] ?: continue
            if (step.action == IngredientAction.ADD) {
                if (key !in added) added[key] = portion(item, prepared.remove(key))
            } else if (key !in added) {
                step.action.prepares()?.let { prepared[key] = it }
            } else if (step.action == IngredientAction.MUDDLE) {
                added.getValue(key).let { added[key] = it.copy(prepared = PreparedForm.CRUSHED) }
            }
        }
        val step = steps.getOrNull(index)
        val action = (step as? PreparationStep.IngredientStep)?.action
        val key = (step as? PreparationStep.IngredientStep)?.recipeIngredientId?.let(::rowKey)
        val focus = byId[key]
        val form = prepared[key]
        return SceneStep(
            shelf = shelf,
            portions = added.values.toList(),
            focus = focus,
            prepared = form,
            addition = if (action == IngredientAction.ADD && focus != null && key !in added) portion(focus, form) else null,
            action = action,
            mixing = (step as? PreparationStep.MixingStep)?.method,
            muddleInVessel = action == IngredientAction.MUDDLE && key in added,
            shaker = shaker,
        )
    }

    private fun portion(
        item: ShelfIngredient,
        prepared: PreparedForm?,
    ) = DepositedPortion(
        item,
        AdditionVisualResolver.resolve(item.row.quantity, item.visual.form, prepared, item.visual.preferredTool),
        prepared,
    )

    private fun rowKey(id: String) = InternalId.canonical(id) ?: id

    private fun IngredientAction.prepares() =
        when (this) {
            IngredientAction.SQUEEZE -> PreparedForm.JUICE
            IngredientAction.SLICE -> PreparedForm.CUT
            IngredientAction.MUDDLE -> PreparedForm.CRUSHED
            IngredientAction.ADD -> null
        }
}

/** Добавляет ровно одну порцию в момент завершения переноса. */
internal fun SceneStep.deposited(frame: AdditionFrame?): List<DepositedPortion> =
    if (frame?.transfer == 1f && addition != null) portions + addition else portions

/** Удерживает источник прямого добавления на стойке до конца демонстрации. */
internal fun SceneStep.shelfPortions(frame: AdditionFrame?): List<DepositedPortion> =
    if (frame?.shelfReleased == true && addition != null) portions + addition else portions

/** Указывает, какие объекты остаются на полке после использования. */
internal fun ShelfIngredient.shelfStatus(portions: List<DepositedPortion>): ShelfStatus =
    when (portions.firstOrNull { it.ingredient.index == index }?.addition?.consumeShelfPortion) {
        true -> ShelfStatus.CONSUMED
        false -> ShelfStatus.USED
        null -> ShelfStatus.READY
    }

/** Видимость исходного объекта на постоянном месте полки. */
internal enum class ShelfStatus { READY, USED, CONSUMED }
