package io.github.ra1nyy13.cocktailmaster.presentation.library

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ElapsedClock
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.LibraryModels

internal fun LibraryFixture.routeModels(
    sessions: RecipeSessionStore,
    clock: ElapsedClock? = null,
) = LibraryModels(
    catalog = { fixtureModel(it, { catalogModel(open = false) }) },
    favorites = { fixtureModel(it, { favoritesModel(open = false) }) },
    details = { fixtureModel(it, ::detailsModel) },
    editor = { entry -> fixtureModel(entry) { editorModel(sessions) } },
    preparation = { entry -> fixtureModel(entry) { preparationModel(clock) } },
    session = { entry -> fixtureModel(entry) { sessionModel(sessions) } },
    result = { entry -> fixtureModel(entry) { resultModel(sessions) } },
)

@Composable
internal inline fun <reified T : ViewModel> fixtureModel(
    entry: NavBackStackEntry,
    crossinline create: () -> T,
): T =
    viewModel<T>(
        viewModelStoreOwner = entry,
        factory =
            object : ViewModelProvider.Factory {
                override fun <V : ViewModel> create(modelClass: Class<V>): V = checkNotNull(modelClass.cast(create()))
            },
    )
