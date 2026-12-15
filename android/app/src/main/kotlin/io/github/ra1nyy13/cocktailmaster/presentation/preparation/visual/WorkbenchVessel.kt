package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

/** Рабочая ёмкость, её отверстие и области заполнения в системе координат сцены. */
internal class WorkbenchVessel(
    val shaker: Boolean,
) {
    private val art = if (shaker) PreparationAssetGeometry.shakerBody else PreparationAssetGeometry.glass
    val transform =
        SceneTransform(
            art,
            art.anchor("base"),
            ScenePoint(WorkbenchLayout.WIDTH / 2f, WorkbenchLayout.WORK_BOTTOM - 3f),
            if (shaker) 0.49f else 0.46f,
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

    /**
     * Совмещает три слоя по посадочным опорам. При встряхивании все детали вращаются
     * вокруг центра одного корпуса, сохраняя общее начало координат.
     */
    fun shakerAssembly(
        closure: Float,
        tilt: Float,
    ): ShakerAssembly {
        require(shaker)
        val center = art.bounds.center
        val body = transform.copy(localAnchor = center, targetAnchor = transform.place(center), degrees = tilt)
        val lid = PreparationAssetGeometry.shakerLid
        val cap = PreparationAssetGeometry.shakerCap
        val lidProgress = (closure / 0.76f).coerceIn(0f, 1f)
        val capProgress = ((closure - 0.20f) / 0.80f).coerceIn(0f, 1f)

        fun part(
            asset: AssetGeometry,
            seat: String,
            progress: Float,
            entryOffset: ScenePoint,
        ): ShakerPart {
            val eased = progress * progress * (3f - 2f * progress)
            val position = body.place(art.anchor(seat)) + entryOffset * (1f - eased)
            val pose = SceneTransform(asset, asset.anchor(seat), position, body.scale, body.degrees)
            return ShakerPart(pose, (progress * 5f).coerceAtMost(1f))
        }
        return ShakerAssembly(
            body,
            part(lid, "lid_seat", lidProgress, ScenePoint(-57f, -19f)),
            part(cap, "cap_seat", capProgress, ScenePoint(47f, -21f)),
        )
    }

    /** Возвращает уровень жидкости. Нулевое заполнение соответствует внутреннему дну. */
    fun surface(fill: Float): Float = floor.y + (surfaceLimit - floor.y) * fill.coerceIn(0f, 1f)

    /** Общая кривая для отрисовки напитка и отсечения тона погружённого инструмента. */
    fun liquidSurface(
        level: Float,
        agitation: Float,
    ): LiquidSurface =
        LiquidSurface(
            ScenePoint(rimLeft.x - 6f, level),
            ScenePoint(opening.x, level + agitation * 7f),
            ScenePoint(rimRight.x + 6f, level),
            transform.targetAnchor.y,
        )

    /** Размещает твёрдые порции внутри ёмкости в положениях, устойчивых к перемотке. */
    fun restingPortion(slot: Int): ScenePoint {
        val width = rimRight.x - rimLeft.x
        return ScenePoint(opening.x + (slot % 4 - 1.5f) * width * 0.13f, floor.y - 5f - ((slot / 4) % 3) * 5f)
    }
}

/** Граница напитка в координатах сцены с квадратичным изгибом от размешивания. */
internal data class LiquidSurface(
    val left: ScenePoint,
    val control: ScenePoint,
    val right: ScenePoint,
    val bottom: Float,
)

/** Положение и видимость отдельной детали шейкера. */
internal data class ShakerPart(
    val pose: SceneTransform,
    val opacity: Float,
)

/** Согласованные слои открытого, собирающегося или закрытого шейкера. */
internal data class ShakerAssembly(
    val body: SceneTransform,
    val lid: ShakerPart,
    val cap: ShakerPart,
)

/** Проверяет форму содержимого, способную изменить условный уровень жидкости. */
internal val VisualForm.fillsVessel: Boolean get() = this == VisualForm.LIQUID || this == VisualForm.VISCOUS

/** Вычисляет уровень из перенесённого жидкого содержимого, включая текущий налив. */
internal fun SceneStep.liquidFraction(incoming: Float): Float {
    val completed = portions.count { it.addition.contents.fillsVessel }
    val current = if (addition?.addition?.contents?.fillsVessel == true) incoming else 0f
    return ((completed + current) / shelf.size.coerceAtLeast(1)).coerceIn(0f, 1f)
}
