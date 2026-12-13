package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PreparationSceneTest {
    @Test
    fun onlyAddIncreasesConditionalFill() {
        val steps =
            listOf(
                PreparationStep.IngredientStep("lime", IngredientAction.SQUEEZE),
                PreparationStep.IngredientStep("lime", IngredientAction.ADD),
                PreparationStep.MixingStep(MixingMethod.STIR),
                PreparationStep.IngredientStep("mint", IngredientAction.MUDDLE),
                PreparationStep.IngredientStep("mint", IngredientAction.ADD),
            )
        assertEquals(0f, glassFill(steps, 0, 0.9f, 2))
        assertEquals(0.25f, glassFill(steps, 1, 0.5f, 2))
        assertEquals(0.5f, glassFill(steps, 2, 0.9f, 2))
        assertEquals(0.5f, glassFill(steps, 3, 0.9f, 2))
        assertEquals(0.75f, glassFill(steps, 4, 0.5f, 2))
        assertEquals(1f, glassFill(steps, 5, 0f, 2))
    }
}
