package io.github.ra1nyy13.cocktailmaster.presentation.editor

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input.CocktailTextField
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Отображает продукт, редактируемую меру и доступные действия для строки. */
@Composable
internal fun EditorIngredientRow(
    row: IngredientInput,
    errors: IngredientErrors?,
    model: RecipeEditorViewModel,
    enabled: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    chooseIngredient: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("editor-ingredient-${row.id}"),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(Layout.border, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(horizontal = Layout.space12, vertical = Layout.space4)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val replace = stringResource(R.string.editor_replace_product_action, row.name)
                TextButton(
                    onClick = chooseIngredient,
                    modifier = Modifier.weight(1f).semantics { contentDescription = replace },
                    enabled = enabled,
                    contentPadding = PaddingValues(end = Layout.space4),
                ) {
                    Text(row.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Icon(painterResource(R.drawable.ic_edit), null)
                }
                IngredientActionIcon(
                    R.drawable.ic_back,
                    R.string.editor_move_up,
                    row.name,
                    enabled && canMoveUp,
                    { model.moveIngredient(row.id, -1) },
                    90f,
                )
                IngredientActionIcon(
                    R.drawable.ic_back,
                    R.string.editor_move_down,
                    row.name,
                    enabled && canMoveDown,
                    { model.moveIngredient(row.id, 1) },
                    -90f,
                )
                IngredientActionIcon(R.drawable.ic_clear, R.string.editor_remove, row.name, enabled, { model.removeIngredient(row.id) })
            }
            if (errors?.product == true) FieldError(R.string.editor_product_invalid)
            when (val measure = row.preservedMeasure) {
                is IngredientQuantity.OriginalText -> ImportedMeasure(measure.text, enabled) { model.useMeasuredQuantity(row.id) }
                IngredientQuantity.Unknown ->
                    ImportedMeasure(
                        stringResource(R.string.unknown_measure),
                        enabled,
                    ) { model.useMeasuredQuantity(row.id) }
                else -> MeasuredQuantity(row, errors?.quantity == true, enabled, model)
            }
        }
    }
}

@Composable
private fun IngredientActionIcon(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    name: String,
    enabled: Boolean,
    onClick: () -> Unit,
    rotation: Float = 0f,
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(painterResource(icon), stringResource(label, name), Modifier.rotate(rotation))
    }
}

@Composable
private fun ImportedMeasure(
    text: String,
    enabled: Boolean,
    edit: () -> Unit,
) {
    Text(text, style = MaterialTheme.typography.bodyMedium)
    TextButton(onClick = edit, enabled = enabled) {
        Text(stringResource(R.string.editor_use_measured))
    }
}

@Composable
private fun MeasuredQuantity(
    row: IngredientInput,
    invalid: Boolean,
    enabled: Boolean,
    model: RecipeEditorViewModel,
) {
    val options =
        listOf(
            MeasurementUnit.ML to R.string.editor_unit_ml,
            MeasurementUnit.L to R.string.editor_unit_l,
            MeasurementUnit.G to R.string.editor_unit_g,
            MeasurementUnit.PCS to R.string.editor_unit_pcs,
        )
    val unit =
        when (row.unit) {
            MeasurementUnit.ML -> R.string.unit_ml
            MeasurementUnit.L -> R.string.unit_l
            MeasurementUnit.G -> R.string.unit_g
            MeasurementUnit.PCS -> R.string.unit_pcs
        }
    Row(horizontalArrangement = Arrangement.spacedBy(Layout.space8)) {
        CocktailTextField(
            row.amount,
            { model.editAmount(row.id, it) },
            stringResource(R.string.editor_amount),
            Modifier.weight(1f),
            errorMessage = errorText(invalid, R.string.editor_amount_invalid),
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        EditorSelect(
            label = stringResource(R.string.editor_unit),
            value = row.unit,
            options = options,
            placeholder = "",
            enabled = enabled,
            onSelect = { model.selectUnit(row.id, it) },
            modifier = Modifier.weight(0.7f),
            displayValue = stringResource(unit),
        )
    }
}

/** Показывает подписанное поле выбора и отметку установленного значения. */
@Composable
internal fun <T> EditorSelect(
    label: String,
    value: T?,
    options: List<Pair<T, Int>>,
    placeholder: String,
    enabled: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    displayValue: String? = null,
    error: String? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            Surface(
                onClick = { expanded = true },
                enabled = enabled,
                modifier =
                    Modifier.fillMaxWidth().semantics {
                        if (error != null) error(error)
                    },
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.small,
                border =
                    BorderStroke(
                        Layout.border,
                        if (error ==
                            null
                        ) {
                            MaterialTheme.colorScheme.outline
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    ),
            ) {
                Row(
                    Modifier.padding(Layout.space16),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Layout.space4),
                ) {
                    val selected = options.firstOrNull { it.first == value }
                    Text(displayValue ?: selected?.let { stringResource(it.second) } ?: placeholder, Modifier.weight(1f))
                    Icon(painterResource(R.drawable.ic_back), null, Modifier.rotate(-90f))
                }
            }
            DropdownMenu(expanded && enabled, { expanded = false }, Modifier.widthIn(min = 176.dp)) {
                for ((option, text) in options) {
                    DropdownMenuItem(
                        text = { Text(stringResource(text)) },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        },
                        trailingIcon = { if (option == value) Icon(painterResource(R.drawable.ic_check), null) },
                    )
                }
            }
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}
