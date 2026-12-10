package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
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

/** Определяет источник данных на общем маршруте приготовления. */
@Keep
@Serializable
internal enum class PreparationSource { CONSTRUCTOR, EXTERNAL, SAVED }

@Serializable
internal data class PreparationRoute(
    val recipeId: String,
    val source: PreparationSource = PreparationSource.CONSTRUCTOR,
)

/** Собирает разделы, подробности, редактор и общий маршрут приготовления. */
@Composable
internal fun AppNavigation(
    sessions: RecipeSessionStore,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    navController: NavHostController = rememberNavController(),
    constructorModel: @Composable (NavBackStackEntry) -> ConstructorViewModel = { hiltViewModel(it) },
    libraryModels: LibraryModels = LibraryModels(),
) {
    val navigateSection = remember(navController) { navController::selectSection }
    val currentSettings = rememberUpdatedState(settings)
    val currentAppearance = rememberUpdatedState(appearance)
    val modelForEntry = rememberUpdatedState(constructorModel)
    val library = rememberUpdatedState(libraryModels)
    val graph =
        remember(navController, sessions) {
            navController.createGraph(startDestination = ConstructorGraph) {
                navigation<ConstructorGraph>(startDestination = ConstructorRoute) {
                    composable<ConstructorRoute> { entry ->
                        val model = modelForEntry.value(remember(entry) { navController.getBackStackEntry<ConstructorGraph>() })
                        val state by model.uiState.collectAsStateWithLifecycle()
                        BackHandler(state.generationLocked, model::cancelGeneration)
                        LaunchedEffect(entry, model) {
                            entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                model.uiState.collect { current ->
                                    val ready = current.generation as? GenerationState.Ready ?: return@collect
                                    if (navController.currentBackStackEntry == entry) {
                                        navController.navigate(PreparationRoute(ready.recipeId)) { launchSingleTop = true }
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
                        ) {
                            ConstructorScreen(
                                state,
                                ConstructorCallbacks(
                                    openPicker = openPicker,
                                    remove = model::removeIngredient,
                                    clear = model::clearSelection,
                                    generate = model::generate,
                                    cancel = model::cancelGeneration,
                                    refreshIngredients = {
                                        model.reloadCatalog()
                                        openPicker()
                                    },
                                ),
                            )
                        }
                    }
                    composable<IngredientPickerRoute> { entry ->
                        val model = modelForEntry.value(remember(entry) { navController.getBackStackEntry<ConstructorGraph>() })
                        val state by model.uiState.collectAsStateWithLifecycle()
                        LaunchedEffect(model) { model.openPicker() }
                        IngredientPickerScreen(
                            state,
                            PickerCallbacks(
                                search = model::search,
                                filter = model::selectCategory,
                                toggle = model::toggleIngredient,
                                reload = model::reloadCatalog,
                                close = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                            ),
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
                        sectionTitle = R.string.catalog,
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
                            ) { id -> navController.openFrom(entry, ExternalRecipeRoute(id)) },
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
                        sectionTitle = R.string.favorites,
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
                composable<PreparationRoute> { entry ->
                    PreparationDestination(entry, navController, sessions, modelForEntry.value, library.value.details)
                }
            }
        }
    NavHost(navController, graph)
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
