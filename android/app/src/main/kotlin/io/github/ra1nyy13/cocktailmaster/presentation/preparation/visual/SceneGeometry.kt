package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Точка в локальном холсте ресурса либо в логических координатах сцены. */
internal data class ScenePoint(
    val x: Float,
    val y: Float,
) {
    operator fun plus(other: ScenePoint) = ScenePoint(x + other.x, y + other.y)

    operator fun minus(other: ScenePoint) = ScenePoint(x - other.x, y - other.y)

    operator fun times(factor: Float) = ScenePoint(x * factor, y * factor)
}

/** Границы непрозрачного силуэта без прозрачных полей холста. */
internal data class SceneBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width get() = right - left
    val height get() = bottom - top
    val center get() = ScenePoint((left + right) / 2f, (top + bottom) / 2f)
}

/** Исходный холст, видимые границы, опоры и контуры масок. */
internal data class AssetGeometry(
    val width: Float,
    val height: Float,
    val bounds: SceneBounds,
    val anchors: Map<String, ScenePoint>,
    val masks: Map<String, String> = emptyMap(),
) {
    /** Возвращает именованную точку в исходном viewBox. */
    fun anchor(name: String): ScenePoint = anchors.getValue(name)

    /** Возвращает SVG-команды контура в исходном viewBox. */
    fun mask(name: String): String = masks.getValue(name)
}

/** Переводит общий viewBox в сцену вокруг выбранной опоры с единым масштабом обеих осей. */
internal data class SceneTransform(
    val geometry: AssetGeometry,
    val localAnchor: ScenePoint,
    val targetAnchor: ScenePoint,
    val scale: Float,
    val degrees: Float = 0f,
) {
    /** Переводит произвольную точку исходного ресурса в сцену. */
    fun place(local: ScenePoint): ScenePoint {
        val angle = degrees * PI.toFloat() / 180f
        val delta = (local - localAnchor) * scale
        return targetAnchor + ScenePoint(delta.x * cos(angle) - delta.y * sin(angle), delta.x * sin(angle) + delta.y * cos(angle))
    }

    /** Возвращает точку сцены в исходный viewBox без потери масштаба и поворота. */
    fun unplace(scene: ScenePoint): ScenePoint {
        val angle = -degrees * PI.toFloat() / 180f
        val delta = (scene - targetAnchor) * (1f / scale)
        return localAnchor + ScenePoint(delta.x * cos(angle) - delta.y * sin(angle), delta.x * sin(angle) + delta.y * cos(angle))
    }

    /** Возвращает охватывающий прямоугольник видимого силуэта после преобразования. */
    fun visibleBounds(): SceneBounds {
        val bounds = geometry.bounds
        val corners =
            listOf(
                place(ScenePoint(bounds.left, bounds.top)),
                place(ScenePoint(bounds.right, bounds.top)),
                place(ScenePoint(bounds.left, bounds.bottom)),
                place(ScenePoint(bounds.right, bounds.bottom)),
            )
        return SceneBounds(corners.minOf { it.x }, corners.minOf { it.y }, corners.maxOf { it.x }, corners.maxOf { it.y })
    }
}
