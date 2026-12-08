package io.github.ra1nyy13.cocktailmaster.presentation.recipe

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.card.RecipeCard
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Раскладывает карточки по доступной ширине и оставляет заголовки полноширинными. */
@Composable
internal fun RecipeCollection(
    modifier: Modifier = Modifier,
    content: LazyGridScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (maxWidth >= 480.dp) 2 else 1),
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = Layout.space24, vertical = Layout.space12),
            horizontalArrangement = Arrangement.spacedBy(Layout.space12),
            verticalArrangement = Arrangement.spacedBy(Layout.space12),
            content = content,
        )
    }
}

internal fun LazyGridScope.fullWidthItem(
    key: String,
    content: @Composable () -> Unit,
) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
internal fun RecipeListCard(
    name: String,
    imageUrl: String?,
    cacheOnly: Boolean,
    onOpen: () -> Unit,
    description: String = "",
) {
    RecipeCard(
        title = name,
        description = description,
        saved = false,
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        horizontal = true,
        actionLabel = stringResource(R.string.recipe_open),
    ) {
        RecipeImage(imageUrl, cacheOnly, Modifier.size(Layout.space64 + Layout.space16, Layout.space64))
    }
}

@Composable
internal fun RecipeLoadError(
    error: DomainError,
    @StringRes fallback: Int,
    retry: () -> Unit,
) {
    val message =
        when (error) {
            DomainError.NetworkUnavailable -> R.string.constructor_offline
            DomainError.Timeout -> R.string.constructor_timeout
            DomainError.ServiceUnavailable, is DomainError.ServiceUnavailableWithRetry -> R.string.constructor_unavailable
            is DomainError.RateLimited -> R.string.constructor_rate_limited
            else -> fallback
        }
    ContentState(
        if (error == DomainError.NetworkUnavailable) ContentStatus.Offline else ContentStatus.Error,
        stringResource(message),
        Modifier.fillMaxWidth(),
        actionLabel = stringResource(R.string.retry),
        onAction = retry,
    )
}
