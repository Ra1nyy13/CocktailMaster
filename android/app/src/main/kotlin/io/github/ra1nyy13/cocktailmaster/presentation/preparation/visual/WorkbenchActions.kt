package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import kotlin.math.PI
import kotlin.math.sin

/** Кадр рабочей зоны с единым состоянием ёмкости и переноса. */
internal data class WorkbenchFrame(
    val elapsed: Long,
    val addition: AdditionFrame?,
    val vessel: WorkbenchVessel,
    val deposited: List<DepositedPortion>,
    val lid: Float,
    val shakeProgress: Float,
)

/** Векторные слои и разобранные контуры, общие для отрисовки и диагностики. */
internal class WorkbenchArt(
    val painters: Map<Int, Painter>,
    val paths: Map<String, Path>,
) {
    /** Даёт контур SVG без изменения координат исходного холста. */
    fun path(data: String): Path = paths.getValue(data)
}

private val glassLayers =
    listOf(R.drawable.art_prep_glass_back, R.drawable.art_prep_glass_front, R.drawable.art_prep_glass_highlights)

private val toolLayers =
    listOf(
        R.drawable.art_prep_shaker_body,
        R.drawable.art_prep_shaker_lid,
        R.drawable.art_prep_shaker_cap,
        R.drawable.art_prep_jigger_back,
        R.drawable.art_prep_jigger_front,
        R.drawable.art_prep_teaspoon_back,
        R.drawable.art_prep_teaspoon_front,
        R.drawable.art_prep_bar_spoon,
        R.drawable.art_prep_muddler,
        R.drawable.art_prep_knife,
        R.drawable.art_prep_cutting_board,
        R.drawable.art_prep_bowl_back,
        R.drawable.art_prep_bowl_front,
    )

/** Загружает утверждённые векторы и исходные SVG-контуры конкретной ёмкости. */
@Composable
internal fun rememberWorkbenchArt(vessel: WorkbenchVessel): WorkbenchArt {
    val painters = (glassLayers + toolLayers).associateWith { painterResource(it) }
    val paths =
        remember(vessel) {
            val toolMasks =
                with(PreparationAssetGeometry) {
                    listOf(jigger, teaspoon, preparationBowl, cuttingBoard, knife, muddler, barSpoon).flatMap { it.masks.values }
                }
            (toolMasks + vessel.contentMask + vessel.openingMask).associateWith { PathParser().parsePathString(it).toPath() }
        }
    return WorkbenchArt(painters, paths)
}

/** Загружает только слои стакана и, при наличии напитка, контур его содержимого. */
@Composable
internal fun rememberStillGlassArt(
    vessel: WorkbenchVessel,
    hasDrink: Boolean,
): WorkbenchArt {
    val painters = glassLayers.associateWith { painterResource(it) }
    val paths =
        remember(vessel, hasDrink) {
            if (hasDrink) mapOf(vessel.contentMask to PathParser().parsePathString(vessel.contentMask).toPath()) else emptyMap()
        }
    return WorkbenchArt(painters, paths)
}

/** Дополнительный слой, получающий те же преобразования, маски и опоры, что и сцена. */
internal typealias WorkbenchOverlay = DrawScope.(WorkbenchArt, SceneTransform, List<String>, List<ScenePoint>) -> Unit

