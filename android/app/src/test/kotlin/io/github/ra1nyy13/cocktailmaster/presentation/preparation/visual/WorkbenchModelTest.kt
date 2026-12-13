package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.IngredientCategory
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientArt
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class WorkbenchModelTest {
    @Test
    fun catalogKeyTakesPriorityOverSeedIdAndName() {
        val id = "c456647a-1398-4236-97a8-57729a3ea065"
        val row = row("Gin", MeasurementUnit.PCS).copy(catalogId = id.uppercase())
        val catalog = CatalogIngredient(id, "Мёд", IngredientCategory("BASE", "Основа"), setOf(IngredientAction.ADD), "honey")
        assertEquals(VisualForm.VISCOUS, IngredientVisualRegistry(listOf(catalog)).resolve(row).form)
        assertEquals(IngredientArt.Citrus, IngredientVisualRegistry().resolve(row).art)
        assertEquals(IngredientArt.Bottle, IngredientVisualRegistry().resolve(row.copy(catalogId = null)).art)
        assertEquals(VisualForm.UNKNOWN, IngredientVisualRegistry().resolve(row("Неизвестный", MeasurementUnit.PCS)).form)
        assertEquals(IngredientArt.Citrus, IngredientVisualRegistry(listOf(catalog.copy(assetKey = "unsupported"))).resolve(row).art)
    }

    @Test
    fun measuredUnitSelectsToolAndFormSelectsContents() {
        assertEquals(AdditionTool.JIGGER, measured("Сироп", MeasurementUnit.ML).tool)
        assertEquals(AdditionTool.JIGGER, measured("Вода", MeasurementUnit.L).tool)
        assertEquals(AdditionTool.SPOON, measured("Мёд", MeasurementUnit.G).tool)
        assertEquals(VisualForm.VISCOUS, measured("Мёд", MeasurementUnit.G).contents)
        assertEquals(VisualForm.GRANULAR, measured("Сахар", MeasurementUnit.G).contents)
        assertEquals(AdditionTool.DIRECT, measured("Мята", MeasurementUnit.PCS).tool)
    }

    @Test
    fun originalTextIsReadForGraphicsOnly() {
        val measures =
            mapOf(
                AdditionTool.JIGGER to listOf("10ml", "1 l", "2 cl", "1 fl. oz", "1 oz", "3 dashes", "dash", "as needed", "1 мл"),
                AdditionTool.SPOON to listOf("1 tsp", "2 teaspoons", "½ tbsp", "tablespoon", "a pinch", "щепотка"),
                AdditionTool.DIRECT to listOf("2 slices", "3 leaves", "1 sprig", "1 wedge", "2 шт."),
            )
        measures.forEach { (expected, texts) ->
            texts.forEach { text ->
                val quantity = IngredientQuantity.OriginalText(text)
                assertEquals(expected, AdditionVisualResolver.resolve(quantity, VisualForm.UNKNOWN).tool, text)
                assertEquals(text, quantity.text)
            }
        }
        assertEquals(AdditionTool.JIGGER, AdditionVisualResolver.resolve(IngredientQuantity.Unknown, VisualForm.UNKNOWN).tool)
        assertEquals(
            VisualForm.GRANULAR,
            AdditionVisualResolver.resolve(IngredientQuantity.OriginalText("pinch"), VisualForm.LIQUID).contents,
        )
    }

    @Test
    fun preparedFormsOverrideVisualMeasureWithoutAddingDuringPreparation() {
        val lime = row("Лайм", MeasurementUnit.PCS, 1)
        val lemon = row("Лимон", MeasurementUnit.ML, 2)
        val mint = row("Мята", MeasurementUnit.PCS, 3)
        val plan =
            listOf(
                step(lime, IngredientAction.SQUEEZE),
                step(lime, IngredientAction.ADD),
                step(lemon, IngredientAction.SLICE),
                step(lemon, IngredientAction.ADD),
                step(mint, IngredientAction.MUDDLE),
                step(mint, IngredientAction.ADD),
                step(mint, IngredientAction.MUDDLE),
            )
        val scenes = SceneStateBuilder(listOf(lime, lemon, mint), plan, IngredientVisualRegistry())
        assertTrue(scenes.at(1).portions.isEmpty())
        assertEquals(
            AdditionTool.JIGGER,
            scenes
                .at(1)
                .addition
                ?.addition
                ?.tool,
        )
        assertEquals(
            AdditionTool.DIRECT,
            scenes
                .at(3)
                .addition
                ?.addition
                ?.tool,
        )
        assertEquals(
            AdditionTool.SPOON,
            scenes
                .at(5)
                .addition
                ?.addition
                ?.tool,
        )
        assertTrue(scenes.at(6).muddleInVessel)
        assertEquals(3, scenes.at(7).portions.size)
    }

    @Test
    fun rewindRestoresSlotsAndPortionsAcrossMixing() {
        val lime = row("Лайм", MeasurementUnit.PCS, 1)
        val gin = row("Джин", MeasurementUnit.ML, 2)
        val plan =
            listOf(
                step(lime, IngredientAction.ADD),
                PreparationStep.MixingStep(MixingMethod.SHAKE),
                step(gin, IngredientAction.ADD),
            )
        val scenes = SceneStateBuilder(listOf(lime, gin), plan, IngredientVisualRegistry())
        val first = scenes.at(0)
        val mixing = scenes.at(1)
        val end = scenes.at(3)
        assertEquals(listOf(lime.id, gin.id), end.shelf.map { it.row.id })
        assertEquals(ShelfStatus.CONSUMED, end.shelf[0].shelfStatus(end.portions))
        assertEquals(ShelfStatus.USED, end.shelf[1].shelfStatus(end.portions))
        assertEquals(mixing.portions, scenes.at(2).portions)
        assertEquals(MixingMethod.SHAKE, mixing.mixing)
        assertTrue(mixing.shaker)
        assertEquals(first, scenes.at(0))
        assertTrue(first.portions.isEmpty())
        assertEquals(ShelfStatus.READY, first.shelf[0].shelfStatus(first.portions))
    }

    @Test
    fun additionKeepsToolAboveVesselAndStreamsFromLipIntoInterior() {
        for (tool in listOf(AdditionTool.JIGGER, AdditionTool.SPOON)) {
            for (time in 1_800L..3_599L step 23) {
                val frame = ActionAnimator.addition(tool, time, 0)
                val lip = assertNotNull(frame.pose).anchor
                assertTrue(lip.y + 23f < WorkbenchGeometry.RIM)
                assertTrue(frame.target.y in WorkbenchGeometry.RIM..WorkbenchGeometry.BASE)
                assertTrue(frame.target.x in WorkbenchGeometry.INNER_LEFT..WorkbenchGeometry.INNER_RIGHT)
                assertEquals(lip, ActionAnimator.particle(lip, frame.target, 0f, 4f))
                assertEquals(frame.target.x, ActionAnimator.particle(lip, frame.target, 1f, 4f).x, 0.001f)
            }
        }
    }

    @Test
    fun directCopyDescendsThroughOpeningAndLandsAtItsPersistentPosition() {
        assertEquals(AdditionPhase.READ, ActionAnimator.addition(AdditionTool.DIRECT, 1_199, 5).phase)
        assertEquals(AdditionPhase.APPROACH, ActionAnimator.addition(AdditionTool.DIRECT, 1_200, 5).phase)
        assertEquals(AdditionPhase.TRANSFER, ActionAnimator.addition(AdditionTool.DIRECT, 1_800, 5).phase)
        val midpoint = assertNotNull(ActionAnimator.addition(AdditionTool.DIRECT, 2_700, 5).pose).anchor
        assertTrue(midpoint.x in WorkbenchGeometry.INNER_LEFT..WorkbenchGeometry.INNER_RIGHT)
        assertTrue(midpoint.y >= WorkbenchGeometry.RIM)
        val landed = ActionAnimator.addition(AdditionTool.DIRECT, 3_600, 5)
        assertEquals(WorkbenchGeometry.restingPortion(5), landed.target)
        assertFalse(landed.displayingCopy)
        assertEquals(1f, landed.transfer)
        assertEquals(AdditionPhase.HOLD, ActionAnimator.addition(AdditionTool.DIRECT, 4_000, 5).phase)
    }

    @Test
    fun stirringTracesAnEllipseInsideTheGlass() {
        val first = ActionAnimator.stir(0).first
        val opposite = ActionAnimator.stir(500).first
        assertEquals(first.x, opposite.x, 0.01f)
        assertTrue(first.y > opposite.y)
        for (elapsed in 0L..SceneTiming.TOTAL step 31) {
            val (bowl, handle) = ActionAnimator.stir(elapsed)
            assertTrue(bowl.x in WorkbenchGeometry.INNER_LEFT..WorkbenchGeometry.INNER_RIGHT)
            assertTrue(bowl.y in WorkbenchGeometry.RIM..WorkbenchGeometry.BASE)
            assertTrue(handle.y < WorkbenchGeometry.RIM)
        }
    }

    private fun measured(
        name: String,
        unit: MeasurementUnit,
    ): AdditionVisual {
        val row = row(name, unit)
        return AdditionVisualResolver.resolve(row.quantity, IngredientVisualRegistry().resolve(row).form)
    }

    private fun step(
        row: RecipeIngredient,
        action: IngredientAction,
    ) = PreparationStep.IngredientStep(row.id, action)

    private fun row(
        name: String,
        unit: MeasurementUnit,
        n: Int = 0,
    ) = RecipeIngredient(
        "77a519f1-ff25-4c10-8aca-12340000000$n",
        null,
        name,
        IngredientQuantity.Measured(BigDecimal.ONE, unit),
        IngredientOrigin.IMPORTED,
    )
}
