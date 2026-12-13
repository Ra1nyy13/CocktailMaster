package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientArt
import java.util.Locale

/** Определяет вид условного содержимого на стойке и внутри инструмента. */
internal enum class VisualForm { LIQUID, GRANULAR, SOLID, VISCOUS, UNKNOWN }

/** Связывает существующий вектор конструктора с формой и цветом содержимого. */
internal data class IngredientVisual(
    val art: IngredientArt,
    val form: VisualForm,
    val argb: Long,
)

/** Подбирает локальную графику без обращений к справочнику или сети. */
internal class IngredientVisualRegistry(
    catalog: List<CatalogIngredient> = emptyList(),
) {
    private val catalogById = catalog.associateBy { it.id.normalized() }

    /** Ищет ключ переданного справочника, стабильный ID и знакомое название. */
    fun resolve(row: RecipeIngredient): IngredientVisual {
        val id = row.catalogId?.normalized()
        val key = catalogById[id]?.assetKey?.normalized()
        val name = row.name.normalized()
        return models[key] ?: models[stableIds[id]] ?: models[name] ?: models[name.substringBefore(' ')] ?: unknown
    }

    companion object {
        private val water = IngredientVisual(IngredientArt.Bottle, VisualForm.LIQUID, 0xFFA6DDE8)
        private val amber = IngredientVisual(IngredientArt.Bottle, VisualForm.LIQUID, 0xFFD8A366)
        private val citrus = IngredientVisual(IngredientArt.Citrus, VisualForm.SOLID, 0xFFB7CF65)
        private val lemon = IngredientVisual(IngredientArt.Citrus, VisualForm.SOLID, 0xFFEAC856)
        private val orange = IngredientVisual(IngredientArt.Citrus, VisualForm.SOLID, 0xFFEF9A50)
        private val herb = IngredientVisual(IngredientArt.Herb, VisualForm.SOLID, 0xFF77AF79)
        private val sugar = IngredientVisual(IngredientArt.Generic, VisualForm.GRANULAR, 0xFFE4CCAD)
        private val syrup = IngredientVisual(IngredientArt.Bottle, VisualForm.VISCOUS, 0xFFC17B42)
        private val unknown = IngredientVisual(IngredientArt.Generic, VisualForm.UNKNOWN, 0xFFA6ADCD)
        private val models =
            buildMap {
                fun register(
                    visual: IngredientVisual,
                    vararg names: String,
                ) {
                    names.forEach { put(it, visual) }
                }
                register(water, "water", "soda", "gin", "vodka", "tonic", "вода", "джин", "водка", "тоник")
                register(amber, "rum", "whiskey", "whisky", "tequila", "ром", "виски", "текила")
                register(citrus, "lime", "лайм")
                register(lemon, "lemon", "лимон")
                register(orange, "orange", "grapefruit", "апельсин", "грейпфрут")
                register(herb, "mint", "basil", "rosemary", "мята", "базилик", "розмарин")
                register(sugar, "sugar", "salt", "сахар", "соль", "powder", "порошок")
                register(syrup, "syrup", "honey", "сироп", "мёд", "мед")
            }
        private val stableIds =
            mapOf(
                "06dfb410-3bd3-4c57-bac1-992a934dda68" to "water",
                "c456647a-1398-4236-97a8-57729a3ea065" to "lime",
                "b16408e9-58db-47a7-bf0a-23aea7a95144" to "mint",
            )
    }
}

private fun String.normalized() = trim().lowercase(Locale.ROOT)
