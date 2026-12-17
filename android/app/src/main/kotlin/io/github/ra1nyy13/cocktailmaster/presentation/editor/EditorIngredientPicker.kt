package io.github.ra1nyy13.cocktailmaster.presentation.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.presentation.IngredientChoice
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.chip.CocktailFilterChip
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.NetworkErrorContent
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.OfflineNotice
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ServerWait
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.message
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.ingredient.IngredientTile
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input.CocktailSearchField
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input.CocktailTextField
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

// Позволяет выбрать продукт из справочника или ввести название локально.
@Composable
internal fun EditorIngredientPicker(
    previous: IngredientInput?,
    catalog: LoadState<List<CatalogIngredient>>,
    loadCatalog: () -> Unit,
    select: (String, String?) -> Unit,
    close: () -> Unit,
    cancelCatalog: () -> Unit = {},
    cancelled: Boolean = false,
    wait: ServerWait = ServerWait.Initial,
    connectivity: ConnectivityStatus = ConnectivityStatus.UNKNOWN,
    offlineIngredients: List<IngredientChoice>? = null,
) {
    var fromCatalog by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf(previous?.name.orEmpty()) }
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(Layout.space16),
                verticalArrangement = Arrangement.spacedBy(Layout.space8),
            ) {
                item("title") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val label = if (previous == null) R.string.ingredient_picker_title else R.string.editor_replace_ingredient
                        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = close) {
                            Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.close_picker))
                        }
                    }
                }
                if (offlineIngredients == null) {
                    item("tabs") {
                        Row(horizontalArrangement = Arrangement.spacedBy(Layout.space8)) {
                            CocktailFilterChip(stringResource(R.string.editor_manual), !fromCatalog, {
                                fromCatalog = false
                                cancelCatalog()
                            })
                            CocktailFilterChip(
                                stringResource(R.string.editor_dictionary),
                                fromCatalog,
                                {
                                    fromCatalog = true
                                    loadCatalog()
                                },
                            )
                        }
                    }
                }

                if (offlineIngredients != null || fromCatalog) {
                    if (offlineIngredients == null) {
                        item("connection") {
                            OfflineNotice(connectivity)
                        }
                    }
                    item("search") {
                        CocktailSearchField(
                            query,
                            { query = it },
                            { keyboard?.hide() },
                            Modifier.fillMaxWidth(),
                        )
                    }
                    val onSelect: (IngredientChoice) -> Unit = {
                        keyboard?.hide()
                        select(it.name, it.id)
                    }
                    if (offlineIngredients != null) {
                        ingredientMatches(offlineIngredients, query, onSelect)
                    } else {
                        when (catalog) {
                            LoadState.Loading ->
                                item("loading") {
                                    ContentState(
                                        if (cancelled) ContentStatus.Empty else ContentStatus.Loading,
                                        stringResource(
                                            if (cancelled) {
                                                R.string.network_cancelled
                                            } else {
                                                wait.message(R.string.catalog_loading)
                                            },
                                        ),
                                        actionLabel =
                                            stringResource(
                                                if (cancelled) R.string.retry else R.string.network_cancel,
                                            ),
                                        onAction = if (cancelled) loadCatalog else cancelCatalog,
                                    )
                                }

                            LoadState.Empty ->
                                item("empty") {
                                    ContentState(
                                        ContentStatus.Empty,
                                        stringResource(R.string.ingredient_catalog_empty),
                                    )
                                }

                            is LoadState.Error ->
                                item("error") {
                                    NetworkErrorContent(
                                        catalog.cause,
                                        R.string.catalog_load_error,
                                        loadCatalog,
                                        invalidResponse = R.string.catalog_invalid_response,
                                        window = catalog.retry,
                                    )
                                }

                            is LoadState.Content ->
                                ingredientMatches(
                                    catalog.value.map { IngredientChoice(it.id, it.name) },
                                    query,
                                    onSelect,
                                )
                        }
                    }
                } else {
                    item("name") {
                        CocktailTextField(
                            name,
                            { name = it },
                            stringResource(R.string.editor_product_name),
                            Modifier.fillMaxWidth(),
                        )
                    }
                    item("confirm") {
                        CocktailButton(
                            stringResource(R.string.editor_use_product),
                            {
                                keyboard?.hide()
                                select(name.trim(), null)
                            },
                            Modifier.fillMaxWidth(),
                            enabled = name.isNotBlank(),
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.ingredientMatches(
    choices: List<IngredientChoice>,
    query: String,
    select: (IngredientChoice) -> Unit,
) {
    val matches = choices.filter { it.name.contains(query.trim(), ignoreCase = true) }
    if (matches.isEmpty()) {
        item("no-matches") { ContentState(ContentStatus.Empty, stringResource(R.string.search_empty)) }
    }
    items(matches, key = { it.id }) {
        IngredientTile(
            it.name,
            selected = false,
            onClick = { select(it) },
            modifier = Modifier.fillMaxWidth(),
            compact = true,
        )
    }
}
