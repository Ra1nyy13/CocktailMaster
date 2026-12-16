package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalPalette
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.disabledLabel

// Редактирует текст и показывает постоянную подпись и ошибку формы.
//
// Параметр `value`. Текущее значение.
// Параметр `onValueChange`. Обработчик изменения текста.
// Параметр `label`. Видимая и доступная подпись поля.
// Параметр `modifier`. Модификатор блока поля.
// Параметр `placeholder`. Подсказка для пустого поля.
// Параметр `errorMessage`. Текст ошибки, если она есть.
// Параметр `enabled`. Доступность редактирования.
// Параметр `singleLine`. Ограничивает ввод одной строкой.
// Параметр `interactionSource`. Источник состояний взаимодействия с полем.
// Параметр `keyboardOptions`. Тип клавиатуры и действие IME.
// Параметр `maxLines`. Ограничивает высоту многострочного поля.
@Composable
fun CocktailTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    errorMessage: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
) {
    val semantics = if (errorMessage != null) Modifier.semantics { error(errorMessage) } else Modifier
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
            value,
            onValueChange,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }.then(semantics),
            enabled = enabled,
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            maxLines = maxLines,
            isError =
                errorMessage != null,
            placeholder = {
                Text(placeholder)
            },
            supportingText = errorMessage?.let { { Text(it) } },
            shape = MaterialTheme.shapes.small,
            colors =
                OutlinedTextFieldDefaults.colors(
                    disabledTextColor = disabledLabel,
                    disabledContainerColor = LocalPalette.current.disabled,
                    disabledPlaceholderColor = disabledLabel,
                ),
            interactionSource = interactionSource,
        )
    }
}
