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
    fun shakerLayersCloseAtCommonOriginAndTiltTogether() {
        val shaker = WorkbenchVessel(true)
        val geometry = shaker.transform.geometry
        assertEquals(ScenePoint(120f, 302f), geometry.anchor("base"))
        assertEquals(ScenePoint(120f, 117f), geometry.anchor("lid_seat"))
        assertEquals(ScenePoint(120f, 46f), geometry.anchor("cap_seat"))
        assertTrue(shaker.rimLeft.x < shaker.opening.x && shaker.rimRight.x > shaker.opening.x)
        val open = shaker.shakerAssembly(0f, 0f)
        val closing = shaker.shakerAssembly(0.1f, 0f)
        assertEquals(0f, open.lid.opacity)
        assertEquals(0f, open.cap.opacity)
        assertTrue(closing.lid.opacity > 0f)
        assertEquals(0f, closing.cap.opacity)
        for (angle in listOf(0f, -7f, 7f)) {
            val closed = shaker.shakerAssembly(1f, angle)
            for (part in listOf(closed.lid, closed.cap)) {
                assertEquals(1f, part.opacity)
                assertEquals(angle, part.pose.degrees)
                for (corner in listOf(ScenePoint(0f, 0f), ScenePoint(240f, 316f))) {
                    val expected = closed.body.place(corner)
                    val actual = part.pose.place(corner)
                    assertEquals(expected.x, actual.x, 0.0001f)
                    assertEquals(expected.y, actual.y, 0.0001f)
                }
            }
        }
        assertEquals(open, shaker.shakerAssembly(0f, 0f))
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

    @Test
    fun stirSurfaceBendsAroundTheBowlWithTheHandleAboveTheDrink() {
        val vessel = WorkbenchVessel(false)
        val level = vessel.surface(0.65f)
        val flat = vessel.liquidSurface(level, 0f)
        val falling = vessel.liquidSurface(level, 1f)
        val rising = vessel.liquidSurface(level, -1f)
        assertEquals(flat.left, falling.left)
        assertEquals(flat.right, rising.right)
        assertEquals(level, flat.control.y)
        assertTrue(rising.control.y < level && falling.control.y > level)
        val spoon = ActionAnimator.stir(480L, vessel)
        val handle = spoon.place(spoon.geometry.anchor("handle_top"))
        val bowl = spoon.place(spoon.geometry.anchor("bowl_center"))
        assertTrue(handle.y < rising.control.y)
        assertTrue(bowl.y > falling.control.y && bowl.y < flat.bottom)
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
