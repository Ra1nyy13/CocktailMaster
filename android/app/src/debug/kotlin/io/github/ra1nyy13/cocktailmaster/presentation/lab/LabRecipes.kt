package io.github.ra1nyy13.cocktailmaster.presentation.lab

import androidx.annotation.StringRes
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.IngredientCategory
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.IngredientVisualRegistry

/** Доступные офлайн-сценарии визуальной лаборатории. */
internal enum class LabPreset(
    @field:StringRes val label: Int,
) {
    SEQUENTIAL(R.string.lab_sequential),
    STRUCTURED_SHAKE(R.string.lab_structured_shake),
    STRUCTURED_STIR(R.string.lab_structured_stir),
    EIGHT(R.string.lab_eight),
    LONG(R.string.lab_long_counter),
    ICE_AND_SODA(R.string.lab_ice_and_soda),
    DEMO(R.string.lab_demo),
}

/** Выбираемый изолированный пример действия. */
internal enum class LabAction(
    @field:StringRes val label: Int,
    val action: IngredientAction? = null,
) {
    ADD(R.string.lab_add, IngredientAction.ADD),
    SQUEEZE(R.string.lab_squeeze, IngredientAction.SQUEEZE),
    SLICE(R.string.lab_slice, IngredientAction.SLICE),
    MUDDLE(R.string.lab_muddle, IngredientAction.MUDDLE),
    STIR(R.string.lab_stir),
    SHAKE(R.string.lab_shake),
}

/** Набор образцов, покрывающий все локальные графические модели и содержимое. */
internal enum class LabIngredient(
    val title: String,
    val asset: String?,
) {
    GIN("Джин", "gin"),
    RUM("Ром", "rum"),
    LIME("Лайм", "lime"),
    LEMON("Лимон", "lemon"),
    ORANGE("Апельсин", "orange"),
    MINT("Мята", "mint"),
    SUGAR("Сахар", "sugar"),
    HONEY("Мёд", "honey"),
    WATER("Вода", "water"),
    ICE("Лёд", "ice"),
    ICE_CUBE("Кубик льда", "ice_cube"),
    COLA("Кола", "cola"),
    SPRITE("Sprite", "sprite"),
    UNKNOWN("Ягода икса", null),
    ;

    /** Создаёт строку состава с отличным от каталога стабильным UUID. */
    fun row(
        index: Int,
        quantity: IngredientQuantity,
    ) = RecipeIngredient(labId(index), if (asset == null) null else labId(100 + ordinal), title, quantity, IngredientOrigin.IMPORTED)
}

/** Точные, оригинальные и неизвестные меры для сравнения способов добавления. */
internal enum class LabMeasure(
    @field:StringRes val label: Int,
    val quantity: IngredientQuantity,
) {
    ML(R.string.lab_measure_ml, measured("30", MeasurementUnit.ML)),
    L(R.string.lab_measure_l, measured("0.2", MeasurementUnit.L)),
    G(R.string.lab_measure_g, measured("5", MeasurementUnit.G)),
    PCS(R.string.lab_measure_pcs, measured("2", MeasurementUnit.PCS)),
    OZ(R.string.lab_measure_oz, IngredientQuantity.OriginalText("1 fl oz")),
    DASH(R.string.lab_measure_dash, IngredientQuantity.OriginalText("2 dashes")),
    TSP(R.string.lab_measure_tsp, IngredientQuantity.OriginalText("1 tsp")),
    PINCH(R.string.lab_measure_pinch, IngredientQuantity.OriginalText("a pinch")),
    SPRIG(R.string.lab_measure_sprig, IngredientQuantity.OriginalText("1 sprig")),
    TEXT(R.string.lab_measure_text, IngredientQuantity.OriginalText("to taste")),
    UNKNOWN(R.string.lab_measure_unknown, IngredientQuantity.Unknown),
}

/** Начальные параметры для интерфейса и воспроизводимого снимка кадра. */
internal data class LabOptions(
    val preset: LabPreset = LabPreset.SEQUENTIAL,
    val action: LabAction = LabAction.ADD,
    val ingredient: LabIngredient = LabIngredient.GIN,
    val measure: LabMeasure = LabMeasure.ML,
)

internal val labRegistry =
    IngredientVisualRegistry(
        LabIngredient.entries.map {
            CatalogIngredient(labId(100 + it.ordinal), it.title, IngredientCategory("LAB", "Лаборатория"), emptySet(), it.asset)
        },
    )

