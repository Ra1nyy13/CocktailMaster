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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class WorkbenchLayoutTest {
    @Test
    fun eightIngredientsFitTwoPerspectiveRowsWithoutEnteringWorkArea() {
        val scene = scene(8)
        val layout = WorkbenchLayout(scene.at(0).shelf)
        val rows =
            layout.slots.values
                .groupBy { it.contact.y }
                .values
                .toList()
        assertEquals(listOf(4, 4), rows.map { it.size })
        assertTrue(
            rows
                .first()
                .first()
                .transform.scale <
                rows
                    .last()
                    .first()
                    .transform.scale,
        )
        checkClearance(layout)
    }

    @Test
    fun largerRecipesContinueOnTheSameSurfaceWithoutIntersecting() {
        listOf(9, 17, 33).forEach { count ->
            val layout = WorkbenchLayout(scene(count).at(0).shelf)
            assertEquals(count, layout.slots.size)
            assertEquals(
                (count + 3) / 4,
                layout.slots.values
                    .map { it.contact.y }
                    .toSet()
                    .size,
            )
            checkClearance(layout)
        }
    }

    @Test
    fun shadowsUseActualSupportAndTheOtherSlotsNeverMove() {
        val sequence = scene(8)
        val ready = sequence.at(0)
        val next = sequence.at(1)
        val out = sequence.at(8)
        val layout = WorkbenchLayout(ready.shelf)
        assertEquals(layout.slots, WorkbenchLayout(next.shelf).slots)
        assertEquals(layout.slots, WorkbenchLayout(out.shelf).slots)
        val consumed = next.shelf.first()
        assertEquals(ShelfStatus.CONSUMED, consumed.shelfStatus(next.portions))
        val herbSlot = layout.slots.getValue(consumed.row.id)
        assertTrue(
            herbSlot.transform.geometry.bounds.center.x !=
                herbSlot.transform.geometry
                    .anchor("base")
                    .x,
        )
        assertEquals(ScenePoint(93f, 148f), herbSlot.transform.geometry.anchor("base"))
        assertEquals(herbSlot.transform.visibleBounds().bottom, herbSlot.contact.y, 1f)
        assertEquals(herbSlot.transform.targetAnchor.x, herbSlot.contact.x, 0.0001f)
    }

    @Test
    fun bothThemesShareContactsAndOnlyTheWorkSurfaceExtends() {
        val two = WorkbenchLayout(scene(2).at(0).shelf)
        val eight = WorkbenchLayout(scene(8).at(0).shelf)
        val long = WorkbenchLayout(scene(17).at(0).shelf)
        val bright = PreparationAssetGeometry.barCounterLight
        val dark = PreparationAssetGeometry.barCounterDark
        assertEquals(bright.anchors, dark.anchors)
        assertEquals(bright.bounds, dark.bounds)
        for (layout in listOf(two, eight, long)) {
            val surface = layout.surface
            assertEquals(two.surface.strips.first(), surface.strips.first())
            assertEquals(surface.horizontalScale, surface.strips.last().scaleY)
            assertTrue(surface.contains(WorkbenchVessel(false).transform.targetAnchor))
            assertTrue(surface.contains(WorkbenchVessel(true).transform.targetAnchor))
            assertFalse(surface.contains(ScenePoint(180f, surface.front + 1f)))
            for (slot in layout.slots.values) {
                val width = slot.transform.visibleBounds().width
                assertTrue(surface.contains(slot.contact))
                assertTrue(surface.contains(slot.contact + ScenePoint(-width / 2f, -2f)))
                assertTrue(surface.contains(slot.contact + ScenePoint(width / 2f, 2f)))
            }
        }
        assertTrue(two.surface.front < eight.surface.front && eight.surface.front < long.surface.front)
    }

    private fun checkClearance(layout: WorkbenchLayout) {
        val visible = layout.slots.values.map { it.transform.visibleBounds() }
        visible.forEachIndexed { index, rect ->
            assertTrue(rect.left >= 0f && rect.right <= WorkbenchLayout.WIDTH)
            assertTrue(rect.top > WorkbenchLayout.WORK_BOTTOM && rect.bottom < layout.height)
            assertTrue(
                visible.drop(index + 1).none {
                    it.left < rect.right && it.right > rect.left && it.top < rect.bottom &&
                        it.bottom > rect.top
                },
            )
        }
    }

    private fun scene(count: Int): SceneStateBuilder {
        val ingredients =
            List(count) { index ->
                RecipeIngredient(
                    "77a519f1-ff25-4c10-8aca-${index.toString().padStart(12, '0')}",
                    null,
                    if (index % 2 == 0) "Мята" else "Джин",
                    IngredientQuantity.Measured(BigDecimal.ONE, if (index % 2 == 0) MeasurementUnit.PCS else MeasurementUnit.ML),
                    IngredientOrigin.IMPORTED,
                )
            }
        return SceneStateBuilder(
            ingredients,
            ingredients.map { PreparationStep.IngredientStep(it.id, IngredientAction.ADD) },
            IngredientVisualRegistry(),
        )
    }
}
