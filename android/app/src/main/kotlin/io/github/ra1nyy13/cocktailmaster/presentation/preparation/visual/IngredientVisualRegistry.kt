package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual

import androidx.annotation.DrawableRes
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import java.util.Locale

/** Определяет вид условного содержимого на стойке и внутри инструмента. */
internal enum class VisualForm { LIQUID, GRANULAR, SOLID, VISCOUS, UNKNOWN }

/** Графика лаборатории с исходным холстом. Для остальных продуктов используются векторы конструктора. */
internal enum class WorkbenchIngredientArt(
    @field:DrawableRes val drawable: Int,
    val geometry: AssetGeometry,
    val displayHeight: Float = 29f,
) {
    BOTTLE(R.drawable.art_bar_bottle, legacyGeometry(29f, 143f, SceneBounds(0f, 0f, 29f, 143f), ScenePoint(14.5f, 143f)), 38f),
    CITRUS(R.drawable.art_bar_citrus, legacyGeometry(50f, 50f, SceneBounds(0f, 0f, 50f, 50f), ScenePoint(25f, 50f))),
    HERB(R.drawable.art_bar_herb, legacyGeometry(48f, 42f, SceneBounds(2.2f, 1.9f, 44.1f, 40f), ScenePoint(15.3f, 40f))),
    GENERIC(R.drawable.art_bar_generic, legacyGeometry(44f, 58f, SceneBounds(4f, 3f, 40f, 55f), ScenePoint(22f, 55f))),
    CLEAR_BOTTLE(R.drawable.art_prep_ingredient_bottle_light, PreparationAssetGeometry.ingredientBottleLight, 38f),
    DARK_BOTTLE(R.drawable.art_prep_ingredient_bottle_dark, PreparationAssetGeometry.ingredientBottleDark, 38f),
    LIME_HALF(R.drawable.art_prep_ingredient_citrus, PreparationAssetGeometry.ingredientCitrus),
    LIME_WEDGE(R.drawable.art_prep_ingredient_citrus_wedge, PreparationAssetGeometry.ingredientCitrusWedge),
    MINT(R.drawable.art_prep_ingredient_mint, PreparationAssetGeometry.ingredientMint),
    ICE(R.drawable.art_prep_ingredient_ice, PreparationAssetGeometry.ingredientIce),
    ICE_CUBE(R.drawable.art_prep_ingredient_ice_cube, PreparationAssetGeometry.ingredientIceCube, 18f),
    COLA(R.drawable.art_prep_ingredient_cola, PreparationAssetGeometry.ingredientCola, 38f),
    SPRITE(R.drawable.art_prep_ingredient_sprite, PreparationAssetGeometry.ingredientSprite, 38f),
    SUGAR(R.drawable.art_prep_ingredient_sugar, PreparationAssetGeometry.ingredientSugar),
    NEUTRAL_JAR(R.drawable.art_prep_ingredient_unknown, PreparationAssetGeometry.ingredientUnknown),
    ;

    /** Геометрическая точка переноса может отличаться от нижней опоры на стойке. */
    val transferCenter: ScenePoint get() = geometry.anchors["transfer_center"] ?: geometry.bounds.center
}

/** Связывает вектор с формой и цветом содержимого. */
internal data class IngredientVisual(
    val art: WorkbenchIngredientArt,
    val form: VisualForm,
    val argb: Long,
    val preferredTool: AdditionTool? = null,
) {
    /** Подменяет только подготовленную графику нарезанного лайма. */
    fun preparedArt(prepared: PreparedForm?): WorkbenchIngredientArt =
        if (prepared == PreparedForm.CUT && art == WorkbenchIngredientArt.LIME_HALF) WorkbenchIngredientArt.LIME_WEDGE else art
}

