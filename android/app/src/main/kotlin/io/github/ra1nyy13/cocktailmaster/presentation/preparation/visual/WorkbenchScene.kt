package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout
import kotlin.math.PI
import kotlin.math.sin

private val Steel = Color(0xFF91A9AE)
private val SteelEdge = Color(0xFFD4E5E3)
private val Board = Color(0xFF875C45)

/** Рисует рабочую зону и полку из снимка плана и времени текущего воспроизведения. */
@Composable
internal fun WorkbenchScene(
    scene: SceneStep,
    elapsed: Long,
    modifier: Modifier = Modifier,
    capProgress: Float = 0f,
    shakeProgress: Float = 0f,
) {
    val frame = scene.addition?.let { ActionAnimator.addition(it.addition.tool, elapsed, it.ingredient.index) }
    val deposited = scene.deposited(frame)
    val motion by animateFloatAsState(shakeProgress, tween(225), label = "workbench-shake")
    val surfaces = MaterialTheme.colorScheme
    val focused = scene.focus
    val workItem = focused?.let { painterResource(it.visual.art.drawable) }
    val portionPainters =
        deposited.associate { it.ingredient.index to painterResource(it.ingredient.visual.art.drawable) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(WorkbenchGeometry.WIDTH / WorkbenchGeometry.HEIGHT)
                .clip(MaterialTheme.shapes.large)
                .background(surfaces.surfaceVariant)
                .testTag("workbench"),
        ) {
            scale(size.width / WorkbenchGeometry.WIDTH, size.height / WorkbenchGeometry.HEIGHT, Offset.Zero) {
                val glassLight = if (scene.mixing != null) surfaces.primary else Steel
                drawOval(surfaces.onSurface.copy(alpha = 0.13f), Offset(85f, 207f), Size(190f, 17f))
                val agitation =
                    when (scene.mixing) {
                        MixingMethod.STIR -> sin(ActionAnimator.fraction(elapsed) * 10f * PI.toFloat())
                        MixingMethod.SHAKE -> sin(motion * 12f * PI.toFloat())
                        null -> 0f
                    }
                val vessel = vesselPath()
                val flow = scene.addition?.takeIf { it.addition.tool != AdditionTool.DIRECT }?.let { frame?.transfer ?: 0f } ?: 0f
                val tilt = if (scene.mixing == MixingMethod.SHAKE && capProgress >= 0.95f) agitation * 7f else 0f
                rotate(tilt, Offset(180f, 170f)) {
                    drawVessel(scene, deposited, portionPainters, flow, agitation, capProgress, glassLight, vessel)
                }
                if (frame != null && workItem != null) {
                    drawAddition(scene.addition, frame, workItem, vessel)
                }
                if (workItem != null) drawTreatment(scene, elapsed, workItem, Color(focused.visual.argb))
                if (scene.mixing == MixingMethod.STIR) drawStir(elapsed)
            }
        }
        Shelf(scene, deposited)
    }
}

@Composable
private fun Shelf(
    scene: SceneStep,
    deposited: List<DepositedPortion>,
) {
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val slot = with(LocalDensity.current) { 86.dp.roundToPx() }
    LaunchedEffect(scene.focus?.index, slot, scroll.viewportSize) {
        val index = scene.focus?.index ?: return@LaunchedEffect
        val start = index * slot
        when {
            start < scroll.value -> scroll.animateScrollTo(start)
            start + slot > scroll.value + scroll.viewportSize -> scroll.animateScrollTo(start + slot - scroll.viewportSize)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .testTag("workbench-shelf"),
        horizontalArrangement = Arrangement.spacedBy(Layout.space8),
    ) {
        scene.shelf.forEach { item ->
            key(item.row.id) {
                val focused = item == scene.focus
                val status = item.shelfStatus(deposited)
                val light by animateFloatAsState(if (focused) 1f else 0.34f, tween(160), label = "ingredient-focus")
                val statusText =
                    stringResource(
                        when (status) {
                            ShelfStatus.READY -> if (focused) R.string.visual_shelf_active else R.string.visual_shelf_ready
                            ShelfStatus.USED -> R.string.visual_shelf_used
                            ShelfStatus.CONSUMED -> R.string.visual_shelf_consumed
                        },
                    )
                Column(
                    Modifier
                        .width(78.dp)
                        .testTag("shelf-${item.row.id}")
                        .semantics {
                            selected = focused
                            stateDescription = statusText
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(49.dp), contentAlignment = Alignment.Center) {
                        if (focused) {
                            Canvas(Modifier.align(Alignment.BottomCenter).size(68.dp, 21.dp)) {
                                scale(1f, 0.42f, center) {
                                    drawCircle(
                                        Brush.radialGradient(listOf(colors.primary.copy(alpha = 0.43f), Color.Transparent)),
                                        size.width / 2,
                                    )
                                }
                            }
                        }
                        if (status != ShelfStatus.CONSUMED) {
                            Image(painterResource(item.visual.art.drawable), null, Modifier.size(42.dp, 46.dp).alpha(light))
                        }
                        if (status != ShelfStatus.READY) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(end = Layout.space4).size(12.dp),
                                tint = colors.primary,
                            )
                        }
                    }
                    Text(
                        item.row.name,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurface,
                    )
                }
            }
        }
    }
}

