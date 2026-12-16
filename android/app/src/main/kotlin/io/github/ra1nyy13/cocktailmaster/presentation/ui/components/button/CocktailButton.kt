package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalPalette
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.disabledLabel

// Назначение действия и степень визуального акцента.
enum class ButtonKind { Primary, Outline, Text, Destructive }

// Показывает действие с фирменным оформлением и блокирует повторное нажатие во время загрузки.
//
// Параметр `text`. Подпись действия.
// Параметр `onClick`. Обработчик нажатия.
// Параметр `modifier`. Модификатор кнопки.
// Параметр `kind`. Визуальный приоритет действия.
// Параметр `enabled`. Доступность нажатия.
// Параметр `isLoading`. Признак выполняемой операции.
// Параметр `interactionSource`. Источник состояний нажатия и фокуса.
@Composable
fun CocktailButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val palette = LocalPalette.current
    val background =
        when (kind) {
            ButtonKind.Primary -> if (pressed) palette.primaryPressed else colors.primary
            ButtonKind.Destructive -> if (pressed) colors.errorContainer else colors.error
            else -> if (pressed) colors.secondaryContainer else Color.Transparent
        }
    val foreground =
        when (kind) {
            ButtonKind.Primary -> if (pressed && background == colors.primaryContainer) colors.onPrimaryContainer else colors.onPrimary
            ButtonKind.Destructive -> if (pressed) colors.onErrorContainer else colors.onError
            ButtonKind.Outline -> if (pressed) colors.onSecondaryContainer else colors.secondary
            ButtonKind.Text -> if (pressed) colors.onSecondaryContainer else colors.primary
        }
    val border =
        when {
            focused && enabled && !isLoading -> {
                val focusColor = if (background == Color.Transparent) colors.primary else foreground
                BorderStroke(Layout.focus, focusColor)
            }
            kind == ButtonKind.Outline -> BorderStroke(Layout.border, colors.outline)
            else -> null
        }
    val loadingLabel = stringResource(R.string.loading)
    Button(
        onClick = onClick,
        modifier =
            modifier.sizeIn(minWidth = Layout.touch, minHeight = Layout.button).semantics {
                if (isLoading) stateDescription = loadingLabel
            },
        enabled =
            enabled && !isLoading,
        shape = Layout.buttonShape,
        interactionSource = interactionSource,
        border = border,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = background,
                contentColor = foreground,
                disabledContainerColor = if (isLoading) background else palette.disabled,
                disabledContentColor = if (isLoading) foreground else disabledLabel,
            ),
    ) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(Layout.space20), color = foreground, strokeWidth = Layout.focus)
            Spacer(Modifier.width(Layout.space8))
        }
        Text(text)
    }
}
