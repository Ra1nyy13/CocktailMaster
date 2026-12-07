package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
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
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorCallbacks
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.GenerationState
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientPickerScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.PickerCallbacks
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.PreparationScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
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
internal data class PreparationRoute(
    val recipeId: String,
)

/** Собирает основной граф и полноэкранные этапы конструктора. */
@Composable
internal fun AppNavigation(
    sessions: RecipeSessionStore,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    navController: NavHostController = rememberNavController(),
    constructorModel: @Composable (NavBackStackEntry) -> ConstructorViewModel = { hiltViewModel(it) },
) {
    val navigateSection = remember(navController) { navController::selectSection }
    val currentSettings = rememberUpdatedState(settings)
    val currentAppearance = rememberUpdatedState(appearance)
    val modelForEntry = rememberUpdatedState(constructorModel)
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
                    composable<PreparationRoute> { entry ->
                        val id = entry.toRoute<PreparationRoute>().recipeId
                        val recipe = remember(id) { sessions.find(id)?.recipe }
                        val model = modelForEntry.value(remember(entry) { navController.getBackStackEntry<ConstructorGraph>() })
                        val close: () -> Unit = {
                            if (navController.currentBackStackEntry == entry) {
                                sessions.finish(id)
                                navController.popBackStack()
                            }
                        }
                        if (recipe == null) {
                            LaunchedEffect(entry) {
                                entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                    model.showExpiredSession()
                                    close()
                                }
                            }
                        } else {
                            BackHandler(onBack = close)
                            PreparationScreen(recipe, close)
                        }
                    }
                }
                composable<CatalogRoute> {
                    PrimarySection(MainDestination.Catalog, currentSettings.value, currentAppearance.value, navigateSection) {
                        SectionPlaceholder(MainDestination.Catalog)
                    }
                }
                composable<FavoritesRoute> {
                    PrimarySection(MainDestination.Favorites, currentSettings.value, currentAppearance.value, navigateSection) {
                        SectionPlaceholder(MainDestination.Favorites)
                    }
                }
            }
        }
    NavHost(navController, graph)
}

private fun NavHostController.selectSection(section: MainDestination) {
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
    navigate(destination) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