/** Рисует ёмкость, исходные материалы и инструменты в согласованном порядке слоёв. */
internal fun DrawScope.drawWorkbenchActions(
    scene: SceneStep,
    frame: WorkbenchFrame,
    art: WorkbenchArt,
    ingredients: Map<WorkbenchIngredientArt, Painter>,
    accent: Color,
    overlay: WorkbenchOverlay?,
) {
    val vessel = frame.vessel
    val pose = vessel.transform
    val fill = scene.liquidFraction(ActionAnimator.landed(frame.addition?.transfer ?: 0f))
    val surface = vessel.surface(fill)
    val current = scene.addition
    val pour =
        frame.addition
            ?.takeIf { it.phase == AdditionPhase.TRANSFER && it.transfer > 0f && it.transfer < 1f }
            ?.toolPose
            ?.let { ActionAnimator.pour(it, vessel, fill) }
    val stir = if (scene.mixing == MixingMethod.STIR) ActionAnimator.stir(frame.elapsed, vessel) else null
    val muddle = if (scene.muddleInVessel) vesselMuddler(scene, frame) else null
    val copy = frame.addition?.copy
    val focusPainter = scene.focus?.let { ingredients[it.visual.art] }
    val mixing = scene.mixing != null
    val agitation =
        when (scene.mixing) {
            MixingMethod.STIR -> sin(ActionAnimator.fraction(frame.elapsed, SceneTiming.STIR) * 10f * PI.toFloat())
            MixingMethod.SHAKE -> sin(frame.shakeProgress * 12f * PI.toFloat())
            null -> 0f
        }
    val tilt = if (scene.mixing == MixingMethod.SHAKE && frame.lid >= 1f) agitation * 7f else 0f

    drawVesselShadow(vessel, if (mixing) accent else null)
    if (vessel.shaker) {
        val assembly = vessel.shakerAssembly(frame.lid, tilt)
        drawLayer(art, R.drawable.art_prep_shaker_body, assembly.body)
        if (copy != null || pour != null || stir != null || muddle != null) {
            clipInScene(pose, art.path(vessel.openingMask)) {
                if (copy != null && current != null && frame.addition?.phase == AdditionPhase.TRANSFER) {
                    clipRect(top = vessel.opening.y, right = WorkbenchLayout.WIDTH, bottom = WorkbenchLayout.WORK_BOTTOM) {
                        drawPortion(current, ingredients, copy)
                    }
                }
                if (pour != null && current != null) {
                    drawFlow(current, frame.addition.transfer, pour, inside = true)
                }
                if (stir != null) drawLayer(art, R.drawable.art_prep_bar_spoon, stir)
                if (muddle != null) drawLayer(art, R.drawable.art_prep_muddler, muddle)
            }
        }
        if (assembly.lid.opacity > 0f) drawLayer(art, R.drawable.art_prep_shaker_lid, assembly.lid.pose, assembly.lid.opacity)
        if (assembly.cap.opacity > 0f) drawLayer(art, R.drawable.art_prep_shaker_cap, assembly.cap.pose, assembly.cap.opacity)
    } else {
        drawLayer(art, R.drawable.art_prep_glass_back, pose)
        val mask = pose.scenePath(art.path(vessel.contentMask))
        val colorSource =
            current?.takeIf { it.addition.contents.fillsVessel && (frame.addition?.transfer ?: 0f) > 0.12f }
                ?: frame.deposited.lastOrNull { it.addition.contents.fillsVessel }
        val liquidColor = Color(colorSource?.ingredient?.visual?.argb ?: 0xFFA6ADCD)
        val liquid = if (fill > 0f) vessel.liquidSurface(surface, agitation) else null
        val liquidPath = liquid?.path()
        clipPath(mask) {
            if (liquid != null && liquidPath != null) drawLiquid(vessel, liquid, liquidPath, liquidColor)
            frame.deposited.filterNot { it.addition.contents.fillsVessel }.forEach { portion ->
                val rest = vessel.restingPortion(portion.ingredient.index)
                val point = rest + ScenePoint(agitation * 3f, 0f)
                val form =
                    if (scene.muddleInVessel && scene.focus == portion.ingredient && treatmentProgress(frame.elapsed) > 0.65f) {
                        PreparedForm.CRUSHED
                    } else {
                        portion.prepared
                    }
                drawPortion(portion, ingredients, point, form = form)
            }
            if (copy != null && current != null && frame.addition?.phase == AdditionPhase.TRANSFER) {
                clipRect(top = vessel.opening.y, right = WorkbenchLayout.WIDTH, bottom = WorkbenchLayout.WORK_BOTTOM) {
                    drawPortion(current, ingredients, copy)
                }
            }
            if (pour != null && current != null) {
                drawFlow(current, frame.addition.transfer, pour, inside = true)
            }
            if (stir != null) {
                drawLayer(art, R.drawable.art_prep_bar_spoon, stir)
                if (liquidPath != null) {
                    clipPath(liquidPath) {
                        drawLayer(art, R.drawable.art_prep_bar_spoon, stir, 0.45f, ColorFilter.tint(liquidColor))
                    }
                }
            }
            if (muddle != null) drawLayer(art, R.drawable.art_prep_muddler, muddle)
        }
        drawLayer(art, R.drawable.art_prep_glass_front, pose)
        drawLayer(art, R.drawable.art_prep_glass_highlights, pose)
        if (stir != null) {
            clipRect(right = WorkbenchLayout.WIDTH, bottom = vessel.opening.y) {
                clipPath(mask, ClipOp.Difference) { drawLayer(art, R.drawable.art_prep_bar_spoon, stir) }
            }
        }
    }
    if (stir != null && vessel.shaker) {
        clipRect(right = WorkbenchLayout.WIDTH, bottom = vessel.opening.y) { drawLayer(art, R.drawable.art_prep_bar_spoon, stir) }
    }
    if (muddle != null) {
        clipRect(right = WorkbenchLayout.WIDTH, bottom = vessel.opening.y) { drawLayer(art, R.drawable.art_prep_muddler, muddle) }
    }

    if (current != null && frame.addition != null) {
        if (pour != null) drawFlow(current, frame.addition.transfer, pour, inside = false)
        val tool = frame.addition.toolPose
        if (tool !=
            null
        ) {
            drawScoop(
                art,
                current,
                tool,
                frame.addition,
            )
        }
        if (copy != null) {
            if (frame.addition.phase == AdditionPhase.APPROACH) {
                drawPortion(current, ingredients, copy, frame.addition.opacity)
            } else {
                clipRect(right = WorkbenchLayout.WIDTH, bottom = vessel.opening.y) { drawPortion(current, ingredients, copy) }
            }
        }
    }
    if (focusPainter != null) drawTreatment(scene, frame, art, focusPainter, ingredients, overlay)
    if (overlay != null) drawOverlay(art, frame, pour, stir ?: muddle, overlay)
}

