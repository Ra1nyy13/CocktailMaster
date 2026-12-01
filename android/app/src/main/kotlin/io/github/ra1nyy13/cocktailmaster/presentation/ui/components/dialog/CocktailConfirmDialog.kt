package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.dialog

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton

/**
 * Запрашивает подтверждение и передаёт результат вызывающему экрану.
 *
 * @param title Заголовок диалога.
 * @param message Объяснение последствий действия.
 * @param confirmText Подпись кнопки подтверждения.
 * @param onConfirm Обработчик подтверждения.
 * @param onDismiss Обработчик закрытия системной кнопкой или касанием вне диалога.
 * @param modifier Модификатор диалога.
 * @param cancelText Подпись кнопки отмены.
 * @param onCancel Обработчик нажатия кнопки отмены.
 */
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
