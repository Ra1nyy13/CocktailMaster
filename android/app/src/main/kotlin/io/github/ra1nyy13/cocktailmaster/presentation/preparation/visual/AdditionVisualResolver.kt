package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit

/** Инструмент переноса условной порции. */
internal enum class AdditionTool { JIGGER, SPOON, DIRECT }

/** Визуальный результат обработки исходного продукта перед добавлением. */
internal enum class PreparedForm { JUICE, CUT, CRUSHED }

/** Описывает графику переноса и судьбу исходной порции на стойке. */
internal data class AdditionVisual(
    val tool: AdditionTool,
    val contents: VisualForm,
    val consumeShelfPortion: Boolean,
)

/** Выбирает способ показа добавления, сохраняя исходную меру рецепта. */
internal object AdditionVisualResolver {
    /** Учитывает подготовленную форму, предпочтение модели и точную или текстовую меру. */
    fun resolve(
        quantity: IngredientQuantity,
        form: VisualForm,
        prepared: PreparedForm? = null,
        preferredTool: AdditionTool? = null,
    ): AdditionVisual {
        val measure =
            if (prepared == null && preferredTool != null) {
                MeasureHint(preferredTool)
            } else {
                when (quantity) {
                    is IngredientQuantity.Measured ->
                        when (quantity.unit) {
                            MeasurementUnit.ML, MeasurementUnit.L -> liquid
                            MeasurementUnit.G -> spoon
                            MeasurementUnit.PCS -> pieces
                        }
                    is IngredientQuantity.OriginalText -> infer(quantity.text)
                    IngredientQuantity.Unknown -> liquid
                }
            }
        val consume = measure.tool == AdditionTool.DIRECT || (form == VisualForm.SOLID && prepared != null)
        return when (prepared) {
            PreparedForm.JUICE -> AdditionVisual(AdditionTool.JIGGER, VisualForm.LIQUID, consume)
            PreparedForm.CUT -> AdditionVisual(AdditionTool.DIRECT, VisualForm.SOLID, consume)
            PreparedForm.CRUSHED -> AdditionVisual(AdditionTool.SPOON, if (form.fillsVessel) form else VisualForm.GRANULAR, consume)
            null -> {
                val contents =
                    measure.contents ?: when {
                        measure.tool == AdditionTool.DIRECT -> VisualForm.SOLID
                        form == VisualForm.UNKNOWN -> if (measure.tool == AdditionTool.SPOON) VisualForm.GRANULAR else VisualForm.LIQUID
                        else -> form
                    }
                AdditionVisual(measure.tool, contents, consume)
            }
        }
    }

    private data class MeasureHint(
        val tool: AdditionTool,
        val contents: VisualForm? = null,
    )

    private val liquid = MeasureHint(AdditionTool.JIGGER)
    private val spoon = MeasureHint(AdditionTool.SPOON)
    private val pieces = MeasureHint(AdditionTool.DIRECT)
    private val pinch = MeasureHint(AdditionTool.SPOON, VisualForm.GRANULAR)
    private val patterns =
        listOf(
            units("pinch(?:es)?|щепотк[аиу]") to pinch,
            units("tsp|teaspoons?|tbsp|tablespoons?|[чс]\\.?\\s*л\\.?") to spoon,
            units(
                "slices?|leaf|leaves|sprigs?|pieces?|wedges?|chunks?|(?:ice\\s+)?cubes?|кубик(?:а|ов)?|куб|stalks?|sticks?|cloves?|pcs|шт\\.?|дольк[аиу]",
            ) to
                pieces,
            units("fl\\.?\\s*oz|oz|ml|cl|l|dash(?:es)?|мл|сл|л") to liquid,
        )

    // Символы вокруг единиц позволяют читать «30ml», не распознавая части слов.
    private fun units(expression: String) = Regex("(?<![\\p{L}])(?:$expression)(?![\\p{L}])", RegexOption.IGNORE_CASE)

    private fun infer(text: String): MeasureHint =
        patterns
            .mapNotNull { (pattern, hint) -> pattern.find(text)?.let { it.range.first to hint } }
            .minByOrNull { it.first }
            ?.second ?: liquid
}
