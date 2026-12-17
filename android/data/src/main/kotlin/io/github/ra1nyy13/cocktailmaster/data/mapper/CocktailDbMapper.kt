package io.github.ra1nyy13.cocktailmaster.data.mapper

import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.dto.CocktailDto
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.dto.CocktailPreviewDto
import io.github.ra1nyy13.cocktailmaster.data.remote.network.expectPayload
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholType
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidator

internal fun CocktailPreviewDto.toDomain(inferredAlcohol: AlcoholType? = null): CocktailPreview {
    expectPayload(id.isNotBlank() && id == id.trim() && name.isNotBlank())
    val type = alcohol.toAlcoholType(inferredAlcohol)
    expectPayload(inferredAlcohol == null || type == AlcoholType.UNKNOWN || type == inferredAlcohol)
    return CocktailPreview(id, name, image?.takeIf { it.isNotBlank() }, type)
}

// Разбирает классификацию провайдера. Подробности используют явное значение из ответа.
internal fun String?.toAlcoholType(inferredAlcohol: AlcoholType? = null): AlcoholType =
    when (this?.trim()?.lowercase()) {
        "alcoholic" -> AlcoholType.ALCOHOLIC
        "non alcoholic" -> AlcoholType.NON_ALCOHOLIC
        "optional alcohol" -> AlcoholType.OPTIONAL
        null, "" -> inferredAlcohol ?: AlcoholType.UNKNOWN
        else -> AlcoholType.UNKNOWN
    }

internal class CocktailDbMapper(
    private val nextId: () -> String = InternalId::generate,
    private val validator: RecipeValidator = RecipeValidator(),
) {
    fun details(dto: CocktailDto): CocktailRecipe {
        val recipe =
            CocktailRecipe(
                id = nextId(),
                name = dto.name,
                source = RecipeSource.THECOCKTAILDB,
                sourceRecipeId = dto.id,
                instructions = dto.instructions,
                method = null,
                ingredients =
                    dto.ingredientPairs().map { (ingredient, measure) ->
                        RecipeIngredient(
                            id = nextId(),
                            catalogId = null,
                            name = ingredient,
                            quantity =
                                if (measure.isNullOrBlank()) {
                                    IngredientQuantity.Unknown
                                } else {
                                    IngredientQuantity.OriginalText(
                                        measure,
                                    )
                                },
                            origin = IngredientOrigin.IMPORTED,
                        )
                    },
                plan = PreparationPlan.SequentialPlan,
                savedAt = null,
                imageUrl = dto.image?.takeIf { it.isNotBlank() },
            )
        expectPayload(validator.validateForImport(recipe).isEmpty())
        return recipe
    }
}