/** Подбирает локальную графику по ключу, стабильному UUID и названию. */
internal class IngredientVisualRegistry(
    private val catalogKeys: Map<String, String> = emptyMap(),
) {
    /** Строит реестр из доступного снимка справочника без его сохранения в рецепте. */
    constructor(catalog: List<CatalogIngredient>) : this(catalog.visualAssetKeys())

    /** Подбирает модель строки рецепта по временным метаданным и локальному словарю. */
    fun resolve(row: RecipeIngredient): IngredientVisual = resolve(catalogKeys[row.catalogId?.normalized()], row.catalogId, row.name)

    /** Применяет те же правила к модели, выбранной в конструкторе. */
    fun resolve(item: CatalogIngredient): IngredientVisual = resolve(item.assetKey, item.id, item.name)

    private fun resolve(
        key: String?,
        id: String?,
        name: String,
    ): IngredientVisual {
        val normalized = name.normalized()
        return models[key?.normalized()] ?: models[stableIds[id?.normalized()]] ?: models[normalized]
            ?: models[normalized.substringBefore(' ')]?.takeUnless { it.art in exactNameOnly }
            ?: unknown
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
        private val ice = IngredientVisual(WorkbenchIngredientArt.ICE, VisualForm.SOLID, 0xFF91BDCF, AdditionTool.DIRECT)
        private val cola = IngredientVisual(WorkbenchIngredientArt.COLA, VisualForm.LIQUID, 0xFF38221B, AdditionTool.JIGGER)
        private val sprite = IngredientVisual(WorkbenchIngredientArt.SPRITE, VisualForm.LIQUID, 0xFFD7E9E8, AdditionTool.JIGGER)
        private val exactNameOnly =
            setOf(WorkbenchIngredientArt.ICE, WorkbenchIngredientArt.ICE_CUBE, WorkbenchIngredientArt.COLA, WorkbenchIngredientArt.SPRITE)
        private val unknown = IngredientVisual(WorkbenchIngredientArt.NEUTRAL_JAR, VisualForm.UNKNOWN, 0xFFA6ADCD)
        private val models =
            buildMap {
                fun register(
                    visual: IngredientVisual,
                    vararg names: String,
                ) {
                    names.forEach { put(it, visual) }
                }
                register(water, "soda")
                register(
                    water.copy(art = WorkbenchIngredientArt.CLEAR_BOTTLE),
                    "water",
                    "gin",
                    "vodka",
                    "tonic",
                    "вода",
                    "джин",
                    "водка",
                    "тоник",
                )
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
                register(ice, "ice", "ice cube", "ice cubes", "crushed ice", "лёд", "лед", "кубики льда")
                register(ice.copy(art = WorkbenchIngredientArt.ICE_CUBE), "ice_cube")
                register(cola, "cola", "coke", "coca-cola", "coca cola", "pepsi", "кола", "кока-кола", "пепси")
                register(sprite, "sprite", "7-up", "7up", "lemon-lime soda", "lemon lime soda", "спрайт", "севен ап")
            }

        // UUID согласованы с миграциями PostgreSQL и административными запросами Bruno.
        private val stableIds =
            mapOf(
                "06dfb410-3bd3-4c57-bac1-992a934dda68" to "water",
                "c456647a-1398-4236-97a8-57729a3ea065" to "lime",
                "b16408e9-58db-47a7-bf0a-23aea7a95144" to "mint",
                "833c99c3-f2ff-5af4-b649-4e11b102346b" to "gin",
                "85744048-a0ac-598a-a97a-b1efd976595d" to "vodka",
                "15bcf1de-0093-503f-80be-8a1652131fae" to "tonic",
                "9b8480a8-4935-5016-801d-905104146f94" to "rum",
                "1603e1a9-99cf-5a7b-bcbd-8e95fbe7af72" to "whiskey",
                "1d8ecdab-e9a9-5d01-90f4-ef0a0ed0aab2" to "sugar",
                "3bcdc89b-ac82-4cf4-9ca0-9be86031b91e" to "ice",
                "9c89409f-c6e5-40b6-a926-d057bef67178" to "cola",
                "5a650ae8-b302-41d9-a1f4-f299e6f8abc8" to "sprite",
            )
    }
}

/** Извлекает только ключи внешнего вида для временной сессии. */
internal fun List<CatalogIngredient>.visualAssetKeys(): Map<String, String> =
    mapNotNull { item -> item.assetKey?.takeIf(String::isNotBlank)?.let { item.id.normalized() to it } }.toMap()

private fun legacyGeometry(
    width: Float,
    height: Float,
    bounds: SceneBounds,
    base: ScenePoint,
) = AssetGeometry(width, height, bounds, mapOf("base" to base))

private fun String.normalized() = trim().lowercase(Locale.ROOT)
