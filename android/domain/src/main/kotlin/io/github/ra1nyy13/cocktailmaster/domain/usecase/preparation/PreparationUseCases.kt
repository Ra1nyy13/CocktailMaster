package io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation

import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeDetector
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeEvent
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidator
import kotlinx.coroutines.flow.Flow

/** Формирует предметную последовательность приготовления из текущего снимка рецепта. */
class BuildPreparationSequenceUseCase(
    private val validator: RecipeValidator = RecipeValidator(),
) {
    /** Возвращает проверенные шаги либо типизированные ошибки ссылок и плана. */
    operator fun invoke(recipe: CocktailRecipe): DomainResult<List<PreparationStep>> {
        val issues = validator.validatePreparation(recipe)
        if (issues.isNotEmpty()) return DomainResult.Failure(DomainError.Validation(issues))

        val steps =
            when (val plan = recipe.plan) {
                is PreparationPlan.StructuredPlan -> plan.steps
                PreparationPlan.SequentialPlan ->
                    buildList {
                        recipe.ingredients.forEach { add(PreparationStep.IngredientStep(it.id, IngredientAction.ADD)) }
                        when (recipe.method) {
                            PreparationMethod.SHAKE -> add(PreparationStep.MixingStep(MixingMethod.SHAKE))
                            PreparationMethod.STIR -> add(PreparationStep.MixingStep(MixingMethod.STIR))
                            PreparationMethod.BUILD, null -> Unit
                        }
                    }
            }
        return DomainResult.Success(steps)
    }
}

/** Передаёт распознанные встряхивания из предметного источника. */
class ObserveShakingUseCase(
    private val detector: ShakeDetector,
) {
    /** Возвращает поток событий с исходным порядком, завершением и отменой. */
    operator fun invoke(): Flow<ShakeEvent> = detector.observeShakes()
}
