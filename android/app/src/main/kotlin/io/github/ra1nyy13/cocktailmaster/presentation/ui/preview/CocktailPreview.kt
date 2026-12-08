package io.github.ra1nyy13.cocktailmaster.presentation.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.card.RecipeCard
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.chip.CocktailFilterChip
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.dialog.CocktailConfirmDialog
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.CocktailSnackbar
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.ingredient.IngredientRow
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.ingredient.IngredientTile
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input.CocktailSearchField
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input.CocktailTextField
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.CocktailBottomNavigation
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.CocktailNavigationItem
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import io.github.ra1nyy13.cocktailmaster.presentation.ui.illustration.BarLamp
import io.github.ra1nyy13.cocktailmaster.presentation.ui.illustration.RecipePlaceholder
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalPalette
import kotlinx.coroutines.flow.flowOf

/** Набор явных режимов для светлого и тёмного предпросмотра. */
class PreviewThemes : PreviewParameterProvider<Boolean> {
    /** Сначала фирменная тёмная тема, затем светлая. */
    override val values = sequenceOf(true, false)
}

/** Оборачивает образец палитрой и фоном выбранной темы. */
@Composable
internal fun CocktailPreview(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    CocktailMasterTheme(darkTheme = dark) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxWidth().padding(Layout.space16), verticalArrangement = Arrangement.spacedBy(Layout.space8)) { content() }
        }
    }
}

@Composable
private fun previewInteraction(event: Interaction): MutableInteractionSource =
    remember(event) {
        val source = MutableInteractionSource()
        object : MutableInteractionSource by source {
            override val interactions = flowOf(event)
        }
    }

@Composable
private fun ButtonExamples(kind: ButtonKind) {
    val label =
        stringResource(
            when (kind) {
                ButtonKind.Primary -> R.string.preview_save
                ButtonKind.Outline -> R.string.preview_outline
                ButtonKind.Text -> R.string.preview_text
                ButtonKind.Destructive -> R.string.recipe_delete_confirm
            },
        )
    CocktailButton(label, {}, kind = kind)
    CocktailButton(label, {}, kind = kind, interactionSource = previewInteraction(PressInteraction.Press(Offset.Zero)))
    CocktailButton(label, {}, kind = kind, interactionSource = previewInteraction(FocusInteraction.Focus()))
    CocktailButton(label, {}, kind = kind, enabled = false)
    CocktailButton(label, {}, kind = kind, isLoading = true)
}

@Preview(widthDp = 360)
@Composable
private fun ButtonsPrimaryPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        ButtonExamples(ButtonKind.Primary)
    }
}

@Preview(widthDp = 360)
@Composable
private fun ButtonsOutlinePreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        ButtonExamples(ButtonKind.Outline)
    }
}

@Preview(widthDp = 360)
@Composable
private fun ButtonsTextPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        ButtonExamples(ButtonKind.Text)
    }
}

@Preview(widthDp = 360)
@Composable
private fun ButtonsDestructivePreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        ButtonExamples(ButtonKind.Destructive)
    }
}

@Preview(widthDp = 360)
@Composable
private fun FieldsPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        val label = stringResource(R.string.preview_field)
        val filled = stringResource(R.string.preview_recipe)
        val hint = stringResource(R.string.preview_placeholder)
        CocktailTextField("", {}, label, placeholder = hint)
        CocktailTextField(filled, {}, label)
        CocktailTextField(filled, {}, label, interactionSource = previewInteraction(FocusInteraction.Focus()))
        CocktailTextField("", {}, label, errorMessage = stringResource(R.string.preview_required))
        CocktailTextField("", {}, label, enabled = false)
    }
}

@Preview(widthDp = 360)
@Composable
private fun SearchPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        val query = stringResource(R.string.preview_lime)
        CocktailSearchField("", {}, {})
        CocktailSearchField(query, {}, {})
        CocktailSearchField(query, {}, {}, loading = true)
    }
}

@Preview(widthDp = 360)
@Composable
private fun ChipsPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        val label = stringResource(R.string.preview_filter)
        CocktailFilterChip(label, false, {})
        CocktailFilterChip(label, true, {})
        CocktailFilterChip(label, false, {}, enabled = false)
    }
}

@Preview(widthDp = 360)
@Composable
private fun TilesPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        listOf(false, true).forEach { IngredientTile(stringResource(R.string.preview_lime), it, {}) }
    }
}

@Preview(widthDp = 360)
@Composable
private fun RowsPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        listOf(stringResource(R.string.preview_measure), null).forEach { IngredientRow(stringResource(R.string.preview_lime), it) }
    }
}

