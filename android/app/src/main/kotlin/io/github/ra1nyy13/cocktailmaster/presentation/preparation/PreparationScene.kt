package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ingredientArt
import io.github.ra1nyy13.cocktailmaster.presentation.ui.illustration.BarLamp
import kotlin.math.PI
import kotlin.math.sin

private const val SCENE_WIDTH = 364f
private const val SCENE_HEIGHT = 260f

/** Вычисляет условное заполнение по завершённым ADD и части текущего ADD. */
internal fun glassFill(
    steps: List<PreparationStep>,
    index: Int,
    progress: Float,
    ingredientCount: Int,
): Float {
    if (ingredientCount == 0) return 0f
    val reached = steps.take(index).count { it is PreparationStep.IngredientStep && it.action == IngredientAction.ADD }
    val current = steps.getOrNull(index) as? PreparationStep.IngredientStep
    val adding = if (current?.action == IngredientAction.ADD) progress else 0f
    return ((reached + adding) / ingredientCount).coerceIn(0f, 1f)
}

/** Рисует сцену барной стойки с условным объёмом и графикой текущего действия. */
@Composable
internal fun PreparationScene(
    fill: Float,
    modifier: Modifier = Modifier,
    action: IngredientAction? = null,
    stirring: Boolean = false,
    ingredientName: String? = null,
    progress: Float = 0f,
) {
    val wave = sin(progress * PI * if (stirring) 8 else 4).toFloat()
    BoxWithConstraints(modifier.aspectRatio(SCENE_WIDTH / SCENE_HEIGHT).clip(MaterialTheme.shapes.large)) {
        BarLamp(Modifier.matchParentSize())
        Image(
            painterResource(R.drawable.art_bar_bottle),
            null,
            Modifier.align(Alignment.BottomStart).offset(maxWidth * 0.17f, -maxHeight * 0.12f).fillMaxHeight(0.55f),
        )
        Image(
            painterResource(R.drawable.art_bar_citrus),
            null,
            Modifier.align(Alignment.BottomEnd).offset(-maxWidth * 0.16f, -maxHeight * 0.12f).fillMaxHeight(0.2f),
        )
        Canvas(Modifier.matchParentSize()) {
            scale(size.width / SCENE_WIDTH, size.height / SCENE_HEIGHT, Offset.Zero) {
                drawGlass(fill, if (stirring) wave else 0f)
                when {
                    stirring -> drawStir(wave)
                    action == IngredientAction.SQUEEZE -> drawSqueeze(progress)
                    action == IngredientAction.MUDDLE -> drawMuddle(wave)
                    action == IngredientAction.SLICE -> drawSlice(wave)
                }
            }
        }
        if (ingredientName != null && action != null) {
            val x = if (action == IngredientAction.ADD) 0.23f + progress * 0.17f else 0.4f
            val y = if (action == IngredientAction.ADD) 0.17f + progress * progress * 0.40f else 0.35f
            Image(
                painterResource(ingredientArt(ingredientName.trim().substringBefore(' ')).drawable),
                null,
                Modifier
                    .offset(maxWidth * x, maxWidth * y * (SCENE_HEIGHT / SCENE_WIDTH))
                    .size(maxWidth * 0.16f)
                    .graphicsLayer {
                        rotationZ =
                            when (action) {
                                IngredientAction.ADD -> progress * 64f
                                IngredientAction.SQUEEZE -> -25f
                                IngredientAction.MUDDLE -> 12f * wave
                                IngredientAction.SLICE -> 0f
                            }
                        scaleX = if (action == IngredientAction.SQUEEZE) 0.9f + 0.1f * wave else 1f
                        alpha = if (action == IngredientAction.ADD) (1f - progress * 0.85f) else 1f
                    },
            )
        }
    }
}

private fun DrawScope.drawGlass(
    fill: Float,
    wave: Float,
) {
    val glassColor = Color(0xFFB8CDD0)
    val glass =
        Path().apply {
            moveTo(143f, 65f)
            lineTo(221f, 65f)
            lineTo(210f, 207f)
            quadraticTo(209f, 218f, 200f, 218f)
            lineTo(164f, 218f)
            quadraticTo(155f, 218f, 154f, 207f)
            close()
        }
    drawOval(Color.Black.copy(alpha = 0.26f), Offset(132f, 209f), Size(100f, 22f))
    drawPath(glass, glassColor.copy(alpha = 0.14f))
    if (fill > 0f) {
        val surface = 217f - fill * 103f
        val liquid =
            Path().apply {
                moveTo(140f, surface)
                quadraticTo(181f, surface + 12f * wave, 223f, surface)
                lineTo(223f, 220f)
                lineTo(140f, 220f)
                close()
            }
        clipPath(glass) { drawPath(liquid, Color(0xFFD8A073).copy(alpha = 0.57f)) }
    }
    drawPath(glass, glassColor, style = Stroke(width = 2f))
    drawLine(glassColor.copy(alpha = 0.5f), Offset(151f, 78f), Offset(161f, 199f), strokeWidth = 3f)
}

private fun DrawScope.drawStir(wave: Float) {
    val spoon = Color(0xFFF0B38D)
    drawLine(spoon, Offset(188f + 22f * wave, 34f), Offset(181f - 18f * wave, 179f), strokeWidth = 4f)
    drawOval(spoon, Offset(177f - 18f * wave, 171f), Size(8f, 19f))
}

private fun DrawScope.drawSqueeze(progress: Float) {
    repeat(4) { index ->
        val fall = ((progress * 3f + index * 0.23f) % 1f)
        drawCircle(Color(0xFFA8BD75), 2f, Offset(165f + index * 9f, 104f + 58f * fall))
    }
}

private fun DrawScope.drawMuddle(wave: Float) {
    val pestle = Color(0xFFD8A073)
    val down = wave * 13f
    drawLine(pestle, Offset(204f, 38f + down), Offset(186f, 180f + down), strokeWidth = 8f)
    drawOval(pestle, Offset(178f, 173f + down), Size(15f, 14f))
}

private fun DrawScope.drawSlice(wave: Float) {
    val down = wave * 11f
    val blade =
        Path().apply {
            moveTo(158f, 85f + down)
            lineTo(217f, 67f + down)
            lineTo(224f, 96f + down)
            lineTo(165f, 105f + down)
            close()
        }
    drawPath(blade, Color(0xFFB8CDD0))
    drawLine(Color(0xFFD8A073), Offset(216f, 81f + down), Offset(245f, 75f + down), strokeWidth = 8f)
}
