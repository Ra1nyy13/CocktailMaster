package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.IngredientVisualRegistry
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.WorkbenchStillLife
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.fillsVessel

/** Показывает выбранные ингредиенты на стойке с теми же моделями, что при приготовлении. */
@Composable
internal fun BarScene(
    selected: List<CatalogIngredient>,
    modifier: Modifier = Modifier,
) {
    val visuals =
        remember(selected) {
            val registry = IngredientVisualRegistry()
            selected.associate { it.id to registry.resolve(it) }
        }
    val color =
        if (selected.size >= MIN_INGREDIENTS) {
            Color(visuals.values.lastOrNull { it.form.fillsVessel }?.argb ?: 0xFFCAB186)
        } else {
            null
        }
    WorkbenchStillLife(modifier.testTag("constructor-workbench"), visuals.mapValues { it.value.art }, color)
}
