package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Варианты информационной карточки содержимого. */
enum class ContentStatus { Loading, Empty, Error, Offline }

/** Объясняет состояние и передаёт повтор запроса вызывающей стороне. */
@Composable
fun ContentState(
    status: ContentStatus,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(Layout.space24), verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
            val title =
                when (status) {
                    ContentStatus.Loading -> R.string.loading_recipes
                    ContentStatus.Empty -> R.string.empty_title
                    ContentStatus.Error -> R.string.error_recipes
                    ContentStatus.Offline -> R.string.offline
                }
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            when (status) {
                ContentStatus.Loading -> CircularProgressIndicator()
                ContentStatus.Empty -> Text(stringResource(R.string.empty_hint))
                ContentStatus.Error, ContentStatus.Offline -> {
                    Icon(painterResource(if (status == ContentStatus.Offline) R.drawable.ic_offline else R.drawable.ic_error), null)
                    if (status == ContentStatus.Offline) Text(stringResource(R.string.offline_hint))
                    CocktailButton(stringResource(R.string.retry), onRetry)
                }
            }
        }
    }
}
