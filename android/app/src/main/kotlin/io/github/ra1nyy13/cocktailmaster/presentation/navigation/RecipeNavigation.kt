package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CatalogViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.favorites.FavoritesViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationSessionViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ResultViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.DetailsSource
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetails
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsActions
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsScreen
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.SavedRecipeSnackbar
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Создаёт модели маршрутов в области видимости их записи навигации. */
internal class LibraryModels(
    val catalog: @Composable (NavBackStackEntry) -> CatalogViewModel = { hiltViewModel(it) },
    val favorites: @Composable (NavBackStackEntry) -> FavoritesViewModel = { hiltViewModel(it) },
    val details: @Composable (NavBackStackEntry) -> RecipeDetailsViewModel = { hiltViewModel(it) },
    val editor: @Composable (NavBackStackEntry) -> RecipeEditorViewModel = { hiltViewModel(it) },
    val preparation: @Composable (NavBackStackEntry) -> PreparationViewModel = { hiltViewModel(it) },
    val session: @Composable (NavBackStackEntry) -> PreparationSessionViewModel = { hiltViewModel(it) },
    val result: @Composable (NavBackStackEntry) -> ResultViewModel = { hiltViewModel(it) },
)

/** Соединяет состояние подробностей с навигацией, подтверждением удаления и показом Snackbar. */
@Composable
internal fun RecipeDetailsDestination(
    entry: NavBackStackEntry,
    source: DetailsSource,
    model: RecipeDetailsViewModel,
    sessions: RecipeSessionStore,
    nav: NavHostController,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    selectSection: (MainDestination) -> Unit,
) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val lifecycleState by entry.lifecycle.currentStateFlow.collectAsState()
    val back: () -> Unit = {
        if (nav.currentBackStackEntry == entry && !model.uiState.value.writing) nav.popBackStack()
    }
    ChildRouteExit(entry, canSwipe = !state.writing, onExit = back)
    LaunchedEffect(entry, model) {
        entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (model.uiState.value.load is LoadState.Content) model.refreshLocalCopy()
            model.open(source)
            if (source is DetailsSource.Saved && entry.savedStateHandle.remove<Boolean>(REFRESH_SAVED_DETAILS) == true) {
                model.refreshSavedRecipe()
            }
            model.uiState.collect { current ->
                if (current.deleted && nav.currentBackStackEntry == entry) {
                    nav.selectSection(MainDestination.Favorites)
                }
            }
        }
    }
    PrimarySection(
        if (source is DetailsSource.External) MainDestination.Catalog else MainDestination.Favorites,
        settings,
        appearance,
        { if (!model.uiState.value.writing) selectSection(it) },
        onBack = back,
    ) {
        Box(Modifier.fillMaxSize()) {
            RecipeDetailsScreen(
                state,
                RecipeDetailsActions(
                    model::retryRead,
                    model::refreshLocalCopy,
                    model::save,
                    model::requestDelete,
                    model::deleteConfirmed,
                    model::cancelDelete,
                    edit = { id ->
                        if (nav.currentBackStackEntry == entry && !model.uiState.value.writing) {
                            entry.savedStateHandle[REFRESH_SAVED_DETAILS] = true
                            nav.openFrom(entry, EditRecipeRoute(id))
                        }
                    },
                ) { details ->
                    if (nav.currentBackStackEntry == entry && !model.uiState.value.writing) {
                        val route =
                            when (details) {
                                is RecipeDetails.External -> PreparationGraph(sessions.save(details.original), PreparationSource.EXTERNAL)
                                is RecipeDetails.Saved -> {
                                    entry.savedStateHandle[REFRESH_SAVED_DETAILS] = true
                                    PreparationGraph(details.recipe.id, PreparationSource.SAVED)
                                }
                                is RecipeDetails.Temporary -> null
                            }
                        if (route != null) nav.openFrom(entry, route)
                    }
                },
            )
            if (lifecycleState == Lifecycle.State.RESUMED && nav.currentBackStackEntry == entry) {
                SavedRecipeSnackbar(
                    pending = state.savedNotice,
                    canDraw = { entry.lifecycle.currentState == Lifecycle.State.RESUMED && nav.currentBackStackEntry == entry },
                    onDrawn = { model.acknowledgeSavedNotice() },
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = Layout.space24)
                            .padding(bottom = Layout.button + Layout.space16),
                )
            }
        }
    }
}
