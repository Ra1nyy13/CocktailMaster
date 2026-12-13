package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Калибруемые интервалы прототипа в миллисекундах. */
internal object SceneTiming {
    const val READ = 1_000L
    const val APPROACH = 500L
    const val TRANSFER = 1_500L
    const val RETREAT = 400L
    const val HOLD = 600L
    const val TOTAL = READ + APPROACH + TRANSFER + RETREAT + HOLD
    const val TREATMENT = 3_500L
    const val STIR = 4_000L
    const val SHAKE_PREVIEW = 5_000L
    const val SHAKE_UNCAP = 750L
    const val TREATMENT_MOTION = TREATMENT - READ - HOLD

    /** Возвращает длительность действия лаборатории или диапазон предпросмотра SHAKE. */
    fun duration(step: PreparationStep): Long =
        when (step) {
            is PreparationStep.IngredientStep -> if (step.action == IngredientAction.ADD) TOTAL else TREATMENT
            is PreparationStep.MixingStep -> if (step.method == MixingMethod.STIR) STIR else SHAKE_PREVIEW
        }
}

/** Текущая фаза переноса с общим положением инструмента и содержимого. */
internal enum class AdditionPhase { READ, APPROACH, TRANSFER, RETREAT, HOLD }

/** Совмещает видимый инструмент или копию ингредиента с прогрессом переноса. */
internal data class AdditionFrame(
    val phase: AdditionPhase,
    val toolPose: SceneTransform?,
    val copy: ScenePoint?,
    val target: ScenePoint,
    val transfer: Float,
    val opacity: Float,
)

/** Струя пересекает отверстие, затем достигает текущей поверхности или внутреннего дна. */
internal data class PourTrajectory(
    val lip: ScenePoint,
    val opening: ScenePoint,
    val contact: ScenePoint,
)

/** Вычисляет перемещение и контакт независимо от Compose и частоты кадров. */
internal object ActionAnimator {
    /** Строит кадр из опор инструмента, ёмкости и исходного положения порции. */
    fun addition(
        tool: AdditionTool,
        elapsed: Long,
        vessel: WorkbenchVessel,
        slot: Int,
        origin: ScenePoint,
    ): AdditionFrame {
        val time = elapsed.coerceIn(0L, SceneTiming.TOTAL)
        val start = SceneTiming.READ + SceneTiming.APPROACH
        val end = start + SceneTiming.TRANSFER
        val advance = fraction(time - SceneTiming.READ, SceneTiming.APPROACH)
        val transfer = fraction(time - start, SceneTiming.TRANSFER)
        val retreat = fraction(time - end, SceneTiming.RETREAT)
        val phase =
            when {
                time < SceneTiming.READ -> AdditionPhase.READ
                time < start -> AdditionPhase.APPROACH
                time < end -> AdditionPhase.TRANSFER
                time < end + SceneTiming.RETREAT -> AdditionPhase.RETREAT
                else -> AdditionPhase.HOLD
            }
        val target = vessel.restingPortion(slot)
        val height = vessel.opening.y - 24f
        val above = ScenePoint(vessel.opening.x, height)
        val active = phase == AdditionPhase.APPROACH || phase == AdditionPhase.TRANSFER || phase == AdditionPhase.RETREAT
        val opacity =
            when (phase) {
                AdditionPhase.APPROACH -> ease((advance * 4f).coerceAtMost(1f))
                AdditionPhase.RETREAT -> 1f - ease(retreat)
                AdditionPhase.TRANSFER -> 1f
                else -> 0f
            }
        val copy =
            if (tool == AdditionTool.DIRECT) {
                when (phase) {
                    AdditionPhase.APPROACH -> liftFromCounter(origin, above, vessel, advance)
                    AdditionPhase.TRANSFER ->
                        if (transfer < 0.40f) {
                            lerp(above, ScenePoint(above.x, vessel.opening.y), ease(transfer / 0.40f))
                        } else {
                            lerp(ScenePoint(above.x, vessel.opening.y), target, ease((transfer - 0.40f) / 0.60f))
                        }
                    else -> null
                }
            } else {
                null
            }
        val toolPose =
            if (active && tool != AdditionTool.DIRECT) {
                val turn =
                    when (phase) {
                        AdditionPhase.APPROACH -> ease(advance)
                        AdditionPhase.RETREAT -> 1f - ease(retreat)
                        else -> 1f
                    }
                pouringTool(tool, above, vessel, turn)
            } else {
                null
            }
        return AdditionFrame(phase, toolPose, copy, target, transfer, opacity)
    }

