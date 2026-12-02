package io.github.ra1nyy13.cocktailmaster.domain.model.recipe

import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import java.util.Collections
import java.util.Objects

/** Происхождение рецепта, сохраняемое при локальном редактировании. */
enum class RecipeSource { GEMINI, THECOCKTAILDB, MANUAL }

/**
 * Снимок рецепта и его состава в порядке приготовления.
 * [sourceRecipeId] хранит внешний ID, [savedAt] — время первой успешной записи в миллисекундах Unix epoch.
 */
class CocktailRecipe(
    val id: String,
    val name: String,
    val source: RecipeSource,
    val sourceRecipeId: String?,
    val instructions: String,
    val method: PreparationMethod?,
    ingredients: List<RecipeIngredient>,
    val plan: PreparationPlan,
    val savedAt: Long?,
    val imageUrl: String?,
) {
    val ingredients: List<RecipeIngredient> = Collections.unmodifiableList(ingredients.toList())

    /** Создаёт снимок редактируемых данных, сохраняя идентичность рецепта. */
    fun copy(
        name: String = this.name,
        instructions: String = this.instructions,
        method: PreparationMethod? = this.method,
        ingredients: List<RecipeIngredient> = this.ingredients,
        plan: PreparationPlan = this.plan,
        savedAt: Long? = this.savedAt,
        imageUrl: String? = this.imageUrl,
    ): CocktailRecipe = CocktailRecipe(id, name, source, sourceRecipeId, instructions, method, ingredients, plan, savedAt, imageUrl)

    /** Сравнивает все сохранённые значения снимка. */
    override fun equals(other: Any?): Boolean =
        other is CocktailRecipe && id == other.id && name == other.name && source == other.source &&
            sourceRecipeId == other.sourceRecipeId && instructions == other.instructions && method == other.method &&
            ingredients == other.ingredients && plan == other.plan && savedAt == other.savedAt && imageUrl == other.imageUrl

    /** Возвращает хеш полей снимка. */
    override fun hashCode(): Int =
        Objects.hash(id, name, source, sourceRecipeId, instructions, method, ingredients, plan, savedAt, imageUrl)
}