@Preview(widthDp = 360)
@Composable
private fun CardsPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        listOf(
            false,
            true,
        ).forEach { RecipeCard(stringResource(R.string.preview_recipe), stringResource(R.string.preview_description), it, {}) }
    }
}

@Preview(widthDp = 360)
@Composable
private fun ItemsPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        Row { listOf(false, true).forEach { CocktailNavigationItem(MainDestination.Constructor, it, {}) } }
    }
}

@Preview(widthDp = 360)
@Composable
private fun NavigationPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        MainDestination.entries.forEach { CocktailBottomNavigation(it, {}) }
    }
}

@Preview(widthDp = 360)
@Composable
private fun MessagesPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        CocktailSnackbar(stringResource(R.string.recipe_saved_notice), false)
        CocktailSnackbar(stringResource(R.string.error_recipes), true)
    }
}

@Preview(widthDp = 360)
@Composable
private fun DeletePreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        CocktailConfirmDialog(
            stringResource(
                R.string.recipe_delete_title,
            ),
            stringResource(R.string.recipe_delete_hint),
            stringResource(R.string.recipe_delete_confirm),
            {
            },
            {},
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun DiscardPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        CocktailConfirmDialog(
            stringResource(
                R.string.preview_exit,
            ),
            stringResource(R.string.preview_exit_body),
            stringResource(R.string.preview_discard),
            {
            },
            {},
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun ContentPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        ContentState(ContentStatus.Loading, stringResource(R.string.loading_ingredients))
        ContentState(
            ContentStatus.Empty,
            stringResource(R.string.search_empty),
            description = stringResource(R.string.search_empty_hint),
        )
        ContentState(
            ContentStatus.Error,
            stringResource(R.string.error_recipes),
            actionLabel = stringResource(R.string.retry),
            onAction = {},
        )
        ContentState(
            ContentStatus.Offline,
            stringResource(R.string.offline),
            description = stringResource(R.string.offline_hint),
            actionLabel = stringResource(R.string.retry),
            onAction = {},
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun ArtworkPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        BarLamp()
        RecipePlaceholder()
    }
}

@Preview(widthDp = 360)
@Composable
private fun TypographyPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        with(MaterialTheme.typography) {
            listOf(headlineLarge, headlineMedium, headlineSmall, titleMedium, bodyLarge, bodyMedium, labelLarge, labelSmall).forEach {
                Text(stringResource(R.string.preview_recipe), style = it)
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun PalettePreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        val palette = LocalPalette.current
        Row {
            listOf(palette.bg, palette.surface, palette.surfaceRaised, palette.text, palette.textSecondary, palette.primary).forEach {
                Box(Modifier.size(Layout.space32).background(it))
            }
        }
        Row {
            listOf(
                palette.onPrimary,
                palette.primaryPressed,
                palette.secondary,
                palette.selected,
                palette.onSelected,
                palette.outline,
            ).forEach {
                Box(Modifier.size(Layout.space32).background(it))
            }
        }
        Row {
            listOf(
                palette.divider,
                palette.error,
                palette.errorContainer,
                palette.success,
                palette.successContainer,
                palette.disabled,
            ).forEach {
                Box(Modifier.size(Layout.space32).background(it))
            }
        }
        Row {
            listOf(palette.onDisabled, palette.counter, palette.stage, palette.lampInterior, palette.lampBulb).forEach {
                Box(Modifier.size(Layout.space32).background(it))
            }
        }
    }
}

@Preview(widthDp = 320, fontScale = 1.5f)
@Composable
private fun LargeTextPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    ScaledExample(dark, 1.5f)
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun LargestTextPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    ScaledExample(dark, 2f)
}

@Composable
private fun ScaledExample(
    dark: Boolean,
    scale: Float,
) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
        Box(Modifier.widthIn(max = 320.dp)) {
            Column {
                CocktailPreview(dark) {
                    CocktailButton(stringResource(R.string.preview_long), {})
                    IngredientRow(stringResource(R.string.preview_lime), null)
                }
                CocktailMasterTheme(darkTheme = dark) {
                    CocktailBottomNavigation(MainDestination.Favorites, {})
                }
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun ActionIconsPreview(
    @PreviewParameter(PreviewThemes::class) dark: Boolean,
) {
    CocktailPreview(dark) {
        Row(horizontalArrangement = Arrangement.spacedBy(Layout.space12)) {
            listOf(R.drawable.ic_add, R.drawable.ic_edit, R.drawable.ic_delete, R.drawable.ic_back, R.drawable.ic_close).forEach {
                Icon(painterResource(it), null)
            }
        }
    }
}
