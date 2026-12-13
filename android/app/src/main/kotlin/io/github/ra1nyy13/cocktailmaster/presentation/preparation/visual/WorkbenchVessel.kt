package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

/** Рабочая ёмкость, её отверстие и области заполнения в системе координат сцены. */
internal class WorkbenchVessel(
    val shaker: Boolean,
) {
    private val art = if (shaker) shakerGeometry else PreparationAssetGeometry.glass
    val transform =
        SceneTransform(
            art,
            art.anchor("base"),
            ScenePoint(WorkbenchLayout.WIDTH / 2f, WorkbenchLayout.WORK_BOTTOM - 3f),
            if (shaker) 0.79f else 0.46f,
        )
    val contentMask = art.mask(if (shaker) "contents" else "Glass_ContentMask")
    val openingMask = art.mask(if (shaker) "opening" else "Glass_Opening")
    val opening = transform.place(art.anchor("opening_center"))
    val floor = transform.place(art.anchor("interior_floor"))
    val rimLeft = transform.place(art.anchor("rim_left"))
    val rimRight = transform.place(art.anchor("rim_right"))
    val maxFillLeft = transform.place(art.anchor("max_fill_line_left"))
    val maxFillRight = transform.place(art.anchor("max_fill_line_right"))
    val surfaceLimit get() = (maxFillLeft.y + maxFillRight.y) / 2f

    /** Возвращает уровень жидкости. Нулевое заполнение соответствует внутреннему дну. */
    fun surface(fill: Float): Float = floor.y + (surfaceLimit - floor.y) * fill.coerceIn(0f, 1f)

    /** Размещает твёрдые порции внутри ёмкости в положениях, устойчивых к перемотке. */
    fun restingPortion(slot: Int): ScenePoint {
        val width = rimRight.x - rimLeft.x
        return ScenePoint(opening.x + (slot % 4 - 1.5f) * width * 0.13f, floor.y - 5f - ((slot / 4) % 3) * 5f)
    }
}

/** Проверяет форму содержимого, способную изменить условный уровень жидкости. */
internal val VisualForm.fillsVessel: Boolean get() = this == VisualForm.LIQUID || this == VisualForm.VISCOUS

/** Вычисляет уровень из перенесённого жидкого содержимого, включая текущий налив. */
internal fun SceneStep.liquidFraction(incoming: Float): Float {
    val completed = portions.count { it.addition.contents.fillsVessel }
    val current = if (addition?.addition?.contents?.fillsVessel == true) incoming else 0f
    return ((completed + current) / shelf.size.coerceAtLeast(1)).coerceIn(0f, 1f)
}

// Обводка, ободок и крышка утверждённого шейкера сохранены в исходной системе координат.
private val shakerGeometry =
    AssetGeometry(
        360f,
        230f,
        SceneBounds(104f, 14f, 256f, 217f),
        mapOf(
            "base" to ScenePoint(180f, 215f),
            "opening_center" to ScenePoint(180f, 126f),
            "interior_floor" to ScenePoint(180f, 211f),
            "rim_left" to ScenePoint(106f, 126f),
            "rim_right" to ScenePoint(254f, 126f),
            "max_fill_line_left" to ScenePoint(115f, 145f),
            "max_fill_line_right" to ScenePoint(245f, 145f),
        ),
        mapOf(
            "contents" to "M106 126 L254 126 L233 208 Q232 215 223 215 H137 Q128 215 127 208 Z",
            "opening" to "M106 126 A74 6 0 1 0 254 126 A74 6 0 1 0 106 126 Z",
        ),
    )
