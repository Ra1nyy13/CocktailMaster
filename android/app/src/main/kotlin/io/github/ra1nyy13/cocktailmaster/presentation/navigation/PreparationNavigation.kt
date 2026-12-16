package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.Keep
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationScreen
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.IngredientVisualRegistry
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeLoadError
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Указывает, из какого раздела был запущен сценарий. */
@Keep
@Serializable
internal enum class PreparationSource { CONSTRUCTOR, EXTERNAL, SAVED }

/** Идентифицирует сессию приготовления, состоящую из связанных экранов. */
@Serializable
internal data class PreparationGraph(
    val recipeId: String,
    val source: PreparationSource = PreparationSource.CONSTRUCTOR,
)

/** Открывает последовательность приготовления в текущей сессии. */
@Serializable
internal data object PreparationRoute

/** Показывает результат текущей сессии. */
@Serializable
internal data object ResultRoute

/** Ведёт последовательность в RESUMED и открывает результат после последнего шага. */
@Composable
internal fun PreparationDestination(
    entry: NavBackStackEntry,
    nav: NavHostController,
    constructorModel: @Composable (NavBackStackEntry) -> ConstructorViewModel,
    library: LibraryModels,
) {
    val owner = remember(entry) { nav.getBackStackEntry<PreparationGraph>() }
    val route = remember(owner) { owner.toRoute<PreparationGraph>() }
    val session = library.session(owner)
    val model = library.preparation(owner)
    val load by session.load.collectAsStateWithLifecycle()
    val playback by model.uiState.collectAsStateWithLifecycle()
    val fromConstructor = route.source == PreparationSource.CONSTRUCTOR
    val constructor =
        if (fromConstructor) {
            constructorModel(remember(owner) { nav.getBackStackEntry<ConstructorGraph>() })
        } else {
            null
        }
    val close: () -> Unit = { nav.closePreparation(entry) }
    BackHandler(onBack = close)
    LaunchedEffect(entry, session, model) {
        session.open(route)
        entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            session.load.collectLatest { current ->
                when {
                    current is LoadState.Content -> {
                        model.open(current.value)
                        coroutineScope {
                            launch { model.observeWhileResumed() }
                            model.uiState.collect { state ->
                                if (state?.finished == true && nav.currentBackStackEntry == entry) {
                                    nav.openFrom(entry, ResultRoute)
                                }
                            }
                        }
                    }
                    current == LoadState.Empty && route.source != PreparationSource.SAVED && nav.currentBackStackEntry == entry -> {
                        constructor?.showExpiredSession()
                        close()
                    }
                }
            }
        }
    }
    when (val current = load) {
        is LoadState.Content -> {
            val keys = session.visualKeys(route.recipeId)
            val registry = remember(keys) { IngredientVisualRegistry(keys) }
            PreparationScreen(playback, model, close, fromConstructor, registry)
        }
        else -> PreparationLoadStatus(current, close, session::refresh)
    }
}

/** Завершает граф целиком, не сохраняя его в стеке раздела. */
internal fun NavHostController.closePreparation(entry: NavBackStackEntry): Boolean =
    currentBackStackEntry == entry && popBackStack<PreparationGraph>(inclusive = true)

/** Показывает состояние загрузки локального снимка или потерянной сессии. */
@Composable
internal fun PreparationLoadStatus(
    load: LoadState<*>,
    close: () -> Unit,
    retry: () -> Unit,
) {
    PreparationStatus(close) { PreparationLoadContent(load, retry) }
}

/** Показывает состояние снимка внутри экрана с собственным возвратом. */
@Composable
internal fun PreparationLoadContent(
    load: LoadState<*>,
    retry: () -> Unit,
) {
    when (load) {
        LoadState.Loading ->
            ContentState(ContentStatus.Loading, stringResource(R.string.recipe_details_loading), Modifier.fillMaxWidth())
        LoadState.Empty ->
            ContentState(ContentStatus.Empty, stringResource(R.string.recipe_details_missing), Modifier.fillMaxWidth())
        is LoadState.Error -> RecipeLoadError(load.cause, R.string.recipe_details_error, retry, load.retry)
        is LoadState.Content -> Unit
    }
}

/** Показывает доступный возврат рядом с состоянием подготовки. */
@Composable
internal fun PreparationStatus(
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
            CocktailButton(stringResource(R.string.recipe_back), close, kind = ButtonKind.Text)
            content()
        }
    }
}
