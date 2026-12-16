package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.editor.EditorIngredientPicker
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorMode
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorScreen
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.editor.title
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.dialog.CocktailConfirmDialog
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import kotlinx.serialization.Serializable

/** Маршрут создания рецепта вручную. */
@Serializable
internal data object CreateRecipeRoute

/** Маршрут редактирования локального рецепта по UUID. */
@Serializable
internal data class EditRecipeRoute(
    val recipeId: String,
)

internal const val REFRESH_SAVED_DETAILS = "refresh-saved-details"

/** Связывает редактор с текущим маршрутом, подтверждением выхода. */
@Composable
internal fun RecipeEditorDestination(
    entry: NavBackStackEntry,
    mode: RecipeEditorMode,
    model: RecipeEditorViewModel,
    nav: NavHostController,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    selectSection: (MainDestination) -> Unit,
    activeSection: MainDestination = MainDestination.Favorites,
) {
    val state by model.uiState.collectAsStateWithLifecycle()
    var exitRequest by rememberSaveable { mutableStateOf<String?>(null) }
    var pickerRow by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(model, mode) { model.open(mode) }
    val visible = if (state.form == null) state.copy(mode = mode) else state

    fun leave(section: MainDestination?) {
        if (nav.currentBackStackEntry != entry || model.uiState.value.writing) return
        if (nav.popBackStack() && section != null) selectSection(section)
    }

    fun requestExit(section: MainDestination?) {
        if (nav.currentBackStackEntry != entry || model.uiState.value.writing) return
        if (model.uiState.value.dirty) {
            exitRequest = section?.name.orEmpty()
        } else {
            leave(section)
        }
    }

    BackHandler { requestExit(null) }
    PrimarySection(
        activeSection,
        settings,
        appearance,
        ::requestExit,
        onBack = { requestExit(null) },
        wideBackTitle = visible.mode.title,
        hideBottomNavigationForIme = true,
    ) {
        RecipeEditorScreen(visible, model, chooseIngredient = { pickerRow = it.orEmpty() })
    }
    pickerRow?.let { rowId ->
        EditorIngredientPicker(
            previous = state.form?.ingredients?.firstOrNull { it.id == rowId },
            catalog = state.catalog,
            loadCatalog = model::loadCatalog,
            select = { name, catalogId ->
                model.chooseIngredient(rowId.ifEmpty { null }, name, catalogId)
                model.cancelCatalog()
                pickerRow = null
            },
            close = {
                model.cancelCatalog()
                pickerRow = null
            },
            cancelCatalog = model::cancelCatalog,
            cancelled = state.catalogCancelled,
            wait = state.catalogWait,
            connectivity = model.connectivityStatus.collectAsStateWithLifecycle().value,
        )
    }
    exitRequest?.let { target ->
        CocktailConfirmDialog(
            stringResource(R.string.editor_discard_title),
            stringResource(R.string.editor_discard_body),
            stringResource(R.string.editor_discard_confirm),
            onConfirm = {
                exitRequest = null
                leave(MainDestination.entries.firstOrNull { it.name == target })
            },
            onDismiss = { exitRequest = null },
        )
    }
}