private fun DrawScope.drawLayer(
    art: WorkbenchArt,
    @DrawableRes layer: Int,
    pose: SceneTransform,
    alpha: Float = 1f,
    colorFilter: ColorFilter? = null,
) = drawAsset(art.painters.getValue(layer), pose, alpha, colorFilter)

/** Показывает неподвижный стакан теми же слоями и маской, что и при приготовлении. */
internal fun DrawScope.drawStillGlass(
    vessel: WorkbenchVessel,
    art: WorkbenchArt,
    color: Color?,
) {
    val pose = vessel.transform
    drawVesselShadow(vessel, null)
    drawLayer(art, R.drawable.art_prep_glass_back, pose)
    if (color != null) {
        val liquid = vessel.liquidSurface(vessel.surface(0.74f), 0f)
        clipInScene(pose, art.path(vessel.contentMask)) { drawLiquid(vessel, liquid, liquid.path(), color) }
    }
    drawLayer(art, R.drawable.art_prep_glass_front, pose)
    drawLayer(art, R.drawable.art_prep_glass_highlights, pose)
}

private fun DrawScope.drawVesselShadow(
    vessel: WorkbenchVessel,
    accent: Color?,
) {
    val base = vessel.transform.targetAnchor.offset()
    val width = (vessel.rimRight.x - vessel.rimLeft.x) * 1.04f
    if (accent != null) drawOval(accent.copy(alpha = 0.28f), base - Offset(width * 0.61f, 6f), Size(width * 1.22f, 12f))
    drawOval(Color.Black.copy(alpha = 0.20f), base - Offset(width / 2f, 4f), Size(width, 8f))
}

