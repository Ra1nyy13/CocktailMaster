package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CatalogViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.PreparationScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.favorites.FavoritesViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.DetailsSource
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetails
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsActions
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsScreen
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeLoadError
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.SavedRecipeSnackbar
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

internal class LibraryModels(
    val catalog: @Composable (NavBackStackEntry) -> CatalogViewModel = { hiltViewModel(it) },
    val favorites: @Composable (NavBackStackEntry) -> FavoritesViewModel = { hiltViewModel(it) },
    val details: @Composable (NavBackStackEntry) -> RecipeDetailsViewModel = { hiltViewModel(it) },
    val editor: @Composable (NavBackStackEntry) -> RecipeEditorViewModel = { hiltViewModel(it) },
    val preparation: @Composable (NavBackStackEntry) -> PreparationViewModel = { hiltViewModel(it) },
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
    BackHandler(enabled = state.writing) {}
    LaunchedEffect(entry, model) {
        model.open(source)
        entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            model.refreshLocalCopy()
            if (source is DetailsSource.Saved && entry.savedStateHandle.remove<Boolean>(REFRESH_SAVED_DETAILS) == true) {
                model.refreshSavedRecipe()
            }
            model.uiState.collect { current ->
                if (current.deleted && nav.currentBackStackEntry == entry) {
                    if (!nav.popBackStack<FavoritesRoute>(inclusive = false)) nav.selectSection(MainDestination.Favorites)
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
                                is RecipeDetails.External -> PreparationRoute(sessions.save(details.original), PreparationSource.EXTERNAL)
                                is RecipeDetails.Saved -> PreparationRoute(details.recipe.id, PreparationSource.SAVED)
                            }
                        nav.openFrom(entry, route)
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

/** Загружает сохранённый рецепт по UUID либо использует оригинал из временной сессии. */
@Composable
internal fun PreparationDestination(
    entry: NavBackStackEntry,
    nav: NavHostController,
    sessions: RecipeSessionStore,
    constructorModel: @Composable (NavBackStackEntry) -> ConstructorViewModel,
    detailsModel: @Composable (NavBackStackEntry) -> RecipeDetailsViewModel,
    preparationModel: @Composable (NavBackStackEntry) -> PreparationViewModel,
) {
    val route = entry.toRoute<PreparationRoute>()
    val fromConstructor = route.source == PreparationSource.CONSTRUCTOR
    val close: () -> Unit = {
        if (nav.currentBackStackEntry == entry) {
            if (route.source != PreparationSource.SAVED) sessions.finish(route.recipeId)
            nav.popBackStack()
        }
    }
    BackHandler(onBack = close)
    when (route.source) {
        PreparationSource.SAVED -> {
            val model = detailsModel(entry)
            val state by model.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(entry, model) { model.open(DetailsSource.Saved(route.recipeId)) }
            when (val load = state.load) {
                is LoadState.Content -> ActivePreparation(entry, load.value.recipe, preparationModel(entry), close, fromConstructor = false)
                LoadState.Loading ->
                    PreparationStatus(close) { ContentState(ContentStatus.Loading, stringResource(R.string.recipe_details_loading)) }
                LoadState.Empty ->
                    PreparationStatus(close) { ContentState(ContentStatus.Empty, stringResource(R.string.recipe_details_missing)) }
                is LoadState.Error ->
                    PreparationStatus(close) { RecipeLoadError(load.cause, R.string.recipe_details_error, model::retryRead) }
            }
        }
        PreparationSource.CONSTRUCTOR, PreparationSource.EXTERNAL -> {
            val recipe = remember(entry) { sessions.find(route.recipeId)?.recipe }
            if (recipe != null) {
                ActivePreparation(entry, recipe, preparationModel(entry), close, fromConstructor)
            } else if (fromConstructor) {
                val graphEntry = remember(entry) { nav.getBackStackEntry<ConstructorGraph>() }
                val model = constructorModel(graphEntry)
                LaunchedEffect(entry, model) {
                    entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        model.showExpiredSession()
                        close()
                    }
                }
            } else {
                PreparationStatus(close) {
                    ContentState(ContentStatus.Empty, stringResource(R.string.recipe_session_expired), Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun ActivePreparation(
    entry: NavBackStackEntry,
    recipe: CocktailRecipe,
    model: PreparationViewModel,
    close: () -> Unit,
    fromConstructor: Boolean,
) {
    val shake by model.shake.collectAsStateWithLifecycle()
    LaunchedEffect(entry, model, recipe) {
        model.open(recipe)
        entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.observeWhileResumed() }
    }
    PreparationScreen(recipe, close, fromConstructor, shake, model::startShake, model::shakeOnScreen, model::skipShake)
}

@Composable
private fun PreparationStatus(
    close: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(Layout.space24),
            verticalArrangement = Arrangement.spacedBy(Layout.space16),
        ) {
            CocktailButton(stringResource(R.string.recipe_back), close, kind = ButtonKind.Outline)
            content()
        }
    }
}