/** Строит локальный снимок, принимаемый штатным доменным построителем плана. */
internal fun labRecipe(options: LabOptions): CocktailRecipe {
    val (ingredients, method, plan) =
        when (options.preset) {
            LabPreset.DEMO -> demo(options)
            LabPreset.STRUCTURED_SHAKE -> structured(MixingMethod.SHAKE)
            LabPreset.STRUCTURED_STIR -> structured(MixingMethod.STIR)
            LabPreset.SEQUENTIAL ->
                Triple(
                    rows(LabIngredient.GIN to LabMeasure.ML, LabIngredient.SUGAR to LabMeasure.G, LabIngredient.MINT to LabMeasure.PCS),
                    PreparationMethod.STIR,
                    PreparationPlan.SequentialPlan,
                )
            LabPreset.ICE_AND_SODA ->
                Triple(
                    rows(LabIngredient.ICE to LabMeasure.PCS, LabIngredient.COLA to LabMeasure.ML, LabIngredient.SPRITE to LabMeasure.ML),
                    PreparationMethod.BUILD,
                    PreparationPlan.SequentialPlan,
                )
            LabPreset.EIGHT, LabPreset.LONG ->
                Triple(
                    counterRows(options.preset == LabPreset.LONG),
                    PreparationMethod.BUILD,
                    PreparationPlan.SequentialPlan,
                )
        }
    return CocktailRecipe(
        labId(500),
        "Вечерний цитрус",
        RecipeSource.GEMINI,
        null,
        "Демонстрационная последовательность.",
        method,
        ingredients,
        plan,
        null,
        null,
    )
}

private fun counterRows(expanded: Boolean): List<RecipeIngredient> {
    val pilot =
        arrayOf(
            LabIngredient.GIN to LabMeasure.ML,
            LabIngredient.SUGAR to LabMeasure.PINCH,
            LabIngredient.LIME to LabMeasure.PCS,
            LabIngredient.HONEY to LabMeasure.TSP,
            LabIngredient.RUM to LabMeasure.OZ,
            LabIngredient.MINT to LabMeasure.SPRIG,
            LabIngredient.ORANGE to LabMeasure.TEXT,
            LabIngredient.UNKNOWN to LabMeasure.UNKNOWN,
        )
    val extra =
        arrayOf(
            LabIngredient.LEMON to LabMeasure.PCS,
            LabIngredient.WATER to LabMeasure.ML,
            LabIngredient.MINT to LabMeasure.SPRIG,
            LabIngredient.RUM to LabMeasure.OZ,
        )
    return rows(*(if (expanded) pilot + extra else pilot))
}

private fun demo(options: LabOptions): Triple<List<RecipeIngredient>, PreparationMethod, PreparationPlan> {
    val ingredients = rows(options.ingredient to options.measure, LabIngredient.WATER to LabMeasure.ML)
    val (first, water) = ingredients
    val plan =
        when (options.action) {
            LabAction.ADD -> listOf(first.step(IngredientAction.ADD), water.step(IngredientAction.ADD))
            LabAction.STIR, LabAction.SHAKE ->
                listOf(
                    water.step(IngredientAction.ADD),
                    first.step(IngredientAction.ADD),
                    PreparationStep.MixingStep(if (options.action == LabAction.STIR) MixingMethod.STIR else MixingMethod.SHAKE),
                )
            else ->
                listOf(
                    first.step(checkNotNull(options.action.action)),
                    first.step(IngredientAction.ADD),
                    water.step(IngredientAction.ADD),
                )
        }
    val method =
        when (options.action) {
            LabAction.STIR -> PreparationMethod.STIR
            LabAction.SHAKE -> PreparationMethod.SHAKE
            else -> PreparationMethod.BUILD
        }
    return Triple(ingredients, method, PreparationPlan.StructuredPlan(plan))
}

private fun structured(method: MixingMethod): Triple<List<RecipeIngredient>, PreparationMethod, PreparationPlan> {
    val ingredients =
        rows(
            LabIngredient.LIME to LabMeasure.PCS,
            LabIngredient.LEMON to LabMeasure.PCS,
            LabIngredient.MINT to LabMeasure.PCS,
            LabIngredient.GIN to LabMeasure.ML,
            LabIngredient.HONEY to LabMeasure.TSP,
        )
    val (lime, lemon, mint, gin, honey) = ingredients
    val steps =
        listOf(
            lime.step(IngredientAction.SQUEEZE),
            lime.step(IngredientAction.ADD),
            lemon.step(IngredientAction.SLICE),
            lemon.step(IngredientAction.ADD),
            mint.step(IngredientAction.MUDDLE),
            mint.step(IngredientAction.ADD),
            PreparationStep.MixingStep(method),
            gin.step(IngredientAction.ADD),
            lemon.step(IngredientAction.MUDDLE),
            PreparationStep.MixingStep(method),
            honey.step(IngredientAction.ADD),
        )
    return Triple(
        ingredients,
        if (method == MixingMethod.SHAKE) PreparationMethod.SHAKE else PreparationMethod.STIR,
        PreparationPlan.StructuredPlan(steps),
    )
}

private fun rows(vararg sources: Pair<LabIngredient, LabMeasure>) =
    sources.mapIndexed { index, (ingredient, measure) -> ingredient.row(index, measure.quantity) }

private fun RecipeIngredient.step(action: IngredientAction) = PreparationStep.IngredientStep(id, action)

private fun measured(
    amount: String,
    unit: MeasurementUnit,
) = IngredientQuantity.Measured(amount.toBigDecimal(), unit)

private fun labId(index: Int) = "afba1539-ec8b-43f3-8282-${index.toString().padStart(12, '0')}"
