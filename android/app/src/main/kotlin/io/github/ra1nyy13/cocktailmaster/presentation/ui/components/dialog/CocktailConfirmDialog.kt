package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.dialog

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton

/** Запрашивает подтверждение действия. Отмена и закрытие передаются владельцу отдельно. */
@Composable
fun CocktailConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    cancelText: String = stringResource(R.string.cancel_label),
    onCancel: () -> Unit = onDismiss,
) {
    AlertDialog(modifier = modifier, onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(message) }, confirmButton = {
        CocktailButton(confirmText, onConfirm, kind = ButtonKind.Destructive)
    }, dismissButton = { CocktailButton(cancelText, onCancel, kind = ButtonKind.Text) })
}
