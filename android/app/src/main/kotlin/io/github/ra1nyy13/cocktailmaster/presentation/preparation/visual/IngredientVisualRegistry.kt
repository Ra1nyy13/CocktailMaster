package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import androidx.annotation.DrawableRes
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientArt
import java.util.Locale

/** Определяет вид условного содержимого на стойке и внутри инструмента. */
internal enum class VisualForm { LIQUID, GRANULAR, SOLID, VISCOUS, UNKNOWN }

/** Графика лаборатории с исходным холстом. Для остальных продуктов используются векторы конструктора. */
internal enum class WorkbenchIngredientArt(
    @field:DrawableRes val drawable: Int,
    val geometry: AssetGeometry,
    val displayHeight: Float = 29f,
) {
    BOTTLE(IngredientArt.Bottle.drawable, IngredientArt.Bottle.geometry, 38f),
    CITRUS(IngredientArt.Citrus.drawable, IngredientArt.Citrus.geometry),
    HERB(IngredientArt.Herb.drawable, IngredientArt.Herb.geometry),
    GENERIC(IngredientArt.Generic.drawable, IngredientArt.Generic.geometry),
    CLEAR_BOTTLE(R.drawable.art_prep_ingredient_bottle_light, PreparationAssetGeometry.ingredientBottleLight, 38f),
    DARK_BOTTLE(R.drawable.art_prep_ingredient_bottle_dark, PreparationAssetGeometry.ingredientBottleDark, 38f),
    LIME_HALF(R.drawable.art_prep_ingredient_citrus, PreparationAssetGeometry.ingredientCitrus),
    LIME_WEDGE(R.drawable.art_prep_ingredient_citrus_wedge, PreparationAssetGeometry.ingredientCitrusWedge),
    MINT(R.drawable.art_prep_ingredient_mint, PreparationAssetGeometry.ingredientMint),
    SUGAR(R.drawable.art_prep_ingredient_sugar, PreparationAssetGeometry.ingredientSugar),
    NEUTRAL_JAR(R.drawable.art_prep_ingredient_unknown, PreparationAssetGeometry.ingredientUnknown),
}

/** Связывает вектор с формой и цветом содержимого. */
internal data class IngredientVisual(
    val art: WorkbenchIngredientArt,
    val form: VisualForm,
    val argb: Long,
) {
    /** Подменяет только подготовленную графику нарезанного лайма. */
    fun preparedArt(prepared: PreparedForm?): WorkbenchIngredientArt =
        if (prepared == PreparedForm.CUT && art == WorkbenchIngredientArt.LIME_HALF) WorkbenchIngredientArt.LIME_WEDGE else art
}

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
        private val water = IngredientVisual(WorkbenchIngredientArt.BOTTLE, VisualForm.LIQUID, 0xFFA6DDE8)
        private val amber = IngredientVisual(WorkbenchIngredientArt.BOTTLE, VisualForm.LIQUID, 0xFFD8A366)
        private val lime = IngredientVisual(WorkbenchIngredientArt.LIME_HALF, VisualForm.SOLID, 0xFFB7CF65)
        private val lemon = IngredientVisual(WorkbenchIngredientArt.CITRUS, VisualForm.SOLID, 0xFFEAC856)
        private val orange = IngredientVisual(WorkbenchIngredientArt.CITRUS, VisualForm.SOLID, 0xFFEF9A50)
        private val herb = IngredientVisual(WorkbenchIngredientArt.HERB, VisualForm.SOLID, 0xFF77AF79)
        private val granular = IngredientVisual(WorkbenchIngredientArt.GENERIC, VisualForm.GRANULAR, 0xFFE4CCAD)
        private val syrup = IngredientVisual(WorkbenchIngredientArt.BOTTLE, VisualForm.VISCOUS, 0xFFC17B42)
        private val unknown = IngredientVisual(WorkbenchIngredientArt.NEUTRAL_JAR, VisualForm.UNKNOWN, 0xFFA6ADCD)
        private val models =
            buildMap {
                fun register(
                    visual: IngredientVisual,
                    vararg names: String,
                ) {
                    names.forEach { put(it, visual) }
                }
                register(water, "water", "soda", "tonic", "вода", "тоник")
                register(water.copy(art = WorkbenchIngredientArt.CLEAR_BOTTLE), "gin", "vodka", "джин", "водка")
                register(amber, "tequila", "текила")
                register(amber.copy(art = WorkbenchIngredientArt.DARK_BOTTLE), "rum", "whiskey", "whisky", "ром", "виски")
                register(lime, "lime", "лайм")
                register(lemon, "lemon", "лимон")
                register(orange, "orange", "grapefruit", "апельсин", "грейпфрут")
                register(herb, "basil", "rosemary", "базилик", "розмарин")
                register(herb.copy(art = WorkbenchIngredientArt.MINT), "mint", "мята")
                register(granular, "salt", "соль", "powder", "порошок")
                register(granular.copy(art = WorkbenchIngredientArt.SUGAR), "sugar", "сахар")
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
