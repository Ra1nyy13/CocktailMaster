package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.usesWideLayout
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.chip.CocktailFilterChip
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.NetworkErrorContent
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.OfflineNotice
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.message
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.ingredient.IngredientTile
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input.CocktailSearchField
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

internal const val INGREDIENT_LIST_TAG = "ingredient-list"

internal data class PickerCallbacks(
    val search: (String) -> Unit = {},
    val filter: (String?) -> Unit = {},
    val toggle: (CatalogIngredient) -> Unit = {},
    val reload: () -> Unit = {},
    val close: () -> Unit = {},
    val cancel: () -> Unit = {},
)

/** Показывает справочник и меняет тот же выбор, который отображается на стойке. */
@Composable
internal fun IngredientPickerScreen(
    state: ConstructorUiState,
    actions: PickerCallbacks,
    connectivity: ConnectivityStatus = ConnectivityStatus.UNKNOWN,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val wide = usesWideLayout()
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().testTag(INGREDIENT_LIST_TAG),
                contentPadding = PaddingValues(horizontal = Layout.space24, vertical = if (wide) Layout.space4 else Layout.space12),
                verticalArrangement = Arrangement.spacedBy(if (wide) Layout.space4 else Layout.space8),
            ) {
                item("header") { PickerHeader(state.query, actions, wide) }
                item("connection") { OfflineNotice(connectivity) }
                if (state.categories.isNotEmpty()) {
                    item("categories") { Categories(state, actions.filter) }
                }
                when (val catalog = state.catalog) {
                    IngredientCatalogState.NotLoaded, IngredientCatalogState.Loading -> {
                        item("loading") {
                            ContentState(
                                ContentStatus.Loading,
                                stringResource(state.catalogWait.message(R.string.catalog_loading)),
                                Modifier.fillMaxWidth(),
                                actionLabel = stringResource(R.string.network_cancel),
                                onAction = actions.cancel,
                            )
                        }
                    }
                    IngredientCatalogState.Cancelled -> {
                        item("cancelled") {
                            ContentState(
                                ContentStatus.Empty,
                                stringResource(R.string.network_cancelled),
                                Modifier.fillMaxWidth(),
                                actionLabel = stringResource(R.string.retry),
                                onAction = actions.reload,
                            )
                        }
                    }
                    IngredientCatalogState.Empty -> {
                        item(
                            "empty",
                        ) { ContentState(ContentStatus.Empty, stringResource(R.string.ingredient_catalog_empty), Modifier.fillMaxWidth()) }
                    }
                    is IngredientCatalogState.Error -> {
                        item("error") {
                            NetworkErrorContent(
                                catalog.cause,
                                R.string.catalog_load_error,
                                actions.reload,
                                Modifier.fillMaxWidth(),
                                invalidResponse = R.string.catalog_invalid_response,
                                window = catalog.retry,
                            )
                        }
                    }
                    is IngredientCatalogState.Content -> Unit
                }
                val filtered = state.filteredIngredients
                if (filtered.isEmpty() && state.catalog is IngredientCatalogState.Content) {
                    item("filtered-empty") {
                        ContentState(
                            ContentStatus.Empty,
                            stringResource(R.string.search_empty),
                            Modifier.fillMaxWidth(),
                            stringResource(R.string.search_empty_hint),
                        )
                    }
                }
                items(filtered, key = { it.id }) { ingredient ->
                    val selected = state.isSelected(ingredient)
                    IngredientTile(
                        ingredient.name,
                        selected,
                        { actions.toggle(ingredient) },
                        Modifier.fillMaxWidth(),
                        enabled = selected || !state.atLimit,
                        compact = true,
                    )
                }
                if (state.unavailableSelection.isNotEmpty()) {
                    item("unavailable") { Message(R.string.unavailable_ingredients) }
                    items(state.unavailableSelection, key = { it.id }) { ingredient ->
                        IngredientTile(ingredient.name, true, { actions.toggle(ingredient) }, Modifier.fillMaxWidth(), compact = true)
                    }
                }
            }
            PickerFooter(
                state,
                wide,
                {
                    keyboard?.hide()
                    actions.close()
                },
            )
        }
    }
}

@Composable
private fun PickerFooter(
    state: ConstructorUiState,
    wide: Boolean,
    close: () -> Unit,
) {
    val label =
        if (state.selected.isEmpty()) {
            stringResource(R.string.pick_ingredients)
        } else {
            stringResource(R.string.picker_done, state.selected.size)
        }
    val modifier = Modifier.fillMaxWidth().padding(horizontal = Layout.space24, vertical = Layout.space8)
    if (wide && state.atLimit) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(Layout.space12), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Message(R.string.bar_limit) }
            CocktailButton(label, close, Modifier.weight(1f))
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
            if (state.atLimit) Message(R.string.bar_limit)
            CocktailButton(label, close, Modifier.fillMaxWidth(), enabled = state.selected.isNotEmpty())
        }
    }
}

@Composable
private fun PickerHeader(
    query: String,
    actions: PickerCallbacks,
    wide: Boolean,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    if (wide) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Layout.space12)) {
            PickerTitle()
            CocktailSearchField(query, actions.search, { keyboard?.hide() }, Modifier.weight(1f))
            ClosePicker(actions.close)
        }
    } else {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PickerTitle()
                ClosePicker(actions.close)
            }
            CocktailSearchField(query, actions.search, { keyboard?.hide() }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PickerTitle() {
    Text(stringResource(R.string.ingredient_picker_title), style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun ClosePicker(onClose: () -> Unit) {
    IconButton(onClick = onClose) {
        Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.close_picker))
    }
}

@Composable
private fun Categories(
    state: ConstructorUiState,
    onFilter: (String?) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Layout.space8)) {
        item("all") {
            CocktailFilterChip(stringResource(R.string.all_ingredients), state.categoryCode == null, { onFilter(null) })
        }
        items(state.categories, key = { it.code }) { category ->
            CocktailFilterChip(category.displayName, state.categoryCode == category.code, { onFilter(category.code) })
        }
    }
}
