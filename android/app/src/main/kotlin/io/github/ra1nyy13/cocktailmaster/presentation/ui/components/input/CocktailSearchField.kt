package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

// Редактирует и отправляет поисковый запрос с клавиатуры.
//
// Параметр `query`. Текущий запрос.
// Параметр `onQueryChange`. Обработчик изменения или очистки запроса.
// Параметр `onSearch`. Обработчик отправки текущего запроса.
// Параметр `modifier`. Модификатор поля.
// Параметр `loading`. Управляет видимостью индикатора поиска.
// Параметр `hint`. Подсказка для текущего режима поиска.
@Composable
fun CocktailSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    hint: String? = null,
) {
    OutlinedTextField(
        query,
        onQueryChange,
        modifier = modifier,
        singleLine = true,
        label = {
            Text(stringResource(R.string.search_label))
        },
        placeholder = hint?.let { { Text(it) } },
        shape = MaterialTheme.shapes.small,
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (loading) CircularProgressIndicator(Modifier.size(Layout.space24), strokeWidth = Layout.focus)
                if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        onQueryChange("")
                    }) { Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.clear_search)) }
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
    )
}
