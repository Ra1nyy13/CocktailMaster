package io.github.ra1nyy13.cocktailmaster.domain.model.preparation

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import java.util.Collections

/** Способ приготовления. Для внешнего рецепта неизвестный способ хранится как null. */
enum class PreparationMethod { SHAKE, STIR, BUILD }

/** Операция смешивания, которую можно добавить в последовательность. */
enum class MixingMethod { SHAKE, STIR }

internal fun PreparationMethod?.mixingMethod(): MixingMethod? =
    when (this) {
        PreparationMethod.SHAKE -> MixingMethod.SHAKE
        PreparationMethod.STIR -> MixingMethod.STIR
        PreparationMethod.BUILD, null -> null
    }

/** Назначает действие строке состава либо коктейлю целиком. */
sealed interface PreparationStep {
    /** Действие с ингредиентом по UUID строки конкретного рецепта. */
    data class IngredientStep(
        val recipeIngredientId: String,
        val action: IngredientAction,
    ) : PreparationStep

    /** Действие смешивания без привязки к ингредиенту. */
    data class MixingStep(
        val method: MixingMethod,
    ) : PreparationStep
}

/** Определяет источник порядка действий при приготовлении. */
sealed interface PreparationPlan {
    /** Упорядоченный снимок шагов с закрытым для изменений списком. */
    class StructuredPlan(
        steps: List<PreparationStep>,
    ) : PreparationPlan {
        val steps: List<PreparationStep> = Collections.unmodifiableList(steps.toList())

        /** Сравнивает порядок и содержание шагов. */
        override fun equals(other: Any?): Boolean = other is StructuredPlan && steps == other.steps

        /** Возвращает хеш упорядоченных шагов. */
        override fun hashCode(): Int = steps.hashCode()
    }

    /** Шаги строятся из текущего порядка ингредиентов и метода. */
    data object SequentialPlan : PreparationPlan
}
