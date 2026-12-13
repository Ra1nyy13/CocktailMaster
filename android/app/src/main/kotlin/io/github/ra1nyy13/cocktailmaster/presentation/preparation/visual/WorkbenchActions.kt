package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import kotlin.math.PI
import kotlin.math.sin

private val Steel = Color(0xFF91A9AE)
private val SteelEdge = Color(0xFFD4E5E3)
private val Guide = Color(0xFF72DAD1)

/** Кадр рабочей зоны с единым состоянием ёмкости и переноса. */
internal data class WorkbenchFrame(
    val elapsed: Long,
    val addition: AdditionFrame?,
    val vessel: WorkbenchVessel,
    val deposited: List<DepositedPortion>,
    val lid: Float,
    val shakeProgress: Float,
    val showGeometry: Boolean,
)

/** Векторные слои и разобранные контуры, общие для отрисовки и диагностики. */
internal class WorkbenchArt(
    val painters: Map<Int, Painter>,
    val paths: Map<String, Path>,
) {
    /** Даёт контур SVG без изменения координат исходного холста. */
    fun path(data: String): Path = paths.getValue(data)
}

private val vectorLayers =
    listOf(
        R.drawable.art_prep_glass_back,
        R.drawable.art_prep_glass_front,
        R.drawable.art_prep_glass_highlights,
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
    val painters = vectorLayers.associateWith { painterResource(it) }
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

/** Рисует ёмкость, исходные материалы и инструменты в согласованном порядке слоёв. */
internal fun DrawScope.drawWorkbenchActions(
    scene: SceneStep,
    frame: WorkbenchFrame,
    art: WorkbenchArt,
    ingredients: Map<Int, Painter>,
    accent: Color,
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
    val focusPainter = scene.focus?.let { ingredients[it.index] }
    val mixing = scene.mixing != null
    val agitation =
        when (scene.mixing) {
            MixingMethod.STIR -> sin(ActionAnimator.fraction(frame.elapsed) * 10f * PI.toFloat())
            MixingMethod.SHAKE -> sin(frame.shakeProgress * 12f * PI.toFloat())
            null -> 0f
        }
    val tilt = if (scene.mixing == MixingMethod.SHAKE && frame.lid >= 0.95f) agitation * 7f else 0f

    drawVesselShadow(vessel, if (mixing) accent else null)
    rotate(tilt, pose.place(ScenePoint(180f, 170f)).offset()) {
        drawVesselBack(vessel, art)
        val mask = art.path(vessel.contentMask)
        clipInScene(pose, mask) {
            if (fill > 0f) {
                val colorSource =
                    current?.takeIf { it.addition.contents.fillsVessel && (frame.addition?.transfer ?: 0f) > 0.12f }
                        ?: frame.deposited.lastOrNull { it.addition.contents.fillsVessel }
                val liquidColor = Color(colorSource?.ingredient?.visual?.argb ?: 0xFFA6ADCD)
                drawLiquid(vessel, surface, liquidColor, agitation)
            }
            frame.deposited.filterNot { it.addition.contents.fillsVessel }.forEach { portion ->
                val rest = vessel.restingPortion(portion.ingredient.index)
                val point = rest + ScenePoint(agitation * 3f, 0f)
                val painter = ingredients[portion.ingredient.index]
                val form =
                    if (scene.muddleInVessel && scene.focus == portion.ingredient && treatmentProgress(frame.elapsed) > 0.65f) {
                        PreparedForm.CRUSHED
                    } else {
                        portion.prepared
                    }
                if (painter != null) drawPortion(portion, painter, point, form = form)
            }
            if (copy != null && current != null && focusPainter != null && frame.addition?.phase == AdditionPhase.TRANSFER) {
                drawPortion(current, focusPainter, copy)
            }
            if (pour != null && current != null) {
                drawFlow(current, frame.addition.transfer, pour, inside = true)
            }
            if (stir != null) drawLayer(art, R.drawable.art_prep_bar_spoon, stir)
            if (muddle != null) drawLayer(art, R.drawable.art_prep_muddler, muddle)
        }
        drawVesselFront(vessel, art, if (mixing) accent else Steel, frame.lid)
    }
    if (stir != null) {
        clipRect(bottom = vessel.opening.y) { drawLayer(art, R.drawable.art_prep_bar_spoon, stir) }
    }
    if (muddle != null) {
        clipRect(bottom = vessel.opening.y) { drawLayer(art, R.drawable.art_prep_muddler, muddle) }
    }

    if (current != null && frame.addition != null) {
        if (pour != null) drawFlow(current, frame.addition.transfer, pour, inside = false)
        val tool = frame.addition.toolPose
        if (tool !=
            null
        ) {
            drawScoop(
                art,
                current.addition.tool,
                tool,
                Color(current.ingredient.visual.argb),
                current.addition.contents,
                frame.addition,
            )
        }
        if (copy != null && focusPainter != null) {
            if (frame.addition.phase == AdditionPhase.APPROACH) {
                drawPortion(current, focusPainter, copy, frame.addition.opacity)
            } else {
                clipRect(bottom = vessel.opening.y) { drawPortion(current, focusPainter, copy) }
            }
        }
    }
    if (focusPainter != null) drawTreatment(scene, frame, art, focusPainter)
    if (frame.showGeometry) drawGuides(art, frame, pour, stir ?: muddle)
}

private fun DrawScope.drawLayer(
    art: WorkbenchArt,
    @DrawableRes layer: Int,
    pose: SceneTransform,
    alpha: Float = 1f,
) = drawAsset(art.painters.getValue(layer), pose, alpha)

private fun DrawScope.drawVesselShadow(
    vessel: WorkbenchVessel,
    accent: Color?,
) {
    val base = vessel.transform.targetAnchor.offset()
    val width = (vessel.rimRight.x - vessel.rimLeft.x) * 1.04f
    if (accent != null) drawOval(accent.copy(alpha = 0.28f), base - Offset(width * 0.61f, 6f), Size(width * 1.22f, 12f))
    drawOval(Color.Black.copy(alpha = 0.20f), base - Offset(width / 2f, 4f), Size(width, 8f))
}

private fun DrawScope.drawVesselBack(
    vessel: WorkbenchVessel,
    art: WorkbenchArt,
) {
    if (vessel.shaker) {
        withAssetTransform(vessel.transform) { drawPath(art.path(vessel.contentMask), Steel.copy(alpha = 0.23f)) }
    } else {
        drawLayer(art, R.drawable.art_prep_glass_back, vessel.transform)
    }
}

private fun DrawScope.drawVesselFront(
    vessel: WorkbenchVessel,
    art: WorkbenchArt,
    light: Color,
    cap: Float,
) {
    if (vessel.shaker) {
        withAssetTransform(vessel.transform) {
            drawPath(art.path(vessel.contentMask), light.copy(alpha = 0.82f), style = Stroke(3.2f))
            drawOval(light.copy(alpha = 0.78f), Offset(106f, 120f), Size(148f, 12f), style = Stroke(1.6f))
            val y = 31f + 84f * cap.coerceIn(0f, 1f)
            drawRoundRect(Steel, Offset(105f, y), Size(150f, 12f), CornerRadius(4f))
            drawRoundRect(Steel, Offset(138f, y - 16f), Size(84f, 18f), CornerRadius(5f))
            drawLine(SteelEdge, Offset(143f, y - 11f), Offset(217f, y - 11f), 1.4f)
        }
    } else {
        drawLayer(art, R.drawable.art_prep_glass_front, vessel.transform)
        drawLayer(art, R.drawable.art_prep_glass_highlights, vessel.transform)
    }
}

private fun DrawScope.clipInScene(
    pose: SceneTransform,
    localPath: Path,
    block: DrawScope.() -> Unit,
) {
    val path =
        Path().apply {
            addPath(localPath)
            transform(pose.canvasMatrix())
        }
    clipPath(path) { block() }
}

private fun DrawScope.drawLiquid(
    vessel: WorkbenchVessel,
    surface: Float,
    color: Color,
    agitation: Float,
) {
    val left = vessel.rimLeft.x - 6f
    val right = vessel.rimRight.x + 6f
    val base = vessel.transform.targetAnchor.y
    val liquid =
        Path().apply {
            moveTo(left, surface)
            quadraticTo(vessel.opening.x, surface + agitation * 7f, right, surface)
            lineTo(right, base)
            lineTo(left, base)
            close()
        }
    drawPath(liquid, color.copy(alpha = 0.68f))
    val thickness = (vessel.floor.y - surface).coerceIn(1f, 6f)
    drawOval(color.copy(alpha = 0.42f), Offset(left, surface - thickness / 2f), Size(right - left, thickness))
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
            if ((point.y >= trajectory.opening.y) == inside) drawCircle(color.copy(alpha = opacity), 1.2f + i % 3 * 0.45f, point.offset())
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
    tool: AdditionTool,
    pose: SceneTransform,
    color: Color,
    form: VisualForm,
    frame: AdditionFrame,
) {
    val jigger = tool == AdditionTool.JIGGER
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
                        drawCircle(
                            color.copy(alpha = frame.opacity),
                            if (jigger) 5f else 4f,
                            center + Offset((index % 4 - 1.5f) * spread, index / 4 * 13f),
                        )
                    }
                }
            }
        }
    }
    drawLayer(art, after, pose, frame.opacity)
}