private fun DrawScope.clipInScene(
    pose: SceneTransform,
    localPath: Path,
    block: DrawScope.() -> Unit,
) = clipPath(pose.scenePath(localPath)) { block() }

private fun SceneTransform.scenePath(localPath: Path) =
    Path().apply {
        addPath(localPath)
        transform(canvasMatrix())
    }

private fun LiquidSurface.path() =
    Path().apply {
        moveTo(left.x, left.y)
        quadraticTo(control.x, control.y, right.x, right.y)
        lineTo(right.x, bottom)
        lineTo(left.x, bottom)
        close()
    }

private fun DrawScope.drawLiquid(
    vessel: WorkbenchVessel,
    surface: LiquidSurface,
    path: Path,
    color: Color,
) {
    drawPath(path, color.copy(alpha = 0.68f))
    val thickness = (vessel.floor.y - surface.left.y).coerceIn(1f, 6f)
    drawOval(
        color.copy(alpha = 0.42f),
        Offset(surface.left.x, (surface.left.y + surface.control.y) / 2f - thickness / 2f),
        Size(surface.right.x - surface.left.x, thickness),
    )
}

private fun DrawScope.drawFlow(
    portion: DepositedPortion,
    progress: Float,
    trajectory: PourTrajectory,
    inside: Boolean,
) {
    val color = Color(portion.ingredient.visual.argb)
    val opacity = minOf(progress * 13f, (1f - progress) * 10f, 1f)
    if (!portion.addition.contents.fillsVessel) {
        for (i in 0..7) {
            val t = (progress * 6f + i / 8f) % 1f
            val point = ActionAnimator.particle(trajectory.lip, trajectory.contact, t, (i - 3.5f) * 1.3f)
            if ((point.y >= trajectory.opening.y) == inside) {
                val radius = 1.2f + i % 3 * 0.45f
                if (portion.prepared == PreparedForm.CRUSHED) {
                    drawFragment(color.copy(alpha = opacity), point.offset(), radius, i)
                } else {
                    drawCircle(color.copy(alpha = opacity), radius, point.offset())
                }
            }
        }
        return
    }
    val width = if (portion.addition.contents == VisualForm.VISCOUS) 3.4f else 2f
    if (inside) {
        drawLine(color.copy(alpha = opacity), trajectory.opening.offset(), trajectory.contact.offset(), width)
        val ripple = 7f + sin(progress * PI.toFloat() * 6f) * 2f
        drawOval(
            color.copy(alpha = 0.72f * opacity),
            trajectory.contact.offset() - Offset(ripple, 1.5f),
            Size(ripple * 2f, 3f),
            style = Stroke(0.9f),
        )
    } else {
        drawLine(color.copy(alpha = opacity), trajectory.lip.offset(), trajectory.opening.offset(), width)
    }
}

private fun DrawScope.drawScoop(
    art: WorkbenchArt,
    portion: DepositedPortion,
    pose: SceneTransform,
    frame: AdditionFrame,
) {
    val color = Color(portion.ingredient.visual.argb)
    val form = portion.addition.contents
    val jigger = portion.addition.tool == AdditionTool.JIGGER
    val before = if (jigger) R.drawable.art_prep_jigger_back else R.drawable.art_prep_teaspoon_back
    val after = if (jigger) R.drawable.art_prep_jigger_front else R.drawable.art_prep_teaspoon_front
    val mask = if (jigger) "Jigger_ContentMask" else "Teaspoon_ContentMask"
    drawLayer(art, before, pose, frame.opacity)
    val remaining = 1f - frame.transfer
    if (remaining > 0f) {
        withAssetTransform(pose) {
            clipPath(art.path(pose.geometry.mask(mask))) {
                val center = pose.geometry.anchor("bowl_center").offset()
                if (form.fillsVessel) {
                    val width = if (jigger) 176f else 95f
                    val height = if (jigger) 35f else 46f
                    drawOval(
                        color.copy(alpha = frame.opacity * 0.86f),
                        center + Offset(-width / 2f, height * (0.32f - remaining * 0.73f)),
                        Size(width, height * remaining),
                    )
                } else {
                    val spread = if (jigger) 25f else 13f
                    repeat((8f * remaining).toInt().coerceAtLeast(1)) { index ->
                        val point = center + Offset((index % 4 - 1.5f) * spread, index / 4 * 13f)
                        val paint = color.copy(alpha = frame.opacity)
                        if (portion.prepared == PreparedForm.CRUSHED) {
                            drawFragment(paint, point, 6f, index)
                        } else {
                            drawCircle(paint, if (jigger) 5f else 4f, point)
                        }
                    }
                }
            }
        }
    }
    drawLayer(art, after, pose, frame.opacity)
}

