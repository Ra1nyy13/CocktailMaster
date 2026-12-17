package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GenerateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GetIngredientsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import io.github.ra1nyy13.cocktailmaster.presentation.PresentationPolicy
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.visualAssetKeys
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ServerWait
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.UnknownConnectivity
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.reportServerWait
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.screenStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal fun interface ElapsedClock {
    fun millis(): Long
}

@Module
@InstallIn(ViewModelComponent::class)
internal object ConstructorClockModule {
    @Provides
    fun clock(): ElapsedClock = ElapsedClock(SystemClock::elapsedRealtime)
}

// Ведет единое состояние стойки и выбора в пределах графа конструктора.
@HiltViewModel
internal class ConstructorViewModel
    @Inject
    constructor(
        private val getIngredients: GetIngredientsUseCase,
        private val generateRecipe: GenerateRecipeUseCase,
        private val sessions: RecipeSessionStore,
        private val clock: ElapsedClock,
        connectivity: ConnectivityObserver = UnknownConnectivity,
        private val presentation: PresentationPolicy = PresentationPolicy(false),
    ) : ViewModel() {
        private val state = MutableStateFlow(ConstructorUiState())
        val uiState = state.asStateFlow()
        val connectivityStatus by lazy { connectivity.screenStatus(viewModelScope) }
        private var catalogJob: Job? = null
        private var generationJob: Job? = null
        private var cooldownJob: Job? = null
        private var retryDeadline = 0L

        // Загружает справочник при первом входе в экран выбора.
        fun openPicker() {
            if (state.value.catalog == IngredientCatalogState.NotLoaded) reloadCatalog()
        }

        // По явному запросу заново читает справочник, сохраняя текущий выбор.
        fun reloadCatalog() {
            val current = state.value
            if (catalogJob?.isActive == true || current.generationLocked) return
            if (((current.catalog as? IngredientCatalogState.Error)?.retry?.remainingSeconds() ?: 0) > 0) return
            state.update { it.copy(catalog = IngredientCatalogState.Loading, catalogWait = ServerWait.Initial) }
            catalogJob =
                viewModelScope.launch {
                    val result =
                        reportServerWait(
                            { wait -> state.update { it.copy(catalogWait = wait) } },
                            { getIngredients() },
                        )
                    ensureActive()
                    val catalog =
                        when (result) {
                            is DomainResult.Success -> {
                                val items =
                                    presentation.filterIngredients(result.data).filter { it.identity != null }.distinctBy { it.identity }
                                if (items.isEmpty()) IngredientCatalogState.Empty else IngredientCatalogState.Content(items)
                            }
                            is DomainResult.Failure -> IngredientCatalogState.Error(result.error)
                        }
                    state.update { current ->
                        if (catalog is IngredientCatalogState.Error) return@update current.copy(catalog = catalog)
                        val available = (catalog as? IngredientCatalogState.Content)?.ingredients.orEmpty()
                        val availableIds = available.mapNotNull { it.identity }.toSet()
                        val category = current.categoryCode?.takeIf { code -> available.any { it.category.code == code } }
                        current.copy(
                            catalog = catalog,
                            loadedIngredients = available,
                            categoryCode = category,
                            unavailableIngredientIds = current.selected.mapNotNull { it.identity }.toSet() - availableIds,
                        )
                    }
                }
        }

        // Отменяет чтение справочника и оставляет последний загруженный список.
        fun cancelCatalog() {
            if (state.value.catalog != IngredientCatalogState.Loading) return
            catalogJob?.cancel()
            state.update {
                it.copy(catalog = IngredientCatalogState.Cancelled, catalogWait = ServerWait.Initial)
            }
        }

        // Меняет строку локального поиска.
        fun search(query: String) = state.update { it.copy(query = query) }

        // Выбирает категорию справочника по коду.
        fun selectCategory(code: String?) = state.update { it.copy(categoryCode = code) }

        // Переключает ингредиент с учетом UUID и лимита стойки.
        fun toggleIngredient(ingredient: CatalogIngredient) {
            val current = state.value
            val key = ingredient.identity ?: return
            if (!presentation.allowsIngredient(key)) return
            if (current.isSelected(ingredient)) {
                removeIngredient(ingredient.id)
            } else if (!current.atLimit && key !in current.unavailableIngredientIds) {
                val item = current.catalogItems.firstOrNull { it.identity == key }
                if (item != null) editSelection(current.selected + item)
            }
        }

        // Убирает один ингредиент по внутреннему идентификатору.
        fun removeIngredient(id: String) {
            val key = InternalId.canonical(id) ?: return
            editSelection(state.value.selected.filterNot { it.identity == key })
        }

        // По явной команде очищает стойку.
        fun clearSelection() = editSelection(emptyList())

        private fun editSelection(selected: List<CatalogIngredient>) {
            val current = state.value
            if (current.generationLocked || current.selected == selected) return
            val failure = current.generation as? GenerationState.Failed
            val generation = failure?.takeIf { remainingSeconds() > 0 } ?: GenerationState.Idle
            if (generation == GenerationState.Idle) cooldownJob?.cancel()
            state.update { it.copy(selected = selected, generation = generation, sessionExpired = false) }
        }

        // Запускает генерацию по снимку выбора после проверки локальной доступности.
        fun generate() {
            val current = state.value
            if (!current.canGenerate || remainingSeconds() > 0) return
            val ids = current.selected.map { it.id }
            if (!ids.all(presentation::allowsIngredient)) return
            cooldownJob?.cancel()
            val availableCatalog = current.catalogItems
            val visualKeys = (current.selected + availableCatalog).visualAssetKeys()
            state.update {
                it.copy(
                    generation = GenerationState.Running,
                    sessionExpired = false,
                    generationWait = ServerWait.Initial,
                    generationIds = ids,
                )
            }
            generationJob =
                viewModelScope.launch {
                    val result =
                        reportServerWait(
                            { wait -> state.update { it.copy(generationWait = wait) } },
                            { generateRecipe(ids) },
                        )
                    ensureActive()
                    when (result) {
                        is DomainResult.Success -> {
                            val recipeId = sessions.save(result.data, visualKeys)
                            state.update { it.copy(generation = GenerationState.Ready(recipeId)) }
                        }
                        is DomainResult.Failure -> publishFailure(result.error, ids)
                    }
                }
        }

        // Повторяет прежнюю генерацию только при неизменном наборе ингредиентов.
        fun retryGeneration() {
            if (state.value.generation is GenerationState.Failed && state.value.canRetryGeneration) generate()
        }

        // Отменяет запрос или еще не открытый переход, сохраняя состав стойки.
        fun cancelGeneration() {
            when (val generation = state.value.generation) {
                GenerationState.Running -> generationJob?.cancel()
                is GenerationState.Ready -> sessions.finish(generation.recipeId)
                else -> return
            }
            state.update { it.copy(generation = GenerationState.Idle) }
        }

        // Подтверждает переход после того, как рецепт открыт на новом маршруте.
        fun recipeOpened(id: String) {
            if (state.value.generation == GenerationState.Ready(id)) {
                state.update { it.copy(generation = GenerationState.Idle) }
            }
        }

        // Сообщает о восстановленном маршруте, для которого сессия уже недоступна.
        fun showExpiredSession() {
            state.update { it.copy(sessionExpired = true) }
        }

        private fun publishFailure(
            error: DomainError,
            requestedIds: List<String>,
        ) {
            val retry =
                when (error) {
                    is DomainError.RateLimited -> error.retryAfterSeconds ?: 0L
                    is DomainError.ServiceUnavailableWithRetry -> error.retryAfterSeconds
                    else -> 0L
                }
            val now = clock.millis()
            retryDeadline = now + retry.coerceIn(0, (Long.MAX_VALUE - now) / 1000) * 1000
            val requestedKeys = requestedIds.map(InternalId::canonical)
            val unavailable =
                (error as? DomainError.Validation)
                    ?.issues
                    .orEmpty()
                    .filterIsInstance<InputValidationError.UnknownSelectedIngredient>()
                    .mapNotNull { issue ->
                        val key = issue.ingredientId?.let(InternalId::canonical) ?: issue.index?.let(requestedKeys::getOrNull)
                        key?.takeIf { it in requestedKeys }
                    }
            state.update {
                it.copy(
                    generation = GenerationState.Failed(error, remainingSeconds()),
                    unavailableIngredientIds = it.unavailableIngredientIds + unavailable,
                )
            }
            cooldownJob?.cancel()
            if (remainingSeconds() > 0) {
                cooldownJob =
                    viewModelScope.launch {
                        while (remainingSeconds() > 0) {
                            delay((retryDeadline - clock.millis()).coerceIn(1, 1000))
                            state.update { it.copy(generation = GenerationState.Failed(error, remainingSeconds())) }
                        }
                    }
            }
        }

        private fun remainingSeconds(): Long {
            val millis = (retryDeadline - clock.millis()).coerceAtLeast(0)
            return (millis / 1000) + if (millis % 1000 == 0L) 0 else 1
        }
    }
