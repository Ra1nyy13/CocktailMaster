package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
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

// Маршрут создания рецепта вручную.
@Serializable
internal data object CreateRecipeRoute

// Маршрут редактирования локального рецепта по UUID.
@Serializable
internal data class EditRecipeRoute(
    val recipeId: String,
)

// Выбирает новый продукт либо заменяет конкретную строку в открытом редакторе.
@Serializable
internal data class EditorIngredientRoute(
    val rowId: String? = null,
)

internal const val REFRESH_SAVED_DETAILS = "refresh-saved-details"

// Связывает редактор с текущим маршрутом, подтверждением выхода.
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
    LaunchedEffect(entry, model, mode) {
        entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.open(mode) }
    }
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

    ChildRouteExit(entry, canSwipe = !state.writing && exitRequest == null) { requestExit(null) }
    PrimarySection(
        activeSection,
        settings,
        appearance,
        ::requestExit,
        onBack = { requestExit(null) },
        wideBackTitle = visible.mode.title,
        hideBottomNavigationForIme = true,
    ) {
        RecipeEditorScreen(visible, model, chooseIngredient = { nav.openFrom(entry, EditorIngredientRoute(it)) })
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

// Возвращает выбранный продукт родительской форме и отменяет справочник при фактическом выходе.
@Composable
internal fun EditorIngredientDestination(
    entry: NavBackStackEntry,
    route: EditorIngredientRoute,
    model: RecipeEditorViewModel,
    nav: NavHostController,
) {
    val state by model.uiState.collectAsStateWithLifecycle()

    fun close() {
        if (nav.currentBackStackEntry != entry) return
        model.cancelCatalog()
        nav.popBackStack()
    }
    ChildRouteExit(entry, onExit = ::close)
    EditorIngredientPicker(
        previous = state.form?.ingredients?.firstOrNull { it.id == route.rowId },
        catalog = state.catalog,
        loadCatalog = model::loadCatalog,
        select = { name, catalogId ->
            if (nav.currentBackStackEntry == entry && entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                model.chooseIngredient(route.rowId, name, catalogId)
                close()
            }
        },
        close = ::close,
        cancelCatalog = model::cancelCatalog,
        cancelled = state.catalogCancelled,
        wait = state.catalogWait,
        connectivity = model.connectivityStatus.collectAsStateWithLifecycle().value,
        offlineIngredients = model.offlineIngredients,
    )
}