private fun DrawScope.drawPortion(
    portion: DepositedPortion,
    ingredients: Map<WorkbenchIngredientArt, Painter>,
    center: ScenePoint,
    alpha: Float = 1f,
    form: PreparedForm? = portion.prepared,
) {
    val color = Color(portion.ingredient.visual.argb).copy(alpha = alpha)
    val model = portion.ingredient.visual.preparedArt(form)
    when {
        model == WorkbenchIngredientArt.LIME_WEDGE -> drawIngredient(ingredients.getValue(model), model, center, 16f, alpha)
        form == PreparedForm.CUT -> drawPieces(center, color, 1f)
        form == PreparedForm.CRUSHED -> drawFragments(center, color)
        portion.addition.contents == VisualForm.GRANULAR ->
            for (index in 0..6) {
                drawCircle(color, 1.25f, center.offset() + Offset((index % 4 - 1.5f) * 2.4f, index / 4 * 2.2f - 1f))
            }
        else -> {
            val size = if (model == WorkbenchIngredientArt.ICE) 24f else 16f
            drawIngredient(ingredients.getValue(model), model, center, size, alpha)
        }
    }
}

private fun DrawScope.drawFragments(
    center: ScenePoint,
    color: Color,
) {
    repeat(8) { index ->
        val point = center.offset() + Offset((index % 4 - 1.5f) * 3.5f, (index / 4 - 0.5f) * 2.4f)
        drawFragment(color, point, 1.4f + index % 3 * 0.3f, index)
    }
}

private fun DrawScope.drawFragment(
    color: Color,
    center: Offset,
    radius: Float,
    index: Int,
) {
    val slant = if (index % 2 == 0) 0.65f else -0.65f
    val path =
        Path().apply {
            moveTo(center.x - radius, center.y + radius * slant)
            lineTo(center.x - radius * 0.35f, center.y - radius)
            lineTo(center.x + radius, center.y - radius * slant)
            lineTo(center.x + radius * 0.4f, center.y + radius * 0.8f)
            close()
        }
    drawPath(path, color.copy(alpha = color.alpha * if (index % 3 == 0) 0.74f else 1f))
}

private fun DrawScope.drawIngredient(
    painter: Painter,
    item: WorkbenchIngredientArt,
    center: ScenePoint,
    size: Float,
    alpha: Float = 1f,
    rotation: Float = 0f,
) {
    val model = item.geometry
    drawAsset(
        painter,
        SceneTransform(model, item.transferCenter, center, size / maxOf(model.bounds.width, model.bounds.height), rotation),
        alpha,
    )
}

private fun DrawScope.drawPieces(
    center: ScenePoint,
    color: Color,
    spread: Float,
) {
    repeat(3) { index ->
        val x = center.x + (index - 1) * 5f * spread
        val y = center.y + (index % 2 - 0.5f) * 4f
        drawArc(color, 32f + index * 36f, 163f, useCenter = true, Offset(x - 4f, y - 4f), Size(8f, 8f))
    }
}

private fun treatmentProgress(elapsed: Long): Float = ActionAnimator.fraction(elapsed - SceneTiming.READ, SceneTiming.TREATMENT_MOTION)

