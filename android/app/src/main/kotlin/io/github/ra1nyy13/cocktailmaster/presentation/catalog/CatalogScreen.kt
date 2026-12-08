package io.github.ra1nyy13.cocktailmaster.presentation.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.SearchMode
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.usesWideLayout
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeCollection
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeListCard
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeLoadError
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.fullWidthItem
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.chip.CocktailFilterChip
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input.CocktailSearchField
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

internal const val CATALOG_LIST_TAG = "catalog-list"

internal data class CatalogActions(
    val editQuery: (String) -> Unit,
    val selectMode: (SearchMode) -> Unit,
    val submit: () -> Unit,
    val cancel: () -> Unit,
    val retry: () -> Unit,
    val featured: () -> Unit,
    val openRecipe: (String) -> Unit,
)

/** Показывает подборку или результаты явного поиска по одному из двух режимов. */
@Composable
internal fun CatalogScreen(
    state: CatalogUiState,
    actions: CatalogActions,
) {
    val wide = usesWideLayout()
    RecipeCollection(Modifier.testTag(CATALOG_LIST_TAG)) {
        fullWidthItem("search") { CatalogSearch(state, actions, wide) }
        when (val results = state.results) {
            LoadState.Loading ->
                fullWidthItem("loading") {
                    ContentState(
                        ContentStatus.Loading,
                        stringResource(R.string.cocktail_collection_loading),
                        Modifier.fillMaxWidth(),
                        actionLabel = stringResource(R.string.cocktail_search_cancel),
                        onAction = actions.cancel,
                    )
                }
            LoadState.Empty ->
                fullWidthItem("empty") {
                    ContentState(
                        ContentStatus.Empty,
                        stringResource(R.string.cocktail_collection_empty),
                        Modifier.fillMaxWidth(),
                        stringResource(R.string.search_empty_hint),
                        stringResource(R.string.retry),
                        actions.retry,
                    )
                }
            is LoadState.Error ->
                fullWidthItem("error") { RecipeLoadError(results.cause, R.string.cocktail_collection_error, actions.retry) }
            null ->
                fullWidthItem("cancelled") {
                    ContentState(
                        ContentStatus.Empty,
                        stringResource(R.string.cocktail_search_cancelled),
                        Modifier.fillMaxWidth(),
                        actionLabel = stringResource(R.string.retry),
                        onAction = actions.retry,
                    )
                }
            is LoadState.Content -> {
                fullWidthItem("results") {
                    val heading =
                        if (state.request ==
                            CatalogRequest.Featured
                        ) {
                            R.string.featured_cocktails
                        } else {
                            R.string.cocktail_search_results
                        }
                    Text(stringResource(heading), style = MaterialTheme.typography.titleLarge)
                }
                items(results.value, key = { "external-${it.id}" }) { preview ->
                    RecipeListCard(preview.name, preview.image, cacheOnly = false, onOpen = { actions.openRecipe(preview.id) })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogSearch(
    state: CatalogUiState,
    actions: CatalogActions,
    wide: Boolean,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val submit: () -> Unit = {
        keyboard?.hide()
        actions.submit()
    }
    Column(verticalArrangement = Arrangement.spacedBy(Layout.space4)) {
        if (!wide) Text(stringResource(R.string.catalog), style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Layout.space8)) {
            CocktailFilterChip(
                stringResource(R.string.cocktail_search_name),
                state.mode == SearchMode.NAME,
                { actions.selectMode(SearchMode.NAME) },
                Modifier.weight(1f),
                showCheck = false,
            )
            CocktailFilterChip(
                stringResource(R.string.cocktail_search_ingredient),
                state.mode == SearchMode.INGREDIENT,
                { actions.selectMode(SearchMode.INGREDIENT) },
                Modifier.weight(1f),
                showCheck = false,
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val hint = if (state.mode == SearchMode.NAME) R.string.cocktail_name_query else R.string.cocktail_ingredient_query
            CocktailSearchField(state.query, actions.editQuery, { submit() }, Modifier.weight(1f), hint = stringResource(hint))
            IconButton(onClick = submit, enabled = state.query.isNotBlank()) {
                Icon(painterResource(R.drawable.ic_search), stringResource(R.string.cocktail_search_submit))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Layout.space4)) {
            for (filter in listOf(R.string.all_ingredients, R.string.cocktail_filter_alcoholic, R.string.cocktail_filter_non_alcoholic)) {
                TextButton(
                    onClick = {},
                    enabled = false,
                    contentPadding = PaddingValues(horizontal = Layout.space8, vertical = Layout.space4),
                ) { Text(stringResource(filter), style = MaterialTheme.typography.labelSmall) }
            }
        }
        if (state.request is CatalogRequest.Search) {
            TextButton(onClick = actions.featured) { Text(stringResource(R.string.cocktail_search_reset)) }
        }
    }
}
