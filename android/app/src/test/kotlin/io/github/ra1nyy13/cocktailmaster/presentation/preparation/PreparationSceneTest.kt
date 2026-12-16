package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.fixtureId
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.recipeFixture
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.IngredientVisualRegistry
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.SceneStateBuilder
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.liquidFraction
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PreparationSceneTest {
    @Test
    fun onlyLiquidAddIncreasesConditionalFillAcrossTheFullPlan() {
        val (first, second) = recipeFixture(listOf(fixtureId(1), fixtureId(2))).ingredients
        val lime = first.copy(name = "Лайм", catalogId = null)
        val honey = second.copy(name = "Мёд", catalogId = null)
        val steps =
            listOf(
                PreparationStep.IngredientStep(lime.id, IngredientAction.SQUEEZE),
                PreparationStep.IngredientStep(lime.id, IngredientAction.ADD),
                PreparationStep.MixingStep(MixingMethod.STIR),
                PreparationStep.IngredientStep(honey.id, IngredientAction.MUDDLE),
                PreparationStep.IngredientStep(honey.id, IngredientAction.ADD),
            )
        val scenes = SceneStateBuilder(listOf(lime, honey), steps, IngredientVisualRegistry())
        assertEquals(0f, scenes.at(0).liquidFraction(0.9f))
        assertEquals(0.25f, scenes.at(1).liquidFraction(0.5f))
        assertEquals(0.5f, scenes.at(2).liquidFraction(0.9f))
        assertEquals(0.5f, scenes.at(3).liquidFraction(0.9f))
        assertEquals(0.75f, scenes.at(4).liquidFraction(0.5f))
        assertEquals(1f, scenes.at(5).liquidFraction(0f))
    }
}
