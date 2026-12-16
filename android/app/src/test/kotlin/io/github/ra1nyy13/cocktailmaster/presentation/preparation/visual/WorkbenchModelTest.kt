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
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class WorkbenchModelTest {
    @Test
    fun newAliasesMatchWholeNamesAndKeepLiquidColorsSeparate() {
        val registry = IngredientVisualRegistry()
        val examples =
            mapOf(
                WorkbenchIngredientArt.ICE to listOf("ice", "Ice Cube", "ice cubes", "crushed ice", "Лёд", "лед", "кубики льда"),
                WorkbenchIngredientArt.COLA to listOf("cola", "coke", "coca-cola", "Coca Cola", "pepsi", "кола", "кока-кола", "пепси"),
                WorkbenchIngredientArt.SPRITE to
                    listOf(
                        "sprite",
                        "7-up",
                        "7up",
                        "lemon-lime soda",
                        "lemon lime soda",
                        "спрайт",
                        "севен ап",
                    ),
            )
        examples.forEach { (art, names) ->
            names.forEach { name -> assertEquals(art, registry.resolve(row("  $name ", MeasurementUnit.PCS)).art) }
        }
        assertEquals(WorkbenchIngredientArt.NEUTRAL_JAR, registry.resolve(row("Ice cream", MeasurementUnit.PCS)).art)
        assertEquals(0xFFD7E9E8, registry.resolve(row("Sprite", MeasurementUnit.ML)).argb)
        assertEquals(0xFF38221B, registry.resolve(row("Кола", MeasurementUnit.ML)).argb)
    }

    @Test
    fun iceTransfersDirectlyForAnyMeasureAndPersistsWithoutFillingGlass() {
        val ice = row("Лёд", MeasurementUnit.PCS, 1)
        val cola = row("Кола", MeasurementUnit.ML, 2)
        val measures =
            listOf(
                ice.quantity,
                row("Лёд", MeasurementUnit.G).quantity,
                IngredientQuantity.OriginalText("100 g"),
                IngredientQuantity.Unknown,
            )
        val scenes =
            SceneStateBuilder(
                listOf(ice, cola),
                listOf(step(ice, IngredientAction.ADD), step(cola, IngredientAction.ADD)),
                IngredientVisualRegistry(),
            )
        val visual = IngredientVisualRegistry().resolve(ice)
        for (measure in measures) {
            assertEquals(
                AdditionVisual(AdditionTool.DIRECT, VisualForm.SOLID, true),
                AdditionVisualResolver.resolve(measure, visual.form, preferredTool = visual.preferredTool),
            )
        }
        assertEquals(
            AdditionTool.JIGGER,
            AdditionVisualResolver.resolve(ice.quantity, visual.form, PreparedForm.JUICE, visual.preferredTool).tool,
        )
        assertEquals(0f, scenes.at(0).liquidFraction(1f))
        assertEquals(0f, scenes.at(1).liquidFraction(0f))
        assertEquals(1, scenes.at(1).portions.count { it.ingredient.visual.art == WorkbenchIngredientArt.ICE })
        assertEquals(1, scenes.at(2).portions.count { it.ingredient.visual.art == WorkbenchIngredientArt.ICE })
        assertTrue(scenes.at(0).portions.isEmpty())
        assertEquals(ScenePoint(98.5f, 86f), visual.art.transferCenter)
        assertEquals(ScenePoint(127f, 152.5f), visual.art.geometry.anchor("base"))
    }

    @Test
    fun catalogKeyTakesPriorityOverSeedIdAndName() {
        val id = "c456647a-1398-4236-97a8-57729a3ea065"
        val row = row("Gin", MeasurementUnit.PCS).copy(catalogId = id.uppercase())
        val catalog = CatalogIngredient(id, "Мёд", IngredientCategory("BASE", "Основа"), setOf(IngredientAction.ADD), "honey")
        assertEquals(VisualForm.VISCOUS, IngredientVisualRegistry(listOf(catalog)).resolve(row).form)
        assertEquals(WorkbenchIngredientArt.LIME_HALF, IngredientVisualRegistry().resolve(row).art)
        assertEquals(WorkbenchIngredientArt.CLEAR_BOTTLE, IngredientVisualRegistry().resolve(row.copy(catalogId = null)).art)
        assertEquals(VisualForm.UNKNOWN, IngredientVisualRegistry().resolve(row("Неизвестный", MeasurementUnit.PCS)).form)
        assertEquals(
            WorkbenchIngredientArt.LIME_HALF,
            IngredientVisualRegistry(listOf(catalog.copy(assetKey = "unsupported"))).resolve(row).art,
        )
    }

    @Test
    fun pilotModelsOnlyReplaceTheirOwnIngredients() {
        val registry = IngredientVisualRegistry()
        val expected =
            mapOf(
                "Gin" to WorkbenchIngredientArt.CLEAR_BOTTLE,
                "Ром" to WorkbenchIngredientArt.DARK_BOTTLE,
                "Лайм" to WorkbenchIngredientArt.LIME_HALF,
                "Мята" to WorkbenchIngredientArt.MINT,
                "Сахар" to WorkbenchIngredientArt.SUGAR,
                "Ягода икса" to WorkbenchIngredientArt.NEUTRAL_JAR,
                "Лимон" to WorkbenchIngredientArt.CITRUS,
                "Базилик" to WorkbenchIngredientArt.HERB,
                "Вода" to WorkbenchIngredientArt.CLEAR_BOTTLE,
            )
        expected.forEach { (name, art) ->
            val model = registry.resolve(row(name, MeasurementUnit.PCS))
            assertEquals(art, model.art, name)
            assertEquals(
                if (art == WorkbenchIngredientArt.LIME_HALF) WorkbenchIngredientArt.LIME_WEDGE else art,
                model.preparedArt(PreparedForm.CUT),
                name,
            )
        }
    }

    @Test
    fun selectsTheSameModelForCatalogAndColdSavedRecipes() {
        val keys =
            mapOf(
                "06dfb410-3bd3-4c57-bac1-992a934dda68" to ("water" to WorkbenchIngredientArt.CLEAR_BOTTLE),
                "833c99c3-f2ff-5af4-b649-4e11b102346b" to ("gin" to WorkbenchIngredientArt.CLEAR_BOTTLE),
                "85744048-a0ac-598a-a97a-b1efd976595d" to ("vodka" to WorkbenchIngredientArt.CLEAR_BOTTLE),
                "15bcf1de-0093-503f-80be-8a1652131fae" to ("tonic" to WorkbenchIngredientArt.CLEAR_BOTTLE),
                "9b8480a8-4935-5016-801d-905104146f94" to ("rum" to WorkbenchIngredientArt.DARK_BOTTLE),
                "1603e1a9-99cf-5a7b-bcbd-8e95fbe7af72" to ("whiskey" to WorkbenchIngredientArt.DARK_BOTTLE),
                "1d8ecdab-e9a9-5d01-90f4-ef0a0ed0aab2" to ("sugar" to WorkbenchIngredientArt.SUGAR),
                "c456647a-1398-4236-97a8-57729a3ea065" to ("lime" to WorkbenchIngredientArt.LIME_HALF),
                "b16408e9-58db-47a7-bf0a-23aea7a95144" to ("mint" to WorkbenchIngredientArt.MINT),
                "3bcdc89b-ac82-4cf4-9ca0-9be86031b91e" to ("ice" to WorkbenchIngredientArt.ICE),
                "9c89409f-c6e5-40b6-a926-d057bef67178" to ("cola" to WorkbenchIngredientArt.COLA),
                "5a650ae8-b302-41d9-a1f4-f299e6f8abc8" to ("sprite" to WorkbenchIngredientArt.SPRITE),
            )
        val cold = IngredientVisualRegistry()
        val custom = row("Другой напиток", MeasurementUnit.ML, 3)
        keys.forEach { (id, asset) ->
            val catalog = CatalogIngredient(id, custom.name, IngredientCategory("TEST", "Пример"), emptySet(), asset.first)
            assertEquals(asset.second, cold.resolve(catalog).art)
            assertEquals(asset.second, cold.resolve(custom.copy(catalogId = id.uppercase())).art)
        }
        val local = IngredientVisualRegistry(mapOf(custom.id to "whiskey"))
        assertEquals(WorkbenchIngredientArt.DARK_BOTTLE, local.resolve(custom.copy(catalogId = custom.id)).art)
        assertEquals(WorkbenchIngredientArt.NEUTRAL_JAR, cold.resolve(custom).art)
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
                AdditionTool.DIRECT to
                    listOf(
                        "2 slices",
                        "3 leaves",
                        "1 sprig",
                        "1 wedge",
                        "2 шт.",
                        "1 cube",
                        "2 ice cubes",
                        "1 кубик",
                        "2 кубика",
                        "5 кубиков",
                        "1 куб",
                    ),
            )
        measures.forEach { (expected, texts) ->
            texts.forEach { text ->
                val quantity = IngredientQuantity.OriginalText(text)
                assertEquals(expected, AdditionVisualResolver.resolve(quantity, VisualForm.UNKNOWN).tool, text)
                assertEquals(text, quantity.text)
            }
        }
        assertEquals(AdditionTool.JIGGER, AdditionVisualResolver.resolve(IngredientQuantity.Unknown, VisualForm.UNKNOWN).tool)
        for (text in listOf("cubelet", "cubed", "кубический", "эскуб")) {
            assertEquals(
                AdditionTool.JIGGER,
                AdditionVisualResolver.resolve(IngredientQuantity.OriginalText(text), VisualForm.UNKNOWN).tool,
                text,
            )
        }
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
    fun crushedHerbsUseDryFragmentsWithoutChangingFill() {
        val mint = row("Мята", MeasurementUnit.PCS, 1)
        val water = row("Вода", MeasurementUnit.ML, 2)
        val honey = row("Мёд", MeasurementUnit.G, 3)
        val plan =
            listOf(
                step(water, IngredientAction.ADD),
                step(mint, IngredientAction.MUDDLE),
                step(mint, IngredientAction.ADD),
                step(honey, IngredientAction.MUDDLE),
                step(honey, IngredientAction.ADD),
            )
        val sequence = SceneStateBuilder(listOf(mint, water, honey), plan, IngredientVisualRegistry())
        val transfer = sequence.at(2)
        val fragments = assertNotNull(transfer.addition)
        assertEquals(PreparedForm.CRUSHED, fragments.prepared)
        assertEquals(AdditionTool.SPOON, fragments.addition.tool)
        assertEquals(VisualForm.GRANULAR, fragments.addition.contents)
        assertFalse(fragments.addition.contents.fillsVessel)
        assertEquals(transfer.liquidFraction(0f), transfer.liquidFraction(1f))
        assertEquals(transfer.liquidFraction(0f), sequence.at(3).liquidFraction(0f))
        assertEquals(fragments, sequence.at(3).portions.last())
        assertEquals(
            VisualForm.VISCOUS,
            sequence
                .at(4)
                .addition
                ?.addition
                ?.contents,
        )
        assertTrue(sequence.at(4).liquidFraction(1f) > sequence.at(4).liquidFraction(0f))
        assertEquals(VisualForm.LIQUID, AdditionVisualResolver.resolve(water.quantity, VisualForm.LIQUID, PreparedForm.CRUSHED).contents)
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
        for (shaker in listOf(false, true)) {
            val vessel = WorkbenchVessel(shaker)
            val limit = if (shaker) vessel.opening.y - 6f else vessel.transform.visibleBounds().top
            for (tool in listOf(AdditionTool.JIGGER, AdditionTool.SPOON)) {
                for (time in SceneTiming.READ until SceneTiming.TOTAL - SceneTiming.HOLD step 23) {
                    val frame = ActionAnimator.addition(tool, time, vessel, 0)
                    val instrument = assertNotNull(frame.toolPose)
                    val bounds = instrument.visibleBounds()
                    assertTrue(bounds.top >= 3.99f, "$tool $time above the scene")
                    assertTrue(bounds.bottom < limit, "$tool $time intersects the vessel")
                    val flow = ActionAnimator.pour(instrument, vessel, 0.4f)
                    val edge = instrument.geometry.anchor(if (tool == AdditionTool.JIGGER) "pour_right" else "pour_edge")
                    assertEquals(instrument.place(edge), flow.lip)
                    if (frame.phase == AdditionPhase.TRANSFER) {
                        assertTrue(flow.opening.x in vessel.rimLeft.x..vessel.rimRight.x)
                        assertTrue(flow.opening.y < flow.contact.y)
                    }
                    assertEquals(flow.lip, ActionAnimator.particle(flow.lip, flow.contact, 0f, 4f))
                    assertEquals(flow.contact.x, ActionAnimator.particle(flow.lip, flow.contact, 1f, 4f).x, 0.001f)
                }
            }
        }
    }

    @Test
    fun directCopyDescendsThroughOpeningAndLandsAtItsPersistentPosition() {
        val vessel = WorkbenchVessel(false)

        fun frame(elapsed: Long) = ActionAnimator.addition(AdditionTool.DIRECT, elapsed, vessel, 5)
        val start = SceneTiming.READ + SceneTiming.APPROACH
        val end = start + SceneTiming.TRANSFER
        assertEquals(AdditionPhase.READ, frame(SceneTiming.READ - 1).phase)
        assertEquals(AdditionPhase.APPROACH, frame(SceneTiming.READ).phase)
        val entrance = assertNotNull(frame(SceneTiming.READ).copy)
        assertEquals(vessel.opening.x, entrance.x)
        assertTrue(entrance.y < vessel.opening.y && entrance.y > 0f)
        assertEquals(0f, frame(SceneTiming.READ).opacity)
        assertEquals(entrance, frame(SceneTiming.READ + SceneTiming.APPROACH / 2).copy)
        assertTrue(frame(SceneTiming.READ + SceneTiming.APPROACH / 2).opacity in 0.01f..0.99f)
        assertEquals(AdditionPhase.TRANSFER, frame(start).phase)
        assertEquals(entrance, frame(start).copy)
        val crossing = assertNotNull(frame(start + SceneTiming.TRANSFER * 2 / 5).copy)
        assertEquals(vessel.opening, crossing)
        assertTrue(assertNotNull(frame(end - 1).copy).y > crossing.y)
        assertEquals(vessel.restingPortion(5), frame(end).target)
        assertEquals(null, frame(end).copy)
        assertEquals(1f, frame(end).transfer)
        assertEquals(AdditionPhase.HOLD, frame(end + SceneTiming.RETREAT).phase)
    }

    @Test
    fun directPortionSettlesBeforeSourceDisappearsAndRewindNeverDuplicatesIt() {
        val mint = row("Мята", MeasurementUnit.PCS, 1)
        val gin = row("Джин", MeasurementUnit.ML, 2)
        val sequence =
            SceneStateBuilder(
                listOf(mint, gin),
                listOf(step(mint, IngredientAction.ADD), step(gin, IngredientAction.ADD)),
                IngredientVisualRegistry(),
            )
        val vessel = WorkbenchVessel(false)
        val scene = sequence.at(0)
        val source = scene.shelf.first()

        fun frame(time: Long) = ActionAnimator.addition(AdditionTool.DIRECT, time, vessel, source.index)
        val transferEnd = SceneTiming.READ + SceneTiming.APPROACH + SceneTiming.TRANSFER
        assertTrue(scene.deposited(frame(transferEnd - 1)).isEmpty())
        val settled = scene.deposited(frame(transferEnd))
        assertEquals(1, settled.size)
        assertEquals(ShelfStatus.READY, source.shelfStatus(scene.shelfPortions(frame(SceneTiming.TOTAL - 1))))
        assertEquals(settled, scene.deposited(frame(SceneTiming.TOTAL)))
        assertEquals(ShelfStatus.CONSUMED, source.shelfStatus(scene.shelfPortions(frame(SceneTiming.TOTAL))))
        assertEquals(settled, sequence.at(1).portions)
        assertTrue(sequence.at(0).deposited(frame(0)).isEmpty())
        assertEquals(settled, sequence.at(0).deposited(frame(transferEnd)))
    }

    @Test
    fun stirringTracesAnEllipseInsideTheGlass() {
        val vessel = WorkbenchVessel(false)
        val first = ActionAnimator.stir(0, vessel).targetAnchor
        val opposite = ActionAnimator.stir(SceneTiming.TOTAL / 10, vessel).targetAnchor
        assertEquals(first.x, opposite.x, 0.01f)
        assertTrue(first.y > opposite.y)
        for (elapsed in 0L..SceneTiming.TOTAL step 31) {
            val pose = ActionAnimator.stir(elapsed, vessel)
            val bowl = pose.place(pose.geometry.anchor("bowl_center"))
            val handle = pose.place(pose.geometry.anchor("handle_top"))
            assertTrue(bowl.x in vessel.rimLeft.x..vessel.rimRight.x)
            assertTrue(bowl.y in vessel.opening.y..vessel.floor.y)
            assertTrue(handle.y < vessel.opening.y)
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
