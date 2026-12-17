package io.github.ra1nyy13.cocktailmaster.presentation.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholType
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.SearchMode
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetFeaturedCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.SearchCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.PresentationPolicy
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.UnknownConnectivity
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.screenStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// Параметры запроса, у которого можно повторить именно исходную операцию.
internal sealed interface CatalogRequest {
    data class Featured(
        val filter: AlcoholFilter = AlcoholFilter.ALL,
    ) : CatalogRequest

    data class Search(
        val query: String,
        val mode: SearchMode,
    ) : CatalogRequest
}

// Черновик поиска, фильтр, активная операция и последний отображенный результат.
internal data class CatalogUiState(
    val query: String = "",
    val mode: SearchMode = SearchMode.NAME,
    val alcohol: AlcoholFilter = AlcoholFilter.ALL,
    val request: CatalogRequest = CatalogRequest.Featured(),
    val results: LoadState<List<CocktailPreview>>? = LoadState.Loading,
    val previousResults: List<CocktailPreview> = emptyList(),
    val previousResultsFromIngredientSearch: Boolean = false,
    val presentationMode: Boolean = false,
) {
    // Учитывает черновик, источник текущей подборки и сохраненные на экране карточки.
    val alcoholFiltersEnabled: Boolean
        get() = !presentationMode && mode == SearchMode.NAME && !request.isIngredientSearch && !previousResultsFromIngredientSearch
}

private val CatalogRequest.isIngredientSearch: Boolean
    get() = this is CatalogRequest.Search && mode == SearchMode.INGREDIENT

// Сохраняет параметры запроса, применяет фильтр имени к уже полученным карточкам.
@HiltViewModel
internal class CatalogViewModel
    @Inject
    constructor(
        private val featured: GetFeaturedCocktailsUseCase,
        private val search: SearchCocktailsUseCase,
        connectivity: ConnectivityObserver = UnknownConnectivity,
        private val presentation: PresentationPolicy = PresentationPolicy(false),
    ) : ViewModel() {
        private val state =
            MutableStateFlow(
                CatalogUiState(
                    alcohol = presentation.alcoholFilter,
                    request = CatalogRequest.Featured(presentation.alcoholFilter),
                    presentationMode = presentation.enabled,
                ),
            )
        val uiState = state.asStateFlow()
        val connectivityStatus by lazy { connectivity.screenStatus(viewModelScope) }
        private var job: Job? = null
        private var nameResults = emptyList<CocktailPreview>()

        private var opened = false

        // Запускает начальную подборку после первого показа вкладки.
        fun open() {
            if (opened) return
            opened = true
            load(CatalogRequest.Featured(presentation.alcoholFilter))
        }

        // Редактирует запрос без обращения к сети.
        fun editQuery(query: String) = state.update { it.copy(query = query) }

        // Сбрасывает фильтр при переходе к поиску по ингредиенту.
        fun selectMode(mode: SearchMode) {
            val current = state.value
            if (mode == current.mode || presentation.enabled) return
            state.update { it.copy(mode = mode) }
            if (mode == SearchMode.INGREDIENT) applyAlcohol(AlcoholFilter.ALL)
        }

        // Меняет подборку через API, а выдачу по названию фильтрует локально.
        fun selectAlcohol(filter: AlcoholFilter) {
            if (!state.value.alcoholFiltersEnabled) return
            applyAlcohol(filter)
        }

        private fun applyAlcohol(filter: AlcoholFilter) {
            val current = state.value
            if (current.alcohol == filter) return
            state.update { it.copy(alcohol = filter) }
            when (val request = current.request) {
                is CatalogRequest.Featured -> load(CatalogRequest.Featured(filter))
                is CatalogRequest.Search -> {
                    if (request.mode == SearchMode.NAME && (current.results is LoadState.Content || current.results == LoadState.Empty)) {
                        state.update { it.copy(results = nameResults.filterByAlcohol(filter).asLoadState()) }
                    }
                }
            }
        }

        // Отправляет снимок непустого запроса, отменяя устаревшую загрузку.
        fun submit() {
            val draft = state.value
            val query = draft.query.trim()
            if (query.isNotEmpty()) load(CatalogRequest.Search(query, draft.mode))
        }

        // Повторяет отправленный запрос даже после изменения поля или режима.
        fun retry() = load(state.value.request)

        // Возвращает исходную подборку по явной команде.
        fun showFeatured() {
            state.update { it.copy(query = "", mode = SearchMode.NAME) }
            load(CatalogRequest.Featured(state.value.alcohol))
        }

        // Отменяет текущий запрос, сохраняя параметры и предыдущую выдачу.
        fun cancel() {
            if (state.value.results != LoadState.Loading) return
            job?.cancel()
            state.update { it.copy(results = null) }
        }

        private fun load(request: CatalogRequest) {
            if (presentation.enabled && request.isIngredientSearch) return
            val current = state.value
            if (request == current.request && job?.isActive == true) return
            if (((current.results as? LoadState.Error)?.retry?.remainingSeconds() ?: 0L) > 0) {
                state.update { it.copy(request = request) }
                return
            }
            job?.cancel()
            state.update {
                it.copy(
                    request = request,
                    results = LoadState.Loading,
                    previousResults = (it.results as? LoadState.Content)?.value ?: it.previousResults,
                    previousResultsFromIngredientSearch =
                        if (it.results is LoadState.Content) it.request.isIngredientSearch else it.previousResultsFromIngredientSearch,
                )
            }
            job =
                viewModelScope.launch {
                    val result =
                        when (request) {
                            is CatalogRequest.Featured -> featured(request.filter)
                            is CatalogRequest.Search -> search(request.query, request.mode)
                        }
                    ensureActive()
                    when (result) {
                        is DomainResult.Success -> {
                            val items = if (presentation.enabled) result.data.filterByAlcohol(presentation.alcoholFilter) else result.data
                            publish(request, items.distinctBy { it.id })
                        }
                        is DomainResult.Failure -> state.update { it.copy(results = LoadState.Error(result.error)) }
                    }
                }
        }

        private fun publish(
            request: CatalogRequest,
            items: List<CocktailPreview>,
        ) {
            val visible =
                when (request) {
                    is CatalogRequest.Featured -> items.take(12)
                    is CatalogRequest.Search ->
                        if (request.mode == SearchMode.NAME) {
                            nameResults = items
                            items.filterByAlcohol(state.value.alcohol)
                        } else {
                            items
                        }
                }
            state.update {
                it.copy(results = visible.asLoadState(), previousResults = emptyList(), previousResultsFromIngredientSearch = false)
            }
        }
    }

private fun List<CocktailPreview>.filterByAlcohol(filter: AlcoholFilter): List<CocktailPreview> =
    when (filter) {
        AlcoholFilter.ALL -> this
        AlcoholFilter.ALCOHOLIC -> filter { it.alcoholType == AlcoholType.ALCOHOLIC }
        AlcoholFilter.NON_ALCOHOLIC -> filter { it.alcoholType == AlcoholType.NON_ALCOHOLIC }
    }

private fun List<CocktailPreview>.asLoadState(): LoadState<List<CocktailPreview>> =
    if (isEmpty()) LoadState.Empty else LoadState.Content(this)
