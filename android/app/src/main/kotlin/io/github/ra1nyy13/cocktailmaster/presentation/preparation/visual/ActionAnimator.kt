package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import kotlin.math.PI
import kotlin.math.sin

/** Калибруемые интервалы прототипа в миллисекундах. */
internal object SceneTiming {
    const val READ = 1_200L
    const val APPROACH = 600L
    const val TRANSFER = 1_800L
    const val RETREAT = 400L
    const val HOLD = 1_000L
    const val TOTAL = READ + APPROACH + TRANSFER + RETREAT + HOLD
    const val SHAKE_UNCAP = 750L
}

/** Координаты в системе сцены 360 × 230. */
internal data class ScenePoint(
    val x: Float,
    val y: Float,
)

/** Опорная точка инструмента и поворот вокруг неё. */
internal data class ToolPose(
    val anchor: ScenePoint,
    val degrees: Float,
)

/** Геометрия рабочей зоны и отверстия рабочей ёмкости. */
internal object WorkbenchGeometry {
    const val WIDTH = 360f
    const val HEIGHT = 230f
    const val RIM = 126f
    const val BASE = 215f
    const val LEFT = 106f
    const val RIGHT = 254f
    const val INNER_LEFT = 127f
    const val INNER_RIGHT = 233f
    val landing = ScenePoint(181f, 179f)

    /** Размещает твёрдые порции внутри ёмкости в координатах, устойчивых к перемотке. */
    fun restingPortion(slot: Int): ScenePoint = ScenePoint(143f + (slot % 4) * 25f, 197f - ((slot / 4) % 3) * 12f)
}

/** Текущая фаза переноса. Значения времени используются также при диагностической перемотке. */
internal enum class AdditionPhase { READ, APPROACH, TRANSFER, RETREAT, HOLD }

/** Детерминированный кадр ADD с общим положением инструмента и его потока. */
internal data class AdditionFrame(
    val phase: AdditionPhase,
    val pose: ToolPose?,
    val target: ScenePoint,
    val transfer: Float,
    val displayingCopy: Boolean,
)

/** Вычисляет движения и точки контакта независимо от Compose и частоты кадров. */
internal object ActionAnimator {
    private val launch = ScenePoint(102f, 87f)
    private val overhead = ScenePoint(174f, 81f)
    private val aboveOpening = ScenePoint(178f, 90f)

    /** Вычисляет фазы и траекторию. Точка вылета совпадает с опорной точкой края инструмента. */
    fun addition(
        tool: AdditionTool,
        elapsed: Long,
        slot: Int,
    ): AdditionFrame {
        val time = elapsed.coerceIn(0L, SceneTiming.TOTAL)
        val startTransfer = SceneTiming.READ + SceneTiming.APPROACH
        val endTransfer = startTransfer + SceneTiming.TRANSFER
        val endRetreat = endTransfer + SceneTiming.RETREAT
        val phase =
            when {
                time < SceneTiming.READ -> AdditionPhase.READ
                time < startTransfer -> AdditionPhase.APPROACH
                time < endTransfer -> AdditionPhase.TRANSFER
                time < endRetreat -> AdditionPhase.RETREAT
                else -> AdditionPhase.HOLD
            }
        val advance = fraction(time - SceneTiming.READ, SceneTiming.APPROACH)
        val transfer = fraction(time - startTransfer, SceneTiming.TRANSFER)
        val retreat = fraction(time - endTransfer, SceneTiming.RETREAT)
        val target = if (tool == AdditionTool.DIRECT) WorkbenchGeometry.restingPortion(slot) else WorkbenchGeometry.landing
        val pose =
            when (phase) {
                AdditionPhase.READ, AdditionPhase.HOLD -> null
                AdditionPhase.APPROACH ->
                    ToolPose(
                        between(launch, if (tool == AdditionTool.DIRECT) aboveOpening else overhead, ease(advance)),
                        0f,
                    )
                AdditionPhase.TRANSFER ->
                    if (tool == AdditionTool.DIRECT) {
                        ToolPose(between(aboveOpening, target, ease(transfer)), transfer * 25f)
                    } else {
                        ToolPose(overhead, (if (tool == AdditionTool.JIGGER) 52f else 38f) * ease((transfer * 7f).coerceAtMost(1f)))
                    }
                AdditionPhase.RETREAT ->
                    if (tool == AdditionTool.DIRECT) {
                        null
                    } else {
                        ToolPose(between(overhead, launch, ease(retreat)), (if (tool == AdditionTool.JIGGER) 52f else 38f) * (1f - retreat))
                    }
            }
        return AdditionFrame(phase, pose, target, transfer, tool == AdditionTool.DIRECT && pose != null)
    }

    /** Ведёт чашу барной ложки по эллипсу внутри ёмкости, рукоять остаётся над краем. */
    fun stir(elapsed: Long): Pair<ScenePoint, ScenePoint> {
        val angle = fraction(elapsed) * 10f * PI.toFloat()
        val swing = sin(angle)
        return ScenePoint(180f + 29f * swing, 181f + 5f * kotlin.math.cos(angle)) to ScenePoint(199f - 13f * swing, 53f)
    }

    /** Возвращает точку капли или частицы с гарантированным началом и концом в заданных опорах. */
    fun particle(
        start: ScenePoint,
        end: ScenePoint,
        fraction: Float,
        spread: Float,
    ): ScenePoint {
        val t = fraction.coerceIn(0f, 1f)
        val position = between(start, end, t)
        return position.copy(x = position.x + spread * sin(PI.toFloat() * t))
    }

    /** За время активной фазы выполняет заданное число циклов движения до точки контакта. */
    fun pulse(
        elapsed: Long,
        times: Int,
    ): Float {
        val progress = fraction(elapsed - SceneTiming.READ, SceneTiming.APPROACH + SceneTiming.TRANSFER + SceneTiming.RETREAT)
        return ((1f - kotlin.math.cos(progress * 2f * PI.toFloat() * times)) / 2f)
    }

    /** Остаток порции в инструменте и результат переливания имеют один общий источник прогресса. */
    fun fraction(
        elapsed: Long,
        duration: Long = SceneTiming.TOTAL,
    ): Float = (elapsed.toFloat() / duration).coerceIn(0f, 1f)

    private fun between(
        from: ScenePoint,
        to: ScenePoint,
        t: Float,
    ) = ScenePoint(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t)

    private fun ease(t: Float) = t * t * (3f - 2f * t)
}
