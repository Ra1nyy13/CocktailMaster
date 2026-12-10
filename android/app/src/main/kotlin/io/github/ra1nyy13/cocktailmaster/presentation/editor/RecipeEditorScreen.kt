package io.github.ra1nyy13.cocktailmaster.presentation.editor

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.usesWideLayout
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeLoadError
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.CocktailSnackbar
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.input.CocktailTextField
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

internal const val EDITOR_FORM_TAG = "editor-form"
internal const val EDITOR_METHOD_TAG = "editor-method"

@get:StringRes
internal val RecipeEditorMode.title: Int
    get() = if (this == RecipeEditorMode.Create) R.string.editor_create_title else R.string.editor_edit_title

/** Показывает одну форму для нового и сохранённого рецептов и закрепляет результат записи. */
@Composable
internal fun RecipeEditorScreen(
    state: RecipeEditorUiState,
    model: RecipeEditorViewModel,
    chooseIngredient: (String?) -> Unit,
    notice: @Composable () -> Unit,
) {
    val wide = usesWideLayout()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val form = state.form
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val split = landscape && maxWidth >= 560.dp
        val compact = maxHeight < 640.dp
        val spacing = if (landscape) Layout.space8 else Layout.space12
        val padding = PaddingValues(horizontal = Layout.space24, vertical = spacing)
        Column(Modifier.widthIn(max = 920.dp).fillMaxSize()) {
            if (form == null) {
                LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(spacing)) {
                    if (!wide) item("title") { EditorHeading(state.mode) }
                    item("status") { ReadStatus(state.readError, model::retryRead) }
                }
            } else if (split) {
                Row(Modifier.fillMaxSize()) {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxSize().testTag(EDITOR_FORM_TAG),
                        contentPadding = padding,
                        verticalArrangement = Arrangement.spacedBy(spacing),
                    ) {
                        ingredientFields(form, state, model, chooseIngredient)
                    }
                    Column(Modifier.weight(1f).fillMaxSize()) {
                        LazyColumn(
                            Modifier.weight(1f, fill = false).fillMaxWidth().testTag(EDITOR_METHOD_TAG),
                            contentPadding = padding,
                            verticalArrangement = Arrangement.spacedBy(spacing),
                        ) {
                            preparationFields(form, state, model)
                        }
                        EditorFooter(state, model::save, notice)
                    }
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f, fill = compact).fillMaxWidth().testTag(EDITOR_FORM_TAG),
                    contentPadding = padding,
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    if (!wide) item("title") { EditorHeading(state.mode) }
                    ingredientFields(form, state, model, chooseIngredient)
                    preparationFields(form, state, model)
                }
                EditorFooter(state, model::save, notice)
            }
        }
    }
}

private fun LazyListScope.ingredientFields(
    form: RecipeEditorForm,
    state: RecipeEditorUiState,
    model: RecipeEditorViewModel,
    chooseIngredient: (String?) -> Unit,
) {
    item("name") {
        CocktailTextField(
            form.name,
            model::editName,
            stringResource(R.string.editor_name),
            Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.editor_name_hint),
            errorMessage = errorText(state.errors.name, R.string.editor_name_required),
            enabled = !state.writing,
        )
    }
    item("ingredients") {
        Column {
            Text(stringResource(R.string.recipe_ingredient_list), style = MaterialTheme.typography.titleMedium)
            if (state.errors.ingredients) FieldError(R.string.editor_ingredients_required)
        }
    }
    itemsIndexed(form.ingredients, key = { _, row -> row.id }) { index, row ->
        EditorIngredientRow(
            row,
            state.errors.rows[row.id],
            model,
            enabled = !state.writing,
            canMoveUp = index > 0,
            canMoveDown = index < form.ingredients.lastIndex,
            chooseIngredient = { chooseIngredient(row.id) },
        )
    }
    item("add") {
        CocktailButton(
            stringResource(R.string.editor_add_ingredient),
            { chooseIngredient(null) },
            Modifier.fillMaxWidth(),
            enabled = !state.writing,
            kind = ButtonKind.Outline,
        )
    }
}

private fun LazyListScope.preparationFields(
    form: RecipeEditorForm,
    state: RecipeEditorUiState,
    model: RecipeEditorViewModel,
) {
    item("method") {
        val options =
            listOf(
                PreparationMethod.SHAKE to R.string.method_shake,
                PreparationMethod.STIR to R.string.method_stir,
                PreparationMethod.BUILD to R.string.method_build,
            )
        EditorSelect(
            label = stringResource(R.string.recipe_method),
            value = form.method,
            options = options,
            placeholder =
                stringResource(
                    if (state.mode is RecipeEditorMode.EditSaved) R.string.recipe_unknown_method else R.string.editor_method_hint,
                ),
            enabled = !state.writing,
            onSelect = model::selectMethod,
            error = errorText(state.errors.method, R.string.editor_method_required),
        )
    }
    item("instructions") {
        CocktailTextField(
            form.instructions,
            model::editInstructions,
            stringResource(R.string.recipe_instructions),
            Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.editor_instruction_hint),
            errorMessage = errorText(state.errors.instructions, R.string.editor_instructions_required),
            enabled = !state.writing,
            singleLine = false,
            maxLines = 6,
        )
    }
}

@Composable
private fun EditorHeading(mode: RecipeEditorMode) {
    Text(stringResource(mode.title), style = MaterialTheme.typography.headlineSmall)
}

@Composable
private fun ReadStatus(
    error: DomainError?,
    retry: () -> Unit,
) {
    when (error) {
        null -> ContentState(ContentStatus.Loading, stringResource(R.string.recipe_details_loading), Modifier.fillMaxWidth())
        DomainError.NotFound ->
            ContentState(
                ContentStatus.Empty,
                stringResource(R.string.recipe_details_missing),
                Modifier.fillMaxWidth(),
                actionLabel = stringResource(R.string.retry),
                onAction = retry,
            )
        else -> RecipeLoadError(error, R.string.favorites_read_error, retry)
    }
}

@Composable
private fun EditorFooter(
    state: RecipeEditorUiState,
    save: () -> Unit,
    notice: @Composable () -> Unit,
) {
    val focus = LocalFocusManager.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Layout.space24, vertical = Layout.space4),
        verticalArrangement = Arrangement.spacedBy(Layout.space4),
    ) {
        notice()
        if (state.reviewInstructions) {
            Text(
                stringResource(R.string.editor_review_instructions),
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        val error =
            when (state.writeError) {
                null -> null
                DomainError.NotFound -> R.string.editor_write_missing
                DomainError.WriteConflict -> R.string.editor_write_conflict
                is DomainError.Validation ->
                    if (state.errors == RecipeEditorErrors()) R.string.editor_validation_error else R.string.editor_validation_summary
                else -> R.string.recipe_save_error
            }
        if (error != null) {
            CocktailSnackbar(
                stringResource(error),
                true,
                Modifier.fillMaxWidth(),
            )
        }
        CocktailButton(
            stringResource(
                when {
                    state.writing -> R.string.recipe_saving
                    state.saved -> R.string.saved
                    else -> R.string.recipe_save
                },
            ),
            {
                focus.clearFocus()
                save()
            },
            Modifier.fillMaxWidth(),
            enabled = !state.writing && !state.saved,
        )
    }
}

/** Возвращает сообщение поля при наличии ошибки. */
@Composable
internal fun errorText(
    show: Boolean,
    @StringRes message: Int,
): String? = if (show) stringResource(message) else null

/** Показывает ошибку рядом с соответствующим полем. */
@Composable
internal fun FieldError(
    @StringRes message: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        stringResource(message),
        modifier,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
    )
}
