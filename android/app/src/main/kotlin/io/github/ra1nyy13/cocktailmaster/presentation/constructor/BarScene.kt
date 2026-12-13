package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.presentation.ui.illustration.BarLamp

private const val SCENE_RATIO = 364f / 260f

@Composable
internal fun BarScene(
    selected: List<CatalogIngredient>,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.aspectRatio(SCENE_RATIO).clip(MaterialTheme.shapes.large)) {
        BarLamp(Modifier.matchParentSize())
        Image(painterResource(R.drawable.art_bar_glass), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        if (selected.size >= MIN_INGREDIENTS) {
            Image(painterResource(R.drawable.art_bar_mix), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        }
        selected.forEachIndexed { index, ingredient ->
            val art = ingredientArt(ingredient.assetKey)
            val crowded = selected.size > 3
            val widthFraction = art.widthFraction * if (crowded) 0.63f else 1f
            val x = if (crowded) 0.10f + index * 0.80f / (selected.size - 1) else primarySlots[index].first
            val base = if (crowded) 0.91f + (index % 2) * 0.04f else primarySlots[index].second
            val painter = painterResource(art.drawable)
            val width = maxWidth * widthFraction
            val height = width * (painter.intrinsicSize.height / painter.intrinsicSize.width)
            Image(
                painter,
                null,
                Modifier.offset(x = maxWidth * x - width / 2, y = maxWidth / SCENE_RATIO * base - height).size(width, height),
            )
        }
    }
}

private val primarySlots = listOf(0.23f to 0.85f, 0.75f to 0.85f, 0.73f to 0.59f)

/** Связывает группы ингредиентов с локальными векторами стойки. */
internal enum class IngredientArt(
    val drawable: Int,
    val widthFraction: Float,
) {
    Bottle(R.drawable.art_bar_bottle, 0.08f),
    Citrus(R.drawable.art_bar_citrus, 0.137f),
    Herb(R.drawable.art_bar_herb, 0.132f),
    Generic(R.drawable.art_bar_generic, 0.12f),
}

/** Выбирает локальную графику по ключу или простому имени ингредиента. */
internal fun ingredientArt(key: String?): IngredientArt =
    when (key?.trim()?.lowercase()) {
        "gin", "rum", "vodka", "whiskey", "tequila", "tonic", "soda",
        "джин", "ром", "водка", "виски", "текила", "тоник",
        -> IngredientArt.Bottle
        "lime", "lemon", "orange", "grapefruit", "лайм", "лимон", "апельсин", "грейпфрут" -> IngredientArt.Citrus
        "mint", "basil", "rosemary", "мята", "базилик", "розмарин" -> IngredientArt.Herb
        else -> IngredientArt.Generic
    }
