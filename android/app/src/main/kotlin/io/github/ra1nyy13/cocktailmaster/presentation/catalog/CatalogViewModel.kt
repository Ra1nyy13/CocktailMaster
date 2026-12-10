package io.github.ra1nyy13.cocktailmaster.presentation.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.SearchMode
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetFeaturedCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.SearchCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal sealed interface CatalogRequest {
    data object Featured : CatalogRequest

    data class Search(
        val query: String,
        val mode: SearchMode,
    ) : CatalogRequest
}

internal data class CatalogUiState(
    val query: String = "",
    val mode: SearchMode = SearchMode.NAME,
    val request: CatalogRequest = CatalogRequest.Featured,
    // Отмена сохраняет параметры запроса для явного повтора.
    val results: LoadState<List<CocktailPreview>>? = LoadState.Loading,
)

/** Хранит черновик поиска отдельно от параметров активного запроса и его результата. */
@HiltViewModel
internal class CatalogViewModel
    @Inject
    constructor(
        private val featured: GetFeaturedCocktailsUseCase,
        private val search: SearchCocktailsUseCase,
    ) : ViewModel() {
        private val state = MutableStateFlow(CatalogUiState())
        val uiState = state.asStateFlow()
        private var job: Job? = null

        init {
            load(CatalogRequest.Featured)
        }

        /** Редактирует запрос без обращения к сети. */
        fun editQuery(query: String) = state.update { it.copy(query = query) }

        /** Меняет режим следующего поиска. */
        fun selectMode(mode: SearchMode) = state.update { it.copy(mode = mode) }

        /** Отправляет снимок непустого запроса, отменяя устаревшую загрузку. */
        fun submit() {
            val draft = state.value
            val query = draft.query.trim()
            if (query.isNotEmpty()) load(CatalogRequest.Search(query, draft.mode))
        }

        /** Повторяет отправленный запрос даже после изменения поля или режима. */
        fun retry() = load(state.value.request)

        /** Возвращает исходную подборку по явной команде. */
        fun showFeatured() {
            editQuery("")
            load(CatalogRequest.Featured)
        }

        /** Отменяет текущий запрос, сохраняя возможность повтора. */
        fun cancel() {
            if (state.value.results != LoadState.Loading) return
            job?.cancel()
            state.update { it.copy(results = null) }
        }

        private fun load(request: CatalogRequest) {
            if (job?.isActive == true && state.value.request == request && state.value.results == LoadState.Loading) return
            job?.cancel()
            state.update { it.copy(request = request, results = LoadState.Loading) }
            job =
                viewModelScope.launch {
                    val result =
                        when (request) {
                            CatalogRequest.Featured -> featured()
                            is CatalogRequest.Search -> search(request.query, request.mode)
                        }
                    ensureActive()
                    val results =
                        when (result) {
                            is DomainResult.Success -> {
                                val unique = result.data.distinctBy { it.id }
                                val items = if (request == CatalogRequest.Featured) unique.take(12) else unique
                                if (items.isEmpty()) LoadState.Empty else LoadState.Content(items)
                            }
                            is DomainResult.Failure -> LoadState.Error(result.error)
                        }
                    state.update { it.copy(results = results) }
                }
        }
    }
