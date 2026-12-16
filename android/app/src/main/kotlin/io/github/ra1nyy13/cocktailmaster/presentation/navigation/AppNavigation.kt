package io.github.ra1nyy13.cocktailmaster.presentation.navigation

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.createGraph
import androidx.navigation.toRoute
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientPickerScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.PickerCallbacks
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorMode
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.DetailsSource
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.RecipeEditorNotices
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.SavedRecipeSnackbar
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout
import kotlinx.serialization.Serializable

/** Корневой маршрут трёх основных разделов. */
@Serializable
internal data object MainRoute

@Serializable
internal data object IngredientPickerRoute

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
    val screens = remember(navController, sessions) { NavigationScreens() }
    val graph =
        remember(navController, sessions) {
            with(screens) {
                navController.createGraph(startDestination = MainRoute) {
                    screen<MainRoute> { entry ->
                        MainSections(
                            entry,
                            navController,
                            modelForEntry.value(entry),
                            library.value,
                            currentSettings.value,
                            currentAppearance.value,
                            navigateSection,
                        )
                    }
                    screen<IngredientPickerRoute> { entry ->
                        val model = modelForEntry.value(remember(entry) { navController.getBackStackEntry<MainRoute>() })
                        val state by model.uiState.collectAsStateWithLifecycle()
                        LaunchedEffect(entry, model) {
                            entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.openPicker() }
                        }
                        val close = {
                            if (navController.currentBackStackEntry == entry) {
                                model.cancelCatalog()
                                navController.popBackStack()
                            }
                            Unit
                        }
                        ChildRouteExit(entry, onExit = close)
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
                    screen<ExternalRecipeRoute> { entry ->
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
                    screen<SavedRecipeRoute> { entry ->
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
                    screen<CreateRecipeRoute> { entry ->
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
                    screen<EditRecipeRoute> { entry ->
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
                    screen<EditorIngredientRoute> { entry ->
                        val editor = remember(entry) { checkNotNull(navController.previousBackStackEntry) }
                        EditorIngredientDestination(
                            entry,
                            entry.toRoute<EditorIngredientRoute>(),
                            library.value.editor(editor),
                            navController,
                        )
                    }
                    navigation<PreparationGraph>(startDestination = PreparationRoute) {
                        screen<PreparationRoute> { entry ->
                            PreparationDestination(entry, navController, modelForEntry.value, library.value)
                        }
                        screen<ResultRoute> { entry ->
                            ResultDestination(
                                entry,
                                navController,
                                library.value,
                                currentSettings.value,
                                currentAppearance.value,
                                navigateSection,
                            )
                        }
                        screen<PreparedDetailsRoute> { entry ->
                            PreparedDetailsDestination(
                                entry,
                                navController,
                                library.value,
                                currentSettings.value,
                                currentAppearance.value,
                                navigateSection,
                            )
                        }
                        screen<EditGeneratedRoute> { entry ->
                            GeneratedEditorDestination(
                                entry,
                                navController,
                                library.value,
                                currentSettings.value,
                                currentAppearance.value,
                                navigateSection,
                            )
                        }
                        screen<EditPreparedSavedRoute> { entry ->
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
        }
    Box(Modifier.fillMaxSize()) {
        InteractiveNavHost(navController, graph, screens)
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

/** Возвращает к основной странице и передаёт Pager выбранный раздел. */
internal fun NavHostController.selectSection(section: MainDestination) {
    val root = getBackStackEntry<MainRoute>()
    root.savedStateHandle[MAIN_SECTION_REQUEST_KEY] = section.ordinal
    if (currentBackStackEntry != root) popBackStack<MainRoute>(inclusive = false)
}

/** Возвращает выбранный основной раздел, когда открыт корневой маршрут. */
internal fun NavHostController.currentMainSection(): MainDestination? =
    currentBackStackEntry
        ?.takeIf { it.destination.hasRoute<MainRoute>() }
        ?.let { MainDestination.entries[it.savedStateHandle[MAIN_SECTION_KEY] ?: 0] }

internal fun NavHostController.openFrom(
    entry: NavBackStackEntry,
    route: Any,
) {
    if (currentBackStackEntry == entry && entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
        navigate(route) { launchSingleTop = true }
    }
}