private fun vesselPath() =
    Path().apply {
        moveTo(WorkbenchGeometry.LEFT, WorkbenchGeometry.RIM)
        lineTo(WorkbenchGeometry.RIGHT, WorkbenchGeometry.RIM)
        lineTo(WorkbenchGeometry.INNER_RIGHT, WorkbenchGeometry.BASE - 7f)
        quadraticTo(WorkbenchGeometry.INNER_RIGHT - 1f, WorkbenchGeometry.BASE, WorkbenchGeometry.INNER_RIGHT - 10f, WorkbenchGeometry.BASE)
        lineTo(WorkbenchGeometry.INNER_LEFT + 10f, WorkbenchGeometry.BASE)
        quadraticTo(WorkbenchGeometry.INNER_LEFT + 1f, WorkbenchGeometry.BASE, WorkbenchGeometry.INNER_LEFT, WorkbenchGeometry.BASE - 7f)
        close()
    }

private fun DrawScope.drawVessel(
    scene: SceneStep,
    deposited: List<DepositedPortion>,
    painters: Map<Int, Painter>,
    incoming: Float,
    agitation: Float,
    cap: Float,
    light: Color,
    clip: Path,
) {
    drawPath(clip, Steel.copy(alpha = if (scene.shaker) 0.23f else 0.12f))
    clipPath(clip) {
        val pending = scene.addition?.takeIf { incoming > 0f && incoming < 1f }
        val liquidCount = deposited.count { it.addition.tool != AdditionTool.DIRECT } + if (pending == null) 0f else incoming
        if (liquidCount > 0f) {
            val color = (pending ?: deposited.lastOrNull { it.addition.tool != AdditionTool.DIRECT })?.ingredient?.visual?.argb
            val top = WorkbenchGeometry.BASE - (liquidCount / scene.shelf.size.coerceAtLeast(1)).coerceAtMost(1f) * 70f
            val liquid =
                Path().apply {
                    moveTo(98f, top)
                    quadraticTo(180f, top + agitation * 9f, 262f, top)
                    lineTo(262f, 218f)
                    lineTo(98f, 218f)
                    close()
                }
            drawPath(liquid, Color(color ?: 0xFFA6ADCD).copy(alpha = 0.57f))
        }
        deposited.filter { it.addition.tool == AdditionTool.DIRECT }.forEach { portion ->
            val slot = portion.ingredient.index
            val position = WorkbenchGeometry.restingPortion(slot)
            val displaced = position.copy(x = position.x + agitation * (if (slot % 2 == 0) 7f else -7f))
            val painter = painters[slot]
            when (portion.prepared) {
                PreparedForm.CUT -> drawPieces(displaced, Color(portion.ingredient.visual.argb), 1f)
                PreparedForm.CRUSHED -> drawOval(Color(portion.ingredient.visual.argb), displaced.offset() - Offset(10f, 4f), Size(20f, 8f))
                else -> if (painter != null) drawModel(painter, displaced, 20f)
            }
        }
    }
    drawPath(clip, light.copy(alpha = 0.82f), style = Stroke(if (scene.shaker) 3.2f else 2f))
    drawOval(light.copy(alpha = 0.78f), Offset(106f, 120f), Size(148f, 12f), style = Stroke(1.6f))
    if (scene.shaker) {
        val y = 31f + 84f * cap.coerceIn(0f, 1f)
        drawRoundRect(Steel, Offset(105f, y), Size(150f, 12f), CornerRadius(4f))
        drawRoundRect(Steel, Offset(138f, y - 16f), Size(84f, 18f), CornerRadius(5f))
        drawLine(SteelEdge, Offset(143f, y - 11f), Offset(217f, y - 11f), 1.4f)
    }
}

