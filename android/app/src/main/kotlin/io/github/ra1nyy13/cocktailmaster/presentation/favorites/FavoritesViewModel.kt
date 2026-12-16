package io.github.ra1nyy13.cocktailmaster.presentation.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.ObserveFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Отображает только снимки локальной коллекции и восстанавливает подписку после ошибки. */
@HiltViewModel
internal class FavoritesViewModel
    @Inject
    constructor(
        private val observe: ObserveFavoritesUseCase,
    ) : ViewModel() {
        private val state = MutableStateFlow<LoadState<List<CocktailRecipe>>>(LoadState.Loading)
        val uiState = state.asStateFlow()
        private var job: Job? = null

        /** Подписывается при первом показе вкладки и сохраняет локальную выдачу. */
        fun open() {
            if (job == null) subscribe()
        }

        /** Заново подписывается на локальный поток после ошибки. */
        fun retry() {
            if (state.value is LoadState.Error) subscribe()
        }

        private fun subscribe() {
            job?.cancel()
            state.value = LoadState.Loading
            job =
                viewModelScope.launch {
                    observe().collect { result ->
                        state.value =
                            when (result) {
                                is DomainResult.Success ->
                                    if (result.data.isEmpty()) LoadState.Empty else LoadState.Content(result.data)
                                is DomainResult.Failure -> LoadState.Error(result.error)
                            }
                    }
                }
        }
    }
