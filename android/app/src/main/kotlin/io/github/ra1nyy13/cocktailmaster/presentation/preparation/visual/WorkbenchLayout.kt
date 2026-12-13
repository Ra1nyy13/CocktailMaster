package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientArt

/** Фиксированное место ингредиента на общем плане стойки. */
internal data class CounterSlot(
    val transform: SceneTransform,
    val labelWidth: Float,
) {
    val contact get() = transform.place(transform.geometry.anchor("base"))
}

/** Раскладывает строки рецепта по глубине стойки с отдельным пространством для инструментов. */
internal class WorkbenchLayout(
    ingredients: List<ShelfIngredient>,
) {
    private val rows = ingredients.chunked(4)
    val height = FIRST_SUPPORT + (rows.size - 1).coerceAtLeast(0) * ROW_PITCH + LABEL_SPACE
    val slots =
        buildMap {
            rows.forEachIndexed { row, items ->
                val depth = if (rows.size <= 1) 1f else row / rows.lastIndex.toFloat()
                val inset = 25f - 9f * depth
                val width = (WIDTH - 2f * inset) / items.size
                val support = FIRST_SUPPORT + row * ROW_PITCH
                items.forEachIndexed { column, item ->
                    val geometry = item.visual.art.geometry
                    val modelHeight = if (item.visual.art == IngredientArt.Bottle) 38f else 29f
                    val scale = minOf(modelHeight / geometry.bounds.height, 40f / geometry.bounds.width) * (0.84f + 0.16f * depth)
                    val target = ScenePoint(inset + (column + 0.5f) * width, support)
                    put(item.row.id, CounterSlot(SceneTransform(geometry, geometry.anchor("base"), target, scale), width - 4f))
                }
            }
        }

    companion object {
        const val WIDTH = 360f
        const val WORK_BOTTOM = 172f
        private const val FIRST_SUPPORT = 214f
        private const val ROW_PITCH = 58f
        private const val LABEL_SPACE = 30f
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
