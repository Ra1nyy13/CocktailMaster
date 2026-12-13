package io.github.ra1nyy13.cocktailmaster.presentation.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Отображает состав, способ приготовления и исходную инструкцию рецепта. */
@Composable
internal fun RecipeSections(recipe: CocktailRecipe) {
    Column(verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
        Text(stringResource(R.string.recipe_ingredient_list), style = MaterialTheme.typography.titleLarge)
        for (ingredient in recipe.ingredients) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Layout.space12)) {
                Text(ingredient.name, Modifier.weight(1f))
                Text(quantityLabel(ingredient.quantity), Modifier.weight(1f))
            }
        }
        Text(stringResource(R.string.recipe_method), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(
                when (recipe.method) {
                    PreparationMethod.SHAKE -> R.string.method_shake
                    PreparationMethod.STIR -> R.string.method_stir
                    PreparationMethod.BUILD -> R.string.method_build
                    null -> R.string.recipe_unknown_method
                },
            ),
        )
        Text(stringResource(R.string.recipe_instructions), style = MaterialTheme.typography.titleLarge)
        Text(recipe.instructions)
    }
}

/** Форматирует точную, исходную текстовую или неизвестную меру. */
@Composable
internal fun quantityLabel(quantity: IngredientQuantity): String =
    when (quantity) {
        is IngredientQuantity.Measured -> {
            val unit =
                when (quantity.unit) {
                    MeasurementUnit.ML -> R.string.unit_ml
                    MeasurementUnit.L -> R.string.unit_l
                    MeasurementUnit.G -> R.string.unit_g
                    MeasurementUnit.PCS -> R.string.unit_pcs
                }
            stringResource(R.string.recipe_amount, quantity.amount.toString().replace('.', ','), stringResource(unit))
        }
        is IngredientQuantity.OriginalText -> quantity.text
        IngredientQuantity.Unknown -> stringResource(R.string.unknown_measure)
    }