private fun DrawScope.drawPortion(
    portion: DepositedPortion,
    painter: Painter,
    center: ScenePoint,
    alpha: Float = 1f,
    form: PreparedForm? = portion.prepared,
) {
    val color = Color(portion.ingredient.visual.argb).copy(alpha = alpha)
    when {
        form == PreparedForm.CUT -> drawPieces(center, color, 1f)
        form == PreparedForm.CRUSHED -> drawOval(color, center.offset() - Offset(8f, 2f), Size(16f, 5f))
        portion.addition.contents == VisualForm.GRANULAR ->
            for (index in 0..6) {
                drawCircle(color, 1.25f, center.offset() + Offset((index % 4 - 1.5f) * 2.4f, index / 4 * 2.2f - 1f))
            }
        else -> drawIngredient(painter, portion.ingredient, center, 16f, alpha)
    }
}

private fun DrawScope.drawIngredient(
    painter: Painter,
    item: ShelfIngredient,
    center: ScenePoint,
    size: Float,
    alpha: Float = 1f,
    rotation: Float = 0f,
) {
    val model = item.visual.art.geometry
    drawAsset(
        painter,
        SceneTransform(model, model.bounds.center, center, size / maxOf(model.bounds.width, model.bounds.height), rotation),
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

private fun treatmentProgress(elapsed: Long): Float =
    ActionAnimator.fraction(elapsed - SceneTiming.READ, SceneTiming.APPROACH + SceneTiming.TRANSFER)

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
) {
    val elapsed = frame.elapsed
    if (elapsed < SceneTiming.READ) return
    val item = scene.focus ?: return
    val color = Color(item.visual.argb)
    val progress = treatmentProgress(elapsed)
    val motion = ActionAnimator.pulse(elapsed, 2)
    when (scene.action) {
        IngredientAction.SQUEEZE -> drawSqueeze(art, item, painter, color, progress, motion)
        IngredientAction.SLICE -> drawSlice(art, item, painter, color, progress, motion, frame.showGeometry)
        IngredientAction.MUDDLE ->
            if (!scene.muddleInVessel) {
                val bowl = treatmentBowl()
                val contact = bowl.place(bowl.geometry.anchor("interior_floor")) - ScenePoint(0f, 3f)
                drawLayer(art, R.drawable.art_prep_bowl_back, bowl)
                clipInScene(bowl, art.path(bowl.geometry.mask("Bowl_ContentMask"))) {
                    if (progress < 0.75f) {
                        drawIngredient(painter, item, contact - ScenePoint(0f, 4f), 18f)
                    } else {
                        drawPieces(contact, color, progress)
                    }
                }
                val tool = if (progress < 1f) muddlerAt(contact, motion) else null
                if (tool != null) drawLayer(art, R.drawable.art_prep_muddler, tool)
                drawLayer(art, R.drawable.art_prep_bowl_front, bowl)
                if (frame.showGeometry) {
                    drawOutline(art, bowl, "Bowl_ContentMask")
                    drawMark(contact)
                    if (tool != null) drawMark(tool.place(tool.geometry.anchor("contact")))
                }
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
        drawIngredient(painter, item, fruit, 33f * (1f - motion * 0.16f), rotation = -18f + motion * 22f)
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
    painter: Painter,
    color: Color,
    progress: Float,
    motion: Float,
    diagnostic: Boolean,
) {
    val board = PreparationAssetGeometry.cuttingBoard
    val work = SceneTransform(board, board.anchor("base"), ScenePoint(64f, WorkbenchLayout.WORK_BOTTOM - 8f), 0.31f)
    val cut = work.place(board.anchor("work_center"))
    drawLayer(art, R.drawable.art_prep_cutting_board, work)
    if (progress < 0.5f) {
        drawIngredient(painter, item, cut, 24f)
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
        if (diagnostic) {
            drawOutline(art, blade, "Knife_CuttingEdge")
            drawMark(blade.place(knife.anchor("tip")))
            drawMark(blade.place(knife.anchor("pivot")))
        }
    }
    if (diagnostic) drawOutline(art, work, "Board_WorkArea")
}

private fun DrawScope.drawGuides(
    art: WorkbenchArt,
    frame: WorkbenchFrame,
    pour: PourTrajectory?,
    mixingTool: SceneTransform?,
) {
    val vessel = frame.vessel
    withAssetTransform(vessel.transform) {
        drawPath(art.path(vessel.contentMask), Guide.copy(alpha = 0.75f), style = Stroke(1.6f))
        drawPath(art.path(vessel.openingMask), Guide.copy(alpha = 0.80f), style = Stroke(1.6f))
    }
    drawLine(Guide.copy(alpha = 0.5f), vessel.maxFillLeft.offset(), vessel.maxFillRight.offset(), 0.65f)
    listOf(vessel.rimLeft, vessel.rimRight, vessel.floor, vessel.transform.targetAnchor).forEach { drawMark(it) }
    if (pour != null) {
        drawMark(pour.lip)
        drawMark(pour.opening)
        drawMark(pour.contact)
    }
    frame.addition?.toolPose?.let { tool ->
        val mask = if (tool.geometry == PreparationAssetGeometry.jigger) "Jigger_ContentMask" else "Teaspoon_ContentMask"
        drawOutline(art, tool, mask)
        tool.geometry.anchors.values
            .forEach { drawMark(tool.place(it)) }
    }
    mixingTool?.let { tool ->
        tool.geometry.anchors.values
            .forEach { drawMark(tool.place(it)) }
    }
}

private fun DrawScope.drawOutline(
    art: WorkbenchArt,
    pose: SceneTransform,
    mask: String,
) {
    withAssetTransform(pose) { drawPath(art.path(pose.geometry.mask(mask)), Guide, style = Stroke(2.4f)) }
}

private fun DrawScope.drawMark(point: ScenePoint) {
    drawCircle(Guide, 2.2f, point.offset())
    drawCircle(Color(0xFF1E3231), 2.2f, point.offset(), style = Stroke(0.7f))
}