private fun DrawScope.drawAddition(
    portion: DepositedPortion,
    frame: AdditionFrame,
    painter: Painter,
    vessel: Path,
) {
    val pose = frame.pose ?: return
    val color = Color(portion.ingredient.visual.argb)
    if (frame.displayingCopy) {
        val render: DrawScope.() -> Unit = {
            if (portion.prepared == PreparedForm.CUT) {
                drawPieces(pose.anchor, color, 1f)
            } else {
                drawModel(painter, pose.anchor, 20f, pose.degrees)
            }
        }
        if (pose.anchor.y > WorkbenchGeometry.RIM + 10f) clipPath(vessel) { render() } else render()
        return
    }
    translate(pose.anchor.x, pose.anchor.y) {
        rotate(pose.degrees, Offset.Zero) {
            when (portion.addition.tool) {
                AdditionTool.JIGGER -> drawJigger(color, portion.addition.contents, 1f - frame.transfer)
                AdditionTool.SPOON -> drawSpoon(color, portion.addition.contents, 1f - frame.transfer)
                AdditionTool.DIRECT -> Unit
            }
        }
    }
    if (frame.transfer > 0f && frame.transfer < 1f) {
        when (portion.addition.contents) {
            VisualForm.GRANULAR, VisualForm.SOLID -> {
                for (i in 0..7) {
                    val t = (frame.transfer * 6f + i / 8f) % 1f
                    val point = ActionAnimator.particle(pose.anchor, frame.target, t, (i - 3.5f) * 2.4f)
                    drawCircle(color, 1.7f + (i % 3) * 0.55f, point.offset())
                }
            }
            else -> {
                val viscous = portion.addition.contents == VisualForm.VISCOUS
                val stream =
                    Path().apply {
                        moveTo(pose.anchor.x, pose.anchor.y)
                        quadraticTo(pose.anchor.x - if (viscous) 3f else 0f, 127f, frame.target.x, frame.target.y)
                    }
                drawPath(stream, color.copy(alpha = 0.92f), style = Stroke(if (viscous) 5f else 3.2f))
                drawOval(color.copy(alpha = 0.32f), frame.target.offset() - Offset(12f, 3f), Size(24f, 6f), style = Stroke(1.4f))
            }
        }
    }
}

private fun DrawScope.drawJigger(
    color: Color,
    form: VisualForm,
    remaining: Float,
) {
    val body =
        Path().apply {
            moveTo(-46f, 0f)
            lineTo(0f, 0f)
            lineTo(-17f, 23f)
            lineTo(-29f, 23f)
            close()
        }
    drawPath(body, Steel)
    if (remaining > 0f) clipPath(body) { drawContents(Offset(-24f, 12f), color, form, remaining) }
    drawPath(body, SteelEdge, style = Stroke(1.3f))
    drawLine(SteelEdge, Offset(-46f, 0f), Offset.Zero, 2.1f)
}

private fun DrawScope.drawSpoon(
    color: Color,
    form: VisualForm,
    remaining: Float,
) {
    drawLine(Steel, Offset(-85f, 2f), Offset(-21f, 3f), 4f)
    drawOval(SteelEdge, Offset(-30f, -6f), Size(30f, 14f))
    drawContents(Offset(-16f, 1f), color, form, remaining)
}

private fun DrawScope.drawContents(
    center: Offset,
    color: Color,
    form: VisualForm,
    remaining: Float,
) {
    if (remaining <= 0f) return
    if (form == VisualForm.GRANULAR || form == VisualForm.SOLID) {
        repeat((8f * remaining).toInt().coerceAtLeast(1)) { index ->
            drawCircle(color, 2.2f, center + Offset((index % 4 - 1.5f) * 5.2f, (index / 4 - 0.5f) * 5f))
        }
    } else {
        drawOval(color, center - Offset(11f * remaining, 4.5f), Size(22f * remaining, 9f))
    }
}

