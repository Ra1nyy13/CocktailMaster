package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorMode
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ResultSaveState
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ResultScreen
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetails
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsActions
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsScreen
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Показывает подробности из снимка текущей сессии. */
@Serializable
internal data object PreparedDetailsRoute

/** Редактирует сохранённую версию, оставаясь внутри графа. */
@Serializable
internal data object EditPreparedSavedRoute

/** Открывает форму несохранённого оригинала Gemini. */
@Serializable
internal data object EditGeneratedRoute

/** Показывает результат и сохраняет оригинал в той же сессии. */
@Composable
internal fun ResultDestination(
    entry: NavBackStackEntry,
    nav: NavHostController,
    library: LibraryModels,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    selectSection: (MainDestination) -> Unit,
) {
    val owner = remember(entry) { nav.getBackStackEntry<PreparationGraph>() }
    val route = remember(owner) { owner.toRoute<PreparationGraph>() }
    val session = library.session(owner)
    val playback = library.preparation(owner)
    val model = library.result(owner)
    val load by session.load.collectAsStateWithLifecycle()
    val save by model.saveState.collectAsStateWithLifecycle()
    val close: () -> Unit = {
        if (model.saveState.value != ResultSaveState.Saving) nav.closePreparation(entry)
    }
    BackHandler(onBack = close)
    LaunchedEffect(entry, session, model) {
        session.open(route)
        entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            session.refresh()
            session.load.collect {
                when {
                    it is LoadState.Content -> model.show(it.value)
                    it == LoadState.Empty && route.source != PreparationSource.SAVED -> close()
                }
            }
        }
    }
    PrimarySection(
        route.source.section,
        settings,
        appearance,
        { section ->
            if (model.saveState.value != ResultSaveState.Saving && nav.closePreparation(entry)) selectSection(section)
        },
        onBack = close,
    ) {
        when (val current = load) {
            is LoadState.Content ->
                ResultScreen(
                    current.value,
                    if (current.value.savedAt != null) ResultSaveState.Saved else save,
                    save = { model.save(route.recipeId, session::refresh) },
                    repeat = { nav.repeatPreparation(entry, playback, current.value) },
                    details = { nav.openFrom(entry, PreparedDetailsRoute) },
                )
            else -> PreparationLoadContent(current, session::refresh)
        }
    }
}

/** Использует общий экран подробностей для актуального снимка из текущей сессии. */
@Composable
internal fun PreparedDetailsDestination(
    entry: NavBackStackEntry,
    nav: NavHostController,
    library: LibraryModels,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    selectSection: (MainDestination) -> Unit,
) {
    val owner = remember(entry) { nav.getBackStackEntry<PreparationGraph>() }
    val route = remember(owner) { owner.toRoute<PreparationGraph>() }
    val session = library.session(owner)
    val playback = library.preparation(owner)
    val model = library.details(entry)
    val load by session.load.collectAsStateWithLifecycle()
    val detailState by model.uiState.collectAsStateWithLifecycle()
    val close: () -> Unit = {
        if (nav.currentBackStackEntry == entry && !model.uiState.value.writing) nav.popBackStack()
    }
    BackHandler(onBack = close)
    LaunchedEffect(entry, session, model) {
        session.open(route)
        entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            session.refresh()
            launch {
                session.load.collect { current ->
                    val recipe = (current as? LoadState.Content)?.value
                    if (recipe?.savedAt != null) model.showSavedSnapshot(recipe)
                    if (current == LoadState.Empty && route.source != PreparationSource.SAVED) nav.closePreparation(entry)
                }
            }
            model.uiState.collect { state ->
                if (state.deleted && nav.currentBackStackEntry == entry && !nav.popBackStack<FavoritesRoute>(inclusive = false)) {
                    if (nav.closePreparation(entry)) selectSection(MainDestination.Favorites)
                }
            }
        }
    }
    PrimarySection(
        route.source.section,
        settings,
        appearance,
        { section -> if (!model.uiState.value.writing && nav.closePreparation(entry)) selectSection(section) },
        onBack = close,
    ) {
        val content =
            when (val current = load) {
                is LoadState.Content -> {
                    val recipe = current.value
                    val details =
                        if (recipe.savedAt != null) {
                            RecipeDetails.Saved(recipe)
                        } else {
                            RecipeDetails.Temporary(recipe, canEdit = recipe.source == RecipeSource.GEMINI)
                        }
                    LoadState.Content(details)
                }
                LoadState.Empty -> LoadState.Empty
                LoadState.Loading -> LoadState.Loading
                is LoadState.Error -> current
            }
        RecipeDetailsScreen(
            detailState.copy(load = content),
            RecipeDetailsActions(
                retryRead = session::refresh,
                retryLocalCopy = {},
                save = {},
                delete = model::requestDelete,
                confirmDelete = model::deleteConfirmed,
                cancelDelete = model::cancelDelete,
                edit = {
                    if (!model.uiState.value.writing) {
                        when ((content as? LoadState.Content)?.value) {
                            is RecipeDetails.Saved -> nav.openFrom(entry, EditPreparedSavedRoute)
                            is RecipeDetails.Temporary -> nav.openFrom(entry, EditGeneratedRoute)
                            else -> Unit
                        }
                    }
                },
                prepare = { if (!model.uiState.value.writing) nav.repeatPreparation(entry, playback, it.recipe) },
            ),
        )
    }
}

/** Загружает оригинал или восстановленную локальную запись перед открытием формы Gemini. */
@Composable
internal fun GeneratedEditorDestination(
    entry: NavBackStackEntry,
    nav: NavHostController,
    library: LibraryModels,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    selectSection: (MainDestination) -> Unit,
) {
    val owner = remember(entry) { nav.getBackStackEntry<PreparationGraph>() }
    val route = remember(owner) { owner.toRoute<PreparationGraph>() }
    val session = library.session(owner)
    val load by session.load.collectAsStateWithLifecycle()
    LaunchedEffect(session, route) { session.open(route) }
    when (val current = load) {
        is LoadState.Content -> {
            val mode =
                if (current.value.savedAt ==
                    null
                ) {
                    RecipeEditorMode.EditGenerated(route.recipeId)
                } else {
                    RecipeEditorMode.EditSaved(route.recipeId)
                }
            RecipeEditorDestination(
                entry,
                mode,
                library.editor(entry),
                nav,
                settings,
                appearance,
                { section ->
                    nav.popBackStack<PreparationGraph>(inclusive = true)
                    selectSection(section)
                },
                activeSection = route.source.section,
            )
        }
        else -> {
            val close: () -> Unit = { nav.closePreparation(entry) }
            BackHandler(onBack = close)
            LaunchedEffect(entry, current) {
                if (current == LoadState.Empty) entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { close() }
            }
            PreparationLoadStatus(current, close, session::refresh)
        }
    }
}

/** Возвращает исходный раздел для вложенных экранов сценария. */
internal val PreparationSource.section: MainDestination
    get() =
        when (this) {
            PreparationSource.CONSTRUCTOR -> MainDestination.Constructor
            PreparationSource.EXTERNAL -> MainDestination.Catalog
            PreparationSource.SAVED -> MainDestination.Favorites
        }

private fun NavHostController.repeatPreparation(
    entry: NavBackStackEntry,
    playback: PreparationViewModel,
    recipe: CocktailRecipe,
) {
    if (currentBackStackEntry != entry) return
    playback.restart(recipe)
    popBackStack<PreparationRoute>(inclusive = false)
}
