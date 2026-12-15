package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientArt

/** Фиксированное место ингредиента на общем плане стойки. */
internal data class CounterSlot(
    val transform: SceneTransform,
    val labelWidth: Float,
) {
    val contact get() = transform.place(transform.geometry.anchor("base"))
}

/** Полоса ресурса, переводящая исходную высоту в адаптивную высоту сцены. */
internal data class CounterStrip(
    val sourceTop: Float,
    val top: Float,
    val bottom: Float,
    val scaleY: Float,
)

/** Удлиняет рабочую плоскость, сохраняя исходные пропорции задней кромки и переднего края. */
internal class CounterSurface(
    val front: Float,
) {
    val geometry = PreparationAssetGeometry.barCounterLight
    val horizontalScale = WorkbenchLayout.WIDTH / geometry.width
    val back = WorkbenchLayout.WORK_BOTTOM - 40f
    val height: Float
    val strips: List<CounterStrip>

    private val rearLeft = geometry.anchor("surface_back_left")
    private val rearRight = geometry.anchor("surface_back_right")
    private val frontLeft = geometry.anchor("surface_front_left")
    private val frontRight = geometry.anchor("surface_front_right")

    init {
        val backSlice = rearLeft.y + 8f
        val frontSlice = frontLeft.y - 8f
        val fixedEdge = 8f * horizontalScale
        val middleTop = back + fixedEdge
        val middleBottom = front - fixedEdge
        val top = back - rearLeft.y * horizontalScale
        height = front + (geometry.height - frontLeft.y) * horizontalScale
        strips =
            listOf(
                CounterStrip(0f, top, middleTop, horizontalScale),
                CounterStrip(backSlice, middleTop, middleBottom, (middleBottom - middleTop) / (frontSlice - backSlice)),
                CounterStrip(frontSlice, middleBottom, height, horizontalScale),
            )
    }

    /** Возвращает левую и правую границы столешницы на заданной глубине. */
    fun widthAt(y: Float): ClosedFloatingPointRange<Float> {
        val strip = strips.firstOrNull { y <= it.bottom } ?: strips.last()
        val localY = strip.sourceTop + (y - strip.top) / strip.scaleY
        val depth = ((localY - rearLeft.y) / (frontLeft.y - rearLeft.y)).coerceIn(0f, 1f)
        val left = (rearLeft.x + (frontLeft.x - rearLeft.x) * depth) * horizontalScale
        val right = (rearRight.x + (frontRight.x - rearRight.x) * depth) * horizontalScale
        return left..right
    }

    /** Проверяет, что точка контакта лежит внутри рабочей поверхности. */
    fun contains(point: ScenePoint): Boolean = point.y in back..front && point.x in widthAt(point.y)
}

/** Раскладывает строки рецепта по глубине стойки с отдельным пространством для инструментов. */
internal class WorkbenchLayout(
    ingredients: Map<String, WorkbenchIngredientArt>,
) {
    /** Расставляет модели по идентификаторам строк рецепта. */
    constructor(ingredients: List<ShelfIngredient>) : this(ingredients.associate { it.row.id to it.visual.art })

    private val rows = ingredients.entries.chunked(4)
    val surface = CounterSurface(FIRST_SUPPORT + (rows.size - 1).coerceAtLeast(0) * ROW_PITCH + LABEL_SPACE)
    val height get() = surface.height
    val slots =
        buildMap {
            rows.forEachIndexed { row, items ->
                val depth = if (rows.size <= 1) 1f else row / rows.lastIndex.toFloat()
                val support = FIRST_SUPPORT + row * ROW_PITCH
                val span = surface.widthAt(support)
                val left = span.start + 9f
                val width = (span.endInclusive - 9f - left) / items.size
                items.forEachIndexed { column, (id, asset) ->
                    val geometry = asset.geometry
                    val scale = minOf(asset.displayHeight / geometry.bounds.height, 40f / geometry.bounds.width) * (0.84f + 0.16f * depth)
                    val target = ScenePoint(left + (column + 0.5f) * width, support)
                    put(id, CounterSlot(SceneTransform(geometry, geometry.anchor("base"), target, scale), width - 4f))
                }
            }
        }

    companion object {
        const val WIDTH = 360f
        const val WORK_BOTTOM = 172f
        private const val FIRST_SUPPORT = 212f
        private const val ROW_PITCH = 56f
        private const val LABEL_SPACE = 23f
    }
}

// Опоры измерены по нижним видимым пикселям существующих VectorDrawable в их исходных холстах.
internal val IngredientArt.geometry: AssetGeometry
    get() = ingredientGeometry.getValue(this)

private val ingredientGeometry =
    mapOf(
        IngredientArt.Bottle to AssetGeometry(29f, 143f, SceneBounds(0f, 0f, 29f, 143f), mapOf("base" to ScenePoint(14.5f, 143f))),
        IngredientArt.Citrus to AssetGeometry(50f, 50f, SceneBounds(0f, 0f, 50f, 50f), mapOf("base" to ScenePoint(25f, 50f))),
        IngredientArt.Herb to AssetGeometry(48f, 42f, SceneBounds(2.2f, 1.9f, 44.1f, 40f), mapOf("base" to ScenePoint(15.3f, 40f))),
        IngredientArt.Generic to AssetGeometry(44f, 58f, SceneBounds(4f, 3f, 40f, 55f), mapOf("base" to ScenePoint(22f, 55f))),
    )