    private fun liftFromCounter(
        origin: ScenePoint,
        above: ScenePoint,
        vessel: WorkbenchVessel,
        progress: Float,
    ): ScenePoint {
        val side = if (origin.x <= above.x) vessel.rimLeft.x - 16f else vessel.rimRight.x + 16f
        val outside = ScenePoint(side, origin.y)
        val up = ScenePoint(side, above.y)
        return when {
            progress < 0.25f -> lerp(origin, outside, ease(progress / 0.25f))
            progress < 0.72f -> lerp(outside, up, ease((progress - 0.25f) / 0.47f))
            else -> lerp(up, above, ease((progress - 0.72f) / 0.28f))
        }
    }

    private fun pouringTool(
        tool: AdditionTool,
        above: ScenePoint,
        vessel: WorkbenchVessel,
        turn: Float,
    ): SceneTransform {
        val jigger = tool == AdditionTool.JIGGER
        val asset = if (jigger) PreparationAssetGeometry.jigger else PreparationAssetGeometry.teaspoon
        val lip = pourEdge(asset)
        val pivot = asset.anchor("pivot")
        val scale = if (jigger) 0.165f else 0.24f
        val angle = if (jigger) 112f else 39f
        val entry = ScenePoint(if (jigger) 103f else 107f, if (jigger) 13f else 46f)
        val aimed = above.copy(x = above.x - 7f)
        val from = entry - SceneTransform(asset, pivot, ScenePoint(0f, 0f), scale).place(lip)
        val to = aimed - SceneTransform(asset, pivot, ScenePoint(0f, 0f), scale, angle).place(lip)
        val position = lerp(from, to, turn)
        val pose = SceneTransform(asset, pivot, position, scale, turn * angle)
        val nearestRim = if (vessel.shaker) vessel.opening.y - 6f else vessel.transform.visibleBounds().top
        val bounds = pose.visibleBounds()
        val topClearance = 4f - bounds.top
        val rimClearance = nearestRim - 3f - bounds.bottom
        return pose.copy(targetAnchor = position.copy(y = position.y + 0f.coerceIn(topClearance, rimClearance)))
    }

    /** Совмещает фактический край вылива с отверстием и точкой контакта жидкости. */
    fun pour(
        pose: SceneTransform,
        vessel: WorkbenchVessel,
        fill: Float,
    ): PourTrajectory {
        val lip = pose.place(pourEdge(pose.geometry))
        return PourTrajectory(lip, ScenePoint(lip.x, vessel.opening.y), ScenePoint(lip.x, vessel.surface(fill)))
    }

    private fun pourEdge(asset: AssetGeometry): ScenePoint =
        asset.anchor(if (asset == PreparationAssetGeometry.jigger) "pour_right" else "pour_edge")

    /** Учитывает время пролёта первой капли до начала подъёма уровня. */
    fun landed(transfer: Float): Float = ((transfer - 0.12f) / 0.88f).coerceIn(0f, 1f)

    /** Ведёт чашу барной ложки по эллипсу внутри ёмкости. */
    fun stir(
        elapsed: Long,
        vessel: WorkbenchVessel,
    ): SceneTransform {
        val angle = fraction(elapsed, SceneTiming.STIR) * 10f * PI.toFloat()
        val asset = PreparationAssetGeometry.barSpoon
        val target = ScenePoint(vessel.opening.x + 17f * sin(angle), vessel.floor.y - 16f + 4f * cos(angle))
        return SceneTransform(asset, asset.anchor("bowl_center"), target, 0.31f, 7f * sin(angle))
    }

    /** Возвращает промежуточную точку капли или частицы между двумя опорами. */
    fun particle(
        start: ScenePoint,
        end: ScenePoint,
        fraction: Float,
        spread: Float,
    ): ScenePoint {
        val t = fraction.coerceIn(0f, 1f)
        val position = lerp(start, end, t)
        return position.copy(x = position.x + spread * sin(PI.toFloat() * t))
    }

    /** За время активной фазы выполняет заданное число циклов до контакта. */
    fun pulse(
        elapsed: Long,
        times: Int,
    ): Float {
        val progress = fraction(elapsed - SceneTiming.READ, SceneTiming.TREATMENT_MOTION)
        return ((1f - cos(progress * 2f * PI.toFloat() * times)) / 2f)
    }

    /** Преобразует время в ограниченный относительный прогресс. */
    fun fraction(
        elapsed: Long,
        duration: Long = SceneTiming.TOTAL,
    ): Float = (elapsed.toFloat() / duration).coerceIn(0f, 1f)

    private fun lerp(
        from: ScenePoint,
        to: ScenePoint,
        t: Float,
    ) = from + (to - from) * t

    private fun ease(t: Float) = t * t * (3f - 2f * t)
}