private fun vesselMuddler(
    scene: SceneStep,
    frame: WorkbenchFrame,
): SceneTransform? {
    if (frame.elapsed < SceneTiming.READ || treatmentProgress(frame.elapsed) >= 1f) return null
    val target = frame.vessel.restingPortion(checkNotNull(scene.focus).index)
    return muddlerAt(target, ActionAnimator.pulse(frame.elapsed, 2))
}

private fun muddlerAt(
    contact: ScenePoint,
    pulse: Float,
): SceneTransform {
    val asset = PreparationAssetGeometry.muddler
    return SceneTransform(asset, asset.anchor("contact"), contact - ScenePoint(0f, 26f * (1f - pulse)), 0.26f)
}

private fun DrawScope.drawTreatment(
    scene: SceneStep,
    frame: WorkbenchFrame,
    art: WorkbenchArt,
    painter: Painter,
    ingredients: Map<WorkbenchIngredientArt, Painter>,
    overlay: WorkbenchOverlay?,
) {
    val elapsed = frame.elapsed
    if (elapsed < SceneTiming.READ) return
    val item = scene.focus ?: return
    val color = Color(item.visual.argb)
    val progress = treatmentProgress(elapsed)
    val motion = ActionAnimator.pulse(elapsed, 2)
    when (scene.action) {
        IngredientAction.SQUEEZE -> drawSqueeze(art, item, painter, color, progress, motion)
        IngredientAction.SLICE -> drawSlice(art, item, ingredients, color, progress, motion, overlay)
        IngredientAction.MUDDLE ->
            if (!scene.muddleInVessel) {
                val bowl = treatmentBowl()
                val contact = bowl.place(bowl.geometry.anchor("interior_floor")) - ScenePoint(0f, 3f)
                drawLayer(art, R.drawable.art_prep_bowl_back, bowl)
                clipInScene(bowl, art.path(bowl.geometry.mask("Bowl_ContentMask"))) {
                    if (progress < 0.75f) {
                        drawIngredient(painter, item.visual.art, contact - ScenePoint(0f, 4f), 18f)
                    } else {
                        drawFragments(contact, color)
                    }
                }
                val tool = if (progress < 1f) muddlerAt(contact, motion) else null
                if (tool != null) drawLayer(art, R.drawable.art_prep_muddler, tool)
                drawLayer(art, R.drawable.art_prep_bowl_front, bowl)
                overlay?.invoke(this, art, bowl, listOf(bowl.geometry.mask("Bowl_ContentMask")), listOf(contact))
                if (tool != null) overlay?.invoke(this, art, tool, emptyList(), listOf(tool.place(tool.geometry.anchor("contact"))))
            }
        null, IngredientAction.ADD -> Unit
    }
}

private fun treatmentBowl(): SceneTransform {
    val bowl = PreparationAssetGeometry.preparationBowl
    return SceneTransform(bowl, bowl.anchor("base"), ScenePoint(67f, WorkbenchLayout.WORK_BOTTOM - 10f), 0.34f)
}

private fun DrawScope.drawSqueeze(
    art: WorkbenchArt,
    item: ShelfIngredient,
    painter: Painter,
    color: Color,
    progress: Float,
    motion: Float,
) {
    val bowl = treatmentBowl()
    val opening = bowl.place(bowl.geometry.anchor("opening_center"))
    val fruit = opening - ScenePoint(0f, 29f)
    val dropStart = fruit + ScenePoint(0f, 12f)
    val end = bowl.place(bowl.geometry.anchor("interior_floor"))
    drawLayer(art, R.drawable.art_prep_bowl_back, bowl)
    clipInScene(bowl, art.path(bowl.geometry.mask("Bowl_ContentMask"))) {
        val width = 64f * progress
        if (width > 0f) drawOval(color.copy(alpha = 0.77f), end.offset() - Offset(width / 2f, 12f), Size(width, 15f))
    }
    if (progress < 1f) {
        drawIngredient(painter, item.visual.art, fruit, 33f * (1f - motion * 0.16f), rotation = -18f + motion * 22f)
        repeat(4) { i ->
            val t = (progress * 5f + i / 4f) % 1f
            val point = ActionAnimator.particle(dropStart, end, t, (i - 1.5f) * 2.8f)
            if (point.y <= opening.y) {
                drawOval(color, point.offset() - Offset(1.3f, 0f), Size(2.6f, 3.8f))
            } else {
                clipInScene(bowl, art.path(bowl.geometry.mask("Bowl_ContentMask"))) {
                    drawOval(color, point.offset() - Offset(1.3f, 0f), Size(2.6f, 3.8f))
                }
            }
        }
    }
    drawLayer(art, R.drawable.art_prep_bowl_front, bowl)
}

