package io.github.ra1nyy13.cocktailmaster.presentation.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.usesWideLayout
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeCollection
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeListCard
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeLoadError
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.fullWidthItem
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

internal const val FAVORITES_LIST_TAG = "favorites-list"

/** Показывает локальную коллекцию, сохраняя порядок снимков из хранилища. */
@Composable
internal fun FavoritesScreen(
    state: LoadState<List<CocktailRecipe>>,
    retry: () -> Unit,
    createRecipe: () -> Unit,
    openRecipe: (String) -> Unit,
) {
    val wide = usesWideLayout()
    RecipeCollection(Modifier.testTag(FAVORITES_LIST_TAG)) {
        fullWidthItem("header") {
            Column(verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
                if (!wide) Text(stringResource(R.string.favorites), style = MaterialTheme.typography.headlineSmall)
                CocktailButton(stringResource(R.string.favorite_create), createRecipe, Modifier.fillMaxWidth())
            }
        }
        when (state) {
            LoadState.Loading ->
                fullWidthItem("loading") {
                    ContentState(ContentStatus.Loading, stringResource(R.string.favorites_loading), Modifier.fillMaxWidth())
                }
            LoadState.Empty ->
                fullWidthItem("empty") {
                    ContentState(
                        ContentStatus.Empty,
                        stringResource(R.string.favorites_empty),
                        Modifier.fillMaxWidth(),
                        stringResource(R.string.favorites_empty_hint),
                    )
                }
            is LoadState.Error ->
                fullWidthItem("error") { RecipeLoadError(state.cause, R.string.favorites_read_error, retry) }
            is LoadState.Content ->
                items(state.value, key = { "saved-${it.id}" }) { recipe ->
                    RecipeListCard(
                        recipe.name,
                        recipe.imageUrl,
                        cacheOnly = true,
                        onOpen = { openRecipe(recipe.id) },
                        description = recipe.ingredients.take(3).joinToString(" · ") { it.name },
                    )
                }
        }
    }
}
