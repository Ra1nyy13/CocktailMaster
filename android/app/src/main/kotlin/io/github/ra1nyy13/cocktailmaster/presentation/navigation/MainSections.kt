package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CatalogActions
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CatalogScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorCallbacks
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.GenerationState
import io.github.ra1nyy13.cocktailmaster.presentation.favorites.FavoritesScreen
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first

internal const val MAIN_SECTION_KEY = "main-section"
internal const val MAIN_SECTION_REQUEST_KEY = "main-section-request"
internal const val MAIN_PAGER_TAG = "main-pager"
private const val SECTION_SLIDE_MS = 240
private const val PREPARE_PAGE_DELAY_MS = 170L

/** Хранит положение основных страниц в Pager, а выбор сохраняет в корневой записи NavController. */
@Composable
internal fun MainSections(
    entry: NavBackStackEntry,
    nav: NavHostController,
    constructor: ConstructorViewModel,
    library: LibraryModels,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    selectSection: (MainDestination) -> Unit,
) {
    val sections = MainDestination.entries
    val requested by entry.savedStateHandle.getStateFlow<Int?>(MAIN_SECTION_REQUEST_KEY, null).collectAsState()
    val pager = rememberPagerState(initialPage = entry.savedStateHandle[MAIN_SECTION_KEY] ?: 0) { sections.size }
    val lifecycle by entry.lifecycle.currentStateFlow.collectAsState()
    val resumed = lifecycle == Lifecycle.State.RESUMED
    val state by constructor.uiState.collectAsStateWithLifecycle()
    val activeSection = sections[pager.settledPage]
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var preparedPages by remember { mutableIntStateOf(0) }

    LaunchedEffect(resumed, pager) {
        if (!resumed) return@LaunchedEffect
        while (preparedPages < sections.lastIndex) {
            delay(PREPARE_PAGE_DELAY_MS)
            snapshotFlow { !pager.isScrollInProgress }.first { it }
            withFrameNanos { }
            preparedPages++
        }
    }

    LaunchedEffect(requested, resumed, state.generationLocked) {
        val target = requested ?: return@LaunchedEffect
        if (!resumed || state.generationLocked) return@LaunchedEffect
        try {
            pager.animateScrollToPage(target, animationSpec = tween(SECTION_SLIDE_MS))
        } finally {
            if (entry.savedStateHandle.get<Int>(MAIN_SECTION_REQUEST_KEY) == target) {
                entry.savedStateHandle[MAIN_SECTION_REQUEST_KEY] = null
            }
        }
    }

    LaunchedEffect(pager, entry) {
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            entry.savedStateHandle[MAIN_SECTION_KEY] = page
        }
    }

    BackHandler(resumed && (state.generationLocked || activeSection != MainDestination.Constructor)) {
        if (state.generationLocked) constructor.cancelGeneration() else selectSection(MainDestination.Constructor)
    }
    val ready = state.generation as? GenerationState.Ready
    LaunchedEffect(ready, resumed, activeSection) {
        if (ready != null && resumed && activeSection == MainDestination.Constructor && nav.currentBackStackEntry == entry) {
            nav.navigate(PreparationGraph(ready.recipeId)) { launchSingleTop = true }
            constructor.recipeOpened(ready.recipeId)
        }
    }

    PrimarySection(activeSection, settings, appearance, selectSection, showNavigation = !state.generationLocked) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize().testTag(MAIN_PAGER_TAG),
            beyondViewportPageCount = preparedPages,
            userScrollEnabled = resumed && !state.generationLocked && !imeVisible,
            key = { sections[it].name },
        ) { index ->
            val section = sections[index]
            val active = resumed && requested == null && !pager.isScrollInProgress && index == pager.settledPage
            val semantics =
                if (section == activeSection) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }
            Box(Modifier.fillMaxSize().testTag("tab-${section.name}").then(semantics)) {
                when (section) {
                    MainDestination.Constructor -> {
                        val openPicker = { nav.openFrom(entry, IngredientPickerRoute) }
                        ConstructorScreen(
                            state,
                            ConstructorCallbacks(
                                openPicker = openPicker,
                                remove = constructor::removeIngredient,
                                clear = constructor::clearSelection,
                                generate = constructor::generate,
                                retryGeneration = constructor::retryGeneration,
                                cancel = constructor::cancelGeneration,
                                refreshIngredients = {
                                    constructor.reloadCatalog()
                                    openPicker()
                                },
                            ),
                            connectivity = constructor.connectivityStatus.collectAsStateWithLifecycle().value,
                        )
                    }

                    MainDestination.Catalog -> CatalogPage(entry, nav, library, active)
                    MainDestination.Favorites -> FavoritesPage(entry, nav, library, active)
                }
            }
        }
    }
}

@Composable
private fun CatalogPage(
    entry: NavBackStackEntry,
    nav: NavHostController,
    library: LibraryModels,
    active: Boolean,
) {
    val model = library.catalog(entry)
    val state by model.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(model, active) {
        if (active) model.open()
    }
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
        ) { id -> if (active) nav.openFrom(entry, ExternalRecipeRoute(id)) },
        connectivity = model.connectivityStatus.collectAsStateWithLifecycle().value,
        canLoadImages = active,
    )
}

@Composable
private fun FavoritesPage(
    entry: NavBackStackEntry,
    nav: NavHostController,
    library: LibraryModels,
    active: Boolean,
) {
    val model = library.favorites(entry)
    val state by model.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(model, active) {
        if (active) model.open()
    }
    FavoritesScreen(
        state,
        model::retry,
        { if (active) nav.openFrom(entry, CreateRecipeRoute) },
    ) { id -> if (active) nav.openFrom(entry, SavedRecipeRoute(id)) }
}