private fun DrawScope.drawSlice(
    art: WorkbenchArt,
    item: ShelfIngredient,
    ingredients: Map<WorkbenchIngredientArt, Painter>,
    color: Color,
    progress: Float,
    motion: Float,
    overlay: WorkbenchOverlay?,
) {
    val board = PreparationAssetGeometry.cuttingBoard
    val work = SceneTransform(board, board.anchor("base"), ScenePoint(64f, WorkbenchLayout.WORK_BOTTOM - 8f), 0.31f)
    val cut = work.place(board.anchor("work_center"))
    drawLayer(art, R.drawable.art_prep_cutting_board, work)
    val cutModel = item.visual.preparedArt(PreparedForm.CUT)
    if (progress < 0.5f) {
        drawIngredient(ingredients.getValue(item.visual.art), item.visual.art, cut, 24f)
    } else if (cutModel == WorkbenchIngredientArt.LIME_WEDGE) {
        val wedge = ingredients.getValue(cutModel)
        val spread = 4f + 8f * progress
        drawIngredient(wedge, cutModel, cut + ScenePoint(-spread, 0f), 17f, rotation = -19f)
        drawIngredient(wedge, cutModel, cut + ScenePoint(spread, 3f), 17f, rotation = 14f)
    } else {
        drawPieces(cut, color, progress)
    }
    if (progress < 1f) {
        val knife = PreparationAssetGeometry.knife
        val blade =
            SceneTransform(
                knife,
                knife.anchor("cutting_edge"),
                cut - ScenePoint(8f * (1f - motion), 32f * (1f - motion)),
                0.27f,
                -14f * (1f - motion),
            )
        drawLayer(art, R.drawable.art_prep_knife, blade)
        overlay?.invoke(
            this,
            art,
            blade,
            listOf(knife.mask("Knife_CuttingEdge")),
            listOf(blade.place(knife.anchor("tip")), blade.place(knife.anchor("pivot"))),
        )
    }
    overlay?.invoke(this, art, work, listOf(board.mask("Board_WorkArea")), emptyList())
}

private fun DrawScope.drawOverlay(
    art: WorkbenchArt,
    frame: WorkbenchFrame,
    pour: PourTrajectory?,
    mixingTool: SceneTransform?,
    overlay: WorkbenchOverlay,
) {
    val vessel = frame.vessel
    val contacts = listOf(vessel.rimLeft, vessel.rimRight, vessel.floor, vessel.transform.targetAnchor)
    val flow = if (pour == null) emptyList() else listOf(pour.lip, pour.opening, pour.contact)
    overlay(art, vessel.transform, listOf(vessel.contentMask, vessel.openingMask), contacts + flow)
    frame.addition?.toolPose?.let { tool ->
        val mask = if (tool.geometry == PreparationAssetGeometry.jigger) "Jigger_ContentMask" else "Teaspoon_ContentMask"
        overlay(
            art,
            tool,
            listOf(tool.geometry.mask(mask)),
            tool.geometry.anchors.values
                .map(tool::place),
        )
    }
    mixingTool?.let { tool ->
        overlay(
            art,
            tool,
            emptyList(),
            tool.geometry.anchors.values
                .map(tool::place),
        )
    }
}
