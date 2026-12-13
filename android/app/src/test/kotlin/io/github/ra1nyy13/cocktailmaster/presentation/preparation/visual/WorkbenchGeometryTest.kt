package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class WorkbenchGeometryTest {
    @Test
    fun vectorAndMaskShareTheSamePivotScaleAndRotation() {
        val jigger = PreparationAssetGeometry.jigger
        val pivot = jigger.anchor("pivot")
        val placement = SceneTransform(jigger, pivot, ScenePoint(28f, 35f), 0.25f, 90f)
        assertEquals(ScenePoint(28f, 35f), placement.place(pivot))
        val rim = jigger.anchor("pour_right")
        val actual = placement.place(rim)
        val rendered = placement.canvasMatrix().map(rim.offset())
        assertEquals(54f, actual.x, 0.0001f)
        assertEquals(60f, actual.y, 0.0001f)
        assertEquals(actual.x, rendered.x, 0.002f)
        assertEquals(actual.y, rendered.y, 0.002f)
        assertEquals(rim.x, placement.unplace(actual).x, 0.0001f)
        assertEquals(rim.y, placement.unplace(actual).y, 0.0001f)
    }

    @Test
    fun streamTouchesEmptyFloorAndThenRisesWithLiquidSurface() {
        val glass = WorkbenchVessel(false)
        val tool =
            assertNotNull(
                ActionAnimator
                    .addition(
                        AdditionTool.JIGGER,
                        SceneTiming.READ + SceneTiming.APPROACH + 200,
                        glass,
                        0,
                        ScenePoint(110f, 202f),
                    ).toolPose,
            )
        val empty = ActionAnimator.pour(tool, glass, 0f)
        val partial = ActionAnimator.pour(tool, glass, 0.4f)
        val full = ActionAnimator.pour(tool, glass, 1f)
        assertEquals(tool.place(PreparationAssetGeometry.jigger.anchor("pour_right")), empty.lip)
        assertEquals(glass.floor.y, empty.contact.y)
        assertEquals(glass.surface(0.4f), partial.contact.y)
        assertEquals(glass.surfaceLimit, full.contact.y)
        assertEquals(empty.opening, partial.opening)
        assertTrue(full.contact.y < partial.contact.y && partial.contact.y < empty.contact.y)
        assertTrue(empty.opening.x > glass.rimLeft.x && empty.opening.x < glass.rimRight.x)
        assertTrue(empty.lip.y < empty.opening.y && empty.opening.y < full.contact.y)
    }

    @Test
    fun liquidLevelDependsOnContentsInsteadOfTool() {
        val ingredients =
            listOf(
                row(1, "Сахар", MeasurementUnit.G),
                row(2, "Сахар", MeasurementUnit.ML),
                row(3, "Мёд", MeasurementUnit.G),
                row(4, "Лайм", MeasurementUnit.PCS),
            )
        val builder =
            SceneStateBuilder(
                ingredients,
                ingredients.map { PreparationStep.IngredientStep(it.id, IngredientAction.ADD) },
                IngredientVisualRegistry(),
            )
        assertEquals(0f, builder.at(0).liquidFraction(1f))
        assertEquals(0f, builder.at(1).liquidFraction(1f))
        assertEquals(0f, builder.at(2).liquidFraction(ActionAnimator.landed(0.11f)))
        assertEquals(0.125f, builder.at(2).liquidFraction(0.5f))
        assertEquals(0.25f, builder.at(3).liquidFraction(1f))
        assertEquals(0.25f, builder.at(4).liquidFraction(0f))
    }

    private fun row(
        index: Int,
        name: String,
        unit: MeasurementUnit,
    ) = RecipeIngredient(
        "6a25f178-b855-4258-96dc-00000000000$index",
        null,
        name,
        IngredientQuantity.Measured(BigDecimal.ONE, unit),
        IngredientOrigin.IMPORTED,
    )
}
