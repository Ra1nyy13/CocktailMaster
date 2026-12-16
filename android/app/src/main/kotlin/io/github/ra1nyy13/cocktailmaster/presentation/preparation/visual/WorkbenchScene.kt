package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalDarkTheme

/** Отображает ингредиенты и работу инструментов на одной поверхности с общей перспективой. */
@Composable
internal fun WorkbenchScene(
    scene: SceneStep,
    elapsed: Long,
    modifier: Modifier = Modifier,
    capProgress: Float = 0f,
    shakeProgress: Float = 0f,
    overlay: WorkbenchOverlay? = null,
) {
    val layout = remember(scene.shelf) { WorkbenchLayout(scene.shelf) }
    val vessel = remember(scene.shaker) { WorkbenchVessel(scene.shaker) }
    val frame = scene.addition?.let { ActionAnimator.addition(it.addition.tool, elapsed, vessel, it.ingredient.index) }
    val deposited = scene.deposited(frame)
    val shelfPortions = scene.shelfPortions(frame)
    val approvedArt = rememberWorkbenchArt(vessel)
    val motion by animateFloatAsState(shakeProgress, tween(225), label = "workbench-shake")
    val surfaces = MaterialTheme.colorScheme
    val counter =
        painterResource(if (LocalDarkTheme.current) R.drawable.art_prep_bar_counter_dark else R.drawable.art_prep_bar_counter_light)
    val painters =
        scene.shelf
            .flatMap { listOf(it.visual.art, it.visual.preparedArt(PreparedForm.CUT)) }
            .distinct()
            .associateWith { painterResource(it.drawable) }
    val focusAlpha =
        scene.shelf.associate { item ->
            val light by animateFloatAsState(if (item == scene.focus) 1f else 0.34f, tween(160), label = "ingredient-focus")
            item.index to light
        }
    BoxWithConstraints(
        modifier
            .aspectRatio(WorkbenchLayout.WIDTH / layout.height)
            .clip(MaterialTheme.shapes.large)
            .background(surfaces.surfaceVariant),
    ) {
        val units = maxWidth / WorkbenchLayout.WIDTH
        val narrow = maxWidth < 260.dp
        val caption = MaterialTheme.typography.labelSmall
        val labelStyle = if (narrow) caption.copy(fontSize = 11.sp, lineHeight = 14.sp) else caption
        Canvas(Modifier.matchParentSize().testTag("workbench")) {
            val fit = size.width / WorkbenchLayout.WIDTH
            scale(fit, fit, Offset.Zero) {
                drawCounterSurface(counter, layout.surface)
                drawWorkbenchActions(
                    scene,
                    WorkbenchFrame(elapsed, frame, vessel, deposited, capProgress, motion),
                    approvedArt,
                    painters,
                    surfaces.primary,
                    overlay,
                )
                scene.shelf.forEach { item ->
                    val status = item.shelfStatus(shelfPortions)
                    if (status != ShelfStatus.CONSUMED) {
                        val slot = layout.slots.getValue(item.row.id)
                        val painter = painters.getValue(item.visual.art)
                        val alpha = focusAlpha.getValue(item.index)
                        drawCounterModel(slot, painter, alpha, if (item == scene.focus) surfaces.primary else null)
                    }
                }
            }
        }
        scene.shelf.forEach { item ->
            key(item.row.id) {
                val slot = layout.slots.getValue(item.row.id)
                val focused = item == scene.focus
                val status = item.shelfStatus(shelfPortions)
                val description =
                    stringResource(
                        when (status) {
                            ShelfStatus.READY -> if (focused) R.string.visual_shelf_active else R.string.visual_shelf_ready
                            ShelfStatus.USED -> R.string.visual_shelf_used
                            ShelfStatus.CONSUMED -> R.string.visual_shelf_consumed
                        },
                    )
                Text(
                    text = if (status == ShelfStatus.READY) item.row.name else "${item.row.name} ✓",
                    modifier =
                        Modifier
                            .offset(units * (slot.contact.x - slot.labelWidth / 2f), units * (slot.contact.y + 3f))
                            .width(units * slot.labelWidth)
                            .testTag("shelf-${item.row.id}")
                            .semantics {
                                selected = focused
                                stateDescription = description
                            },
                    style = labelStyle,
                    color = surfaces.onSurface,
                    maxLines = if (narrow) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Отрисовывает неподвижную стойку, стакан и модели в выделенной области. */
@Composable
internal fun WorkbenchStillLife(
    modifier: Modifier = Modifier,
    models: Map<String, WorkbenchIngredientArt> = emptyMap(),
    drinkColor: Color? = null,
) {
    val layout = remember(models) { WorkbenchLayout(models) }
    val vessel = remember { WorkbenchVessel(shaker = false) }
    val art = rememberStillGlassArt(vessel, hasDrink = drinkColor != null)
    val counter =
        painterResource(if (LocalDarkTheme.current) R.drawable.art_prep_bar_counter_dark else R.drawable.art_prep_bar_counter_light)
    val ingredients = models.values.distinct().associateWith { painterResource(it.drawable) }
    Canvas(
        modifier
            .aspectRatio(WorkbenchLayout.WIDTH / layout.height)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        val fit = minOf(size.width / WorkbenchLayout.WIDTH, size.height / layout.height)
        translate(left = (size.width - WorkbenchLayout.WIDTH * fit) / 2f, top = (size.height - layout.height * fit) / 2f) {
            scale(fit, fit, Offset.Zero) {
                drawCounterSurface(counter, layout.surface)
                drawStillGlass(vessel, art, drinkColor)
                models.forEach { (id, model) -> drawCounterModel(layout.slots.getValue(id), ingredients.getValue(model), 1f, null) }
            }
        }
    }
}

private fun DrawScope.drawCounterSurface(
    painter: Painter,
    surface: CounterSurface,
) {
    val size = Size(surface.geometry.width, surface.geometry.height)
    surface.strips.forEach { strip ->
        clipRect(top = strip.top, right = WorkbenchLayout.WIDTH, bottom = strip.bottom) {
            withTransform({
                translate(top = strip.top - strip.sourceTop * strip.scaleY)
                scale(surface.horizontalScale, strip.scaleY, Offset.Zero)
            }) {
                with(painter) { draw(size) }
            }
        }
    }
}

private fun DrawScope.drawCounterModel(
    slot: CounterSlot,
    painter: Painter,
    alpha: Float,
    light: Color?,
) {
    val contact = slot.contact.offset()
    val width =
        slot.transform
            .visibleBounds()
            .width
            .coerceAtLeast(10f)
    if (light != null) {
        scale(1f, 0.24f, contact) {
            val radius = width * 0.85f + 5f
            drawCircle(Brush.radialGradient(listOf(light.copy(alpha = 0.56f), Color.Transparent), contact, radius), radius, contact)
        }
    }
    drawOval(Color.Black.copy(alpha = 0.27f * alpha), contact - Offset(width / 2f, 2f), Size(width, 4f))
    drawAsset(painter, slot.transform, alpha)
}

/** Отрисовывает слой на полном исходном холсте, включая прозрачные поля. */
internal fun DrawScope.drawAsset(
    painter: Painter,
    transform: SceneTransform,
    alpha: Float = 1f,
    colorFilter: ColorFilter? = null,
) = withAssetTransform(transform) {
    with(painter) { draw(Size(transform.geometry.width, transform.geometry.height), alpha = alpha, colorFilter = colorFilter) }
}

/** Применяет ту же матрицу к рисунку, контуру маски и диагностике. */
internal fun DrawScope.withAssetTransform(
    pose: SceneTransform,
    block: DrawScope.() -> Unit,
) = withTransform({ transform(pose.canvasMatrix()) }, block)

/** Переводит общий преобразователь сцены в матрицу Compose Canvas. */
internal fun SceneTransform.canvasMatrix(): Matrix {
    val origin = place(ScenePoint(0f, 0f))
    val horizontal = place(ScenePoint(1f, 0f)) - origin
    val vertical = place(ScenePoint(0f, 1f)) - origin
    return Matrix().apply {
        this[0, 0] = horizontal.x
        this[0, 1] = horizontal.y
        this[1, 0] = vertical.x
        this[1, 1] = vertical.y
        this[3, 0] = origin.x
        this[3, 1] = origin.y
    }
}

internal fun ScenePoint.offset() = Offset(x, y)
