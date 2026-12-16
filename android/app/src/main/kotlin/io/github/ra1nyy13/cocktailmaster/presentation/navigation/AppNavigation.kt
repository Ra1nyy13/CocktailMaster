package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.createGraph
import androidx.navigation.toRoute
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CatalogActions
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CatalogScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorCallbacks
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.GenerationState
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientPickerScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.PickerCallbacks
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorMode
import io.github.ra1nyy13.cocktailmaster.presentation.favorites.FavoritesScreen
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.DetailsSource
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.RecipeEditorNotices
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.SavedRecipeSnackbar
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout
import kotlinx.serialization.Serializable

@Serializable
internal data object ConstructorGraph

@Serializable
internal data object ConstructorRoute

@Serializable
internal data object IngredientPickerRoute

@Serializable
internal data object CatalogRoute

@Serializable
internal data object FavoritesRoute

@Serializable
internal data class ExternalRecipeRoute(
    val sourceRecipeId: String,
)

@Serializable
internal data class SavedRecipeRoute(
    val recipeId: String,
)

/** Собирает разделы, подробности, редактор и общий маршрут приготовления. */
@Composable
internal fun AppNavigation(
    sessions: RecipeSessionStore,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    editorNotices: RecipeEditorNotices,
    navController: NavHostController = rememberNavController(),
    constructorModel: @Composable (NavBackStackEntry) -> ConstructorViewModel = { hiltViewModel(it) },
    libraryModels: LibraryModels = LibraryModels(),
) {
    val navigateSection = remember(navController) { navController::selectSection }
    val currentSettings = rememberUpdatedState(settings)
    val currentAppearance = rememberUpdatedState(appearance)
    val modelForEntry = rememberUpdatedState(constructorModel)
    val library = rememberUpdatedState(libraryModels)
    val currentEntry by navController.currentBackStackEntryAsState()
    val constructorLocked = remember { mutableStateOf(false) }
    val graph =
        remember(navController, sessions) {
            navController.createGraph(startDestination = ConstructorGraph) {
                navigation<ConstructorGraph>(startDestination = ConstructorRoute) {
                    composable<ConstructorRoute> { entry ->
                        val model = modelForEntry.value(remember(entry) { navController.getBackStackEntry<ConstructorGraph>() })
                        val state by model.uiState.collectAsStateWithLifecycle()
                        SideEffect {
                            if (navController.currentBackStackEntry == entry) constructorLocked.value = state.generationLocked
                        }
                        BackHandler(
                            state.generationLocked && navController.currentBackStackEntry == entry,
                            model::cancelGeneration,
                        )
                        LaunchedEffect(entry, model) {
                            entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                model.uiState.collect { current ->
                                    val ready = current.generation as? GenerationState.Ready ?: return@collect
                                    if (navController.currentBackStackEntry == entry) {
                                        navController.navigate(PreparationGraph(ready.recipeId)) { launchSingleTop = true }
                                        model.recipeOpened(ready.recipeId)
                                    }
                                }
                            }
                        }
                        val openPicker: () -> Unit = {
                            if (navController.currentBackStackEntry == entry) {
                                navController.navigate(IngredientPickerRoute) { launchSingleTop = true }
                            }
                        }
                        PrimarySection(
                            MainDestination.Constructor,
                            currentSettings.value,
                            currentAppearance.value,
                            navigateSection,
                            !state.generationLocked,
                            chrome = SectionChrome.Reserved,
                        ) {
                            ConstructorScreen(
                                state,
                                ConstructorCallbacks(
                                    openPicker = openPicker,
                                    remove = model::removeIngredient,
                                    clear = model::clearSelection,
                                    generate = model::generate,
                                    retryGeneration = model::retryGeneration,
                                    cancel = model::cancelGeneration,
                                    refreshIngredients = {
                                        model.reloadCatalog()
                                        openPicker()
                                    },
                                ),
                                connectivity = model.connectivityStatus.collectAsStateWithLifecycle().value,
                            )
                        }
                    }
                    composable<IngredientPickerRoute> { entry ->
                        val model = modelForEntry.value(remember(entry) { navController.getBackStackEntry<ConstructorGraph>() })
                        val state by model.uiState.collectAsStateWithLifecycle()
                        LaunchedEffect(model) { model.openPicker() }
                        val close = {
                            if (navController.currentBackStackEntry == entry) {
                                model.cancelCatalog()
                                navController.popBackStack()
                            }
                            Unit
                        }
                        BackHandler(navController.currentBackStackEntry == entry) { close() }
                        IngredientPickerScreen(
                            state,
                            PickerCallbacks(
                                search = model::search,
                                filter = model::selectCategory,
                                toggle = model::toggleIngredient,
                                reload = model::reloadCatalog,
                                cancel = model::cancelCatalog,
                                close = close,
                            ),
                            connectivity = model.connectivityStatus.collectAsStateWithLifecycle().value,
                        )
                    }
                }
                composable<CatalogRoute> { entry ->
                    val model = library.value.catalog(entry)
                    val state by model.uiState.collectAsStateWithLifecycle()
                    PrimarySection(
                        MainDestination.Catalog,
                        currentSettings.value,
                        currentAppearance.value,
                        navigateSection,
                        chrome = SectionChrome.Reserved,
                    ) {
                        CatalogScreen(
                            state,
                            CatalogActions(
                                model::editQuery,
                                model::selectMode,
                                model::submit,
                                model::cancel,
                                model::retry,
                                model::showFeatured,
                                model::selectAlcohol,
                            ) { id -> navController.openFrom(entry, ExternalRecipeRoute(id)) },
                            connectivity = model.connectivityStatus.collectAsStateWithLifecycle().value,
                        )
                    }
                }
                composable<FavoritesRoute> { entry ->
                    val model = library.value.favorites(entry)
                    val state by model.uiState.collectAsStateWithLifecycle()
                    PrimarySection(
                        MainDestination.Favorites,
                        currentSettings.value,
                        currentAppearance.value,
                        navigateSection,
                        chrome = SectionChrome.Reserved,
                    ) {
                        FavoritesScreen(
                            state,
                            model::retry,
                            { navController.openFrom(entry, CreateRecipeRoute) },
                        ) { id -> navController.openFrom(entry, SavedRecipeRoute(id)) }
                    }
                }
                composable<ExternalRecipeRoute> { entry ->
                    RecipeDetailsDestination(
                        entry,
                        DetailsSource.External(entry.toRoute<ExternalRecipeRoute>().sourceRecipeId),
                        library.value.details(entry),
                        sessions,
                        navController,
                        currentSettings.value,
                        currentAppearance.value,
                        navigateSection,
                    )
                }
                composable<SavedRecipeRoute> { entry ->
                    RecipeDetailsDestination(
                        entry,
                        DetailsSource.Saved(entry.toRoute<SavedRecipeRoute>().recipeId),
                        library.value.details(entry),
                        sessions,
                        navController,
                        currentSettings.value,
                        currentAppearance.value,
                        navigateSection,
                    )
                }
                composable<CreateRecipeRoute> { entry ->
                    RecipeEditorDestination(
                        entry,
                        RecipeEditorMode.Create,
                        library.value.editor(entry),
                        navController,
                        currentSettings.value,
                        currentAppearance.value,
                        navigateSection,
                    )
                }
                composable<EditRecipeRoute> { entry ->
                    RecipeEditorDestination(
                        entry,
                        RecipeEditorMode.EditSaved(entry.toRoute<EditRecipeRoute>().recipeId),
                        library.value.editor(entry),
                        navController,
                        currentSettings.value,
                        currentAppearance.value,
                        navigateSection,
                    )
                }
                navigation<PreparationGraph>(startDestination = PreparationRoute) {
                    composable<PreparationRoute> { entry ->
                        PreparationDestination(entry, navController, modelForEntry.value, library.value)
                    }
                    composable<ResultRoute> { entry ->
                        ResultDestination(
                            entry,
                            navController,
                            library.value,
                            currentSettings.value,
                            currentAppearance.value,
                            navigateSection,
                        )
                    }
                    composable<PreparedDetailsRoute> { entry ->
                        PreparedDetailsDestination(
                            entry,
                            navController,
                            library.value,
                            currentSettings.value,
                            currentAppearance.value,
                            navigateSection,
                        )
                    }
                    composable<EditGeneratedRoute> { entry ->
                        GeneratedEditorDestination(
                            entry,
                            navController,
                            library.value,
                            currentSettings.value,
                            currentAppearance.value,
                            navigateSection,
                        )
                    }
                    composable<EditPreparedSavedRoute> { entry ->
                        val owner = remember(entry) { navController.getBackStackEntry<PreparationGraph>() }
                        val route = remember(owner) { owner.toRoute<PreparationGraph>() }
                        val session = library.value.session(owner)
                        LaunchedEffect(session, route) { session.open(route) }
                        RecipeEditorDestination(
                            entry,
                            RecipeEditorMode.EditSaved(route.recipeId),
                            library.value.editor(entry),
                            navController,
                            currentSettings.value,
                            currentAppearance.value,
                            { section ->
                                navController.popBackStack<PreparationGraph>(inclusive = true)
                                navigateSection(section)
                            },
                            activeSection = route.source.section,
                        )
                    }
                }
            }
        }
    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController,
            graph,
            Modifier.fillMaxSize().clipToBounds(),
            enterTransition = { routeSlide(pop = false).enter() },
            exitTransition = { routeSlide(pop = false).exit() },
            popEnterTransition = { routeSlide(pop = true).enter() },
            popExitTransition = { routeSlide(pop = true).exit() },
        )
        currentEntry?.destination?.mainSection()?.let { active ->
            PrimarySection(
                active,
                settings,
                appearance,
                navigateSection,
                showNavigation = active != MainDestination.Constructor || !constructorLocked.value,
                chrome = SectionChrome.Overlay,
            ) {}
        }
        EditorSaveFeedback(navController, editorNotices, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun EditorSaveFeedback(
    navController: NavHostController,
    notices: RecipeEditorNotices,
    modifier: Modifier,
) {
    val current by navController.currentBackStackEntryAsState()
    val entry = current ?: return
    val lifecycle by entry.lifecycle.currentStateFlow.collectAsState()
    val pending by notices.pending.collectAsStateWithLifecycle()
    SavedRecipeSnackbar(
        pending = pending > 0,
        canDraw = {
            navController.currentBackStackEntry == entry && lifecycle == Lifecycle.State.RESUMED &&
                entry.lifecycle.currentState == Lifecycle.State.RESUMED
        },
        onDrawn = notices::acknowledgeDrawn,
        modifier =
            modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(start = Layout.space24, top = Layout.space64, end = Layout.space24)
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
    )
}

internal fun NavHostController.selectSection(section: MainDestination) {
    val current = currentDestination ?: return
    val active =
        when (section) {
            MainDestination.Constructor -> current.hasRoute<ConstructorRoute>()
            MainDestination.Catalog -> current.hasRoute<CatalogRoute>()
            MainDestination.Favorites -> current.hasRoute<FavoritesRoute>()
        }
    if (active) return
    val destination =
        when (section) {
            MainDestination.Constructor -> ConstructorRoute
            MainDestination.Catalog -> CatalogRoute
            MainDestination.Favorites -> FavoritesRoute
        }
    val detailInSameSection =
        section == MainDestination.Catalog && current.hasRoute<ExternalRecipeRoute>() ||
            section == MainDestination.Favorites && current.hasRoute<SavedRecipeRoute>()
    if (detailInSameSection && popBackStack(destination, inclusive = false)) return
    navigate(destination) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

internal fun NavHostController.openFrom(
    entry: NavBackStackEntry,
    route: Any,
) {
    if (currentBackStackEntry == entry) navigate(route) { launchSingleTop = true }
}
