package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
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
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.SavedRecipeSnackbar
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

/** Связывает редактор с текущим маршрутом, подтверждением выхода и доставкой уведомлений. */
@Composable
internal fun RecipeEditorDestination(
    entry: NavBackStackEntry,
    mode: RecipeEditorMode,
    model: RecipeEditorViewModel,
    nav: NavHostController,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    selectSection: (MainDestination) -> Unit,
) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val lifecycle by entry.lifecycle.currentStateFlow.collectAsState()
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
        MainDestination.Favorites,
        settings,
        appearance,
        ::requestExit,
        onBack = { requestExit(null) },
        wideBackTitle = visible.mode.title,
        hideBottomNavigationForIme = true,
    ) {
        RecipeEditorScreen(visible, model, { pickerRow = it.orEmpty() }) {
            if (lifecycle == Lifecycle.State.RESUMED && nav.currentBackStackEntry == entry) {
                SavedRecipeSnackbar(
                    pending = state.pendingNotices > 0,
                    canDraw = { entry.lifecycle.currentState == Lifecycle.State.RESUMED && nav.currentBackStackEntry == entry },
                    onDrawn = model::acknowledgeSavedNotice,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    pickerRow?.let { rowId ->
        EditorIngredientPicker(
            previous = state.form?.ingredients?.firstOrNull { it.id == rowId },
            catalog = state.catalog,
            loadCatalog = model::loadCatalog,
            select = { name, catalogId ->
                model.chooseIngredient(rowId.ifEmpty { null }, name, catalogId)
                pickerRow = null
            },
            close = { pickerRow = null },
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