private fun DrawScope.drawTreatment(
    scene: SceneStep,
    elapsed: Long,
    painter: Painter,
    color: Color,
) {
    val progress = ActionAnimator.fraction(elapsed - SceneTiming.READ, SceneTiming.APPROACH + SceneTiming.TRANSFER)
    val motion = ActionAnimator.pulse(elapsed, 2)
    if (elapsed < SceneTiming.READ) return
    when (scene.action) {
        IngredientAction.SQUEEZE -> {
            val fruit = ScenePoint(75f, 65f)
            if (progress < 1f) {
                scale(1f + 0.13f * motion, 1f - 0.28f * motion, fruit.offset()) {
                    drawModel(painter, fruit, 35f)
                }
                for (i in 0..3) {
                    val t = (progress * 4f + i / 4f) % 1f
                    val drop = ActionAnimator.particle(ScenePoint(fruit.x, fruit.y + 13f), ScenePoint(75f, 110f), t, (i - 1.5f) * 5f)
                    drawOval(color, drop.offset(), Size(3.2f, 5f))
                }
            }
            translate(99f, 108f) { drawJigger(color, VisualForm.LIQUID, progress) }
        }
        IngredientAction.SLICE -> {
            drawRoundRect(Board, Offset(32f, 91f), Size(94f, 30f), CornerRadius(7f))
            val center = ScenePoint(75f, 96f)
            if (progress < 0.5f) drawModel(painter, center, 26f) else drawPieces(center, color, progress)
            val bladeY = 62f + 22f * motion
            if (progress < 1f) {
                drawLine(Board, Offset(22f, bladeY - 2f), Offset(47f, bladeY), 7f)
                val blade =
                    Path().apply {
                        moveTo(45f, bladeY - 5f)
                        lineTo(106f, bladeY - 7f)
                        lineTo(91f, bladeY + 9f)
                        lineTo(45f, bladeY + 9f)
                        close()
                    }
                drawPath(blade, SteelEdge)
            }
        }
        IngredientAction.MUDDLE -> {
            val center =
                if (scene.muddleInVessel) {
                    WorkbenchGeometry.restingPortion(checkNotNull(scene.focus).index)
                } else {
                    ScenePoint(64f, 109f)
                }
            if (!scene.muddleInVessel) {
                drawOval(Board, center.offset() - Offset(30f, 5f), Size(60f, 15f))
                if (progress < 0.75f) drawModel(painter, center, 25f) else drawPieces(center, color, progress)
            }
            if (progress < 1f) {
                val foot = center.offset() - Offset(0f, 34f * (1f - motion) + 2f)
                drawLine(Board, foot - Offset(0f, 72f), foot, 10f)
                drawOval(SteelEdge, foot - Offset(8f, 4f), Size(16f, 8f))
            }
        }
        null, IngredientAction.ADD -> Unit
    }
}

private fun DrawScope.drawStir(elapsed: Long) {
    val (bowl, handle) = ActionAnimator.stir(elapsed)
    drawLine(SteelEdge, bowl.offset(), handle.offset(), 3.8f)
    drawOval(Steel, bowl.offset() - Offset(8f, 2f), Size(16f, 7f))
}

private fun DrawScope.drawPieces(
    center: ScenePoint,
    color: Color,
    spread: Float,
) {
    repeat(3) { index ->
        val x = center.x + (index - 1) * 7f * spread
        val y = center.y + (index % 2 - 0.5f) * 5f
        drawArc(color, 32f + index * 36f, 163f, useCenter = true, Offset(x - 5f, y - 5f), Size(10f, 10f))
    }
}

private fun DrawScope.drawModel(
    painter: Painter,
    at: ScenePoint,
    width: Float,
    degrees: Float = 0f,
) {
    val ratio = (painter.intrinsicSize.height / painter.intrinsicSize.width).coerceIn(0.55f, 1.5f)
    val h = width * ratio
    rotate(degrees, at.offset()) {
        translate(at.x - width / 2f, at.y - h / 2f) {
            with(painter) { draw(Size(width, h)) }
        }
    }
}

private fun ScenePoint.offset() = Offset(x, y)
