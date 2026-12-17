package io.github.ra1nyy13.cocktailmaster.presentation.recipe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.AddToFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.DeleteRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.FindSavedExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.PresentationPolicy
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal sealed interface DetailsSource {
    data class External(
        val id: String,
    ) : DetailsSource

    data class Saved(
        val id: String,
    ) : DetailsSource
}

internal sealed interface RecipeDetails {
    val recipe: CocktailRecipe

    data class External(
        val original: ImportedRecipe,
    ) : RecipeDetails {
        override val recipe get() = original.recipe
    }

    // Снимок результата без повторной загрузки из каталога.
    data class Temporary(
        override val recipe: CocktailRecipe,
        val canEdit: Boolean = false,
    ) : RecipeDetails

    data class Saved(
        override val recipe: CocktailRecipe,
    ) : RecipeDetails
}

internal sealed interface LocalCopy {
    data object Checking : LocalCopy

    data object Missing : LocalCopy

    data object Exists : LocalCopy

    data class Failed(
        val cause: DomainError,
    ) : LocalCopy
}

internal data class RecipeDetailsUiState(
    val load: LoadState<RecipeDetails> = LoadState.Loading,
    val localCopy: LocalCopy = LocalCopy.Checking,
    val writing: Boolean = false,
    val confirmDelete: Boolean = false,
    val deleted: Boolean = false,
    val operationError: DomainError? = null,
    val savedNotice: Boolean = false,
)

// Открывает рецепт из указанного источника и выполняет явные локальные операции.
@HiltViewModel
internal class RecipeDetailsViewModel
    @Inject
    constructor(
        private val getExternal: GetExternalRecipeUseCase,
        private val getSaved: GetSavedRecipeUseCase,
        private val findCopy: FindSavedExternalRecipeUseCase,
        private val add: AddToFavoritesUseCase,
        private val delete: DeleteRecipeUseCase,
        private val presentation: PresentationPolicy = PresentationPolicy(false),
    ) : ViewModel() {
        private val state = MutableStateFlow(RecipeDetailsUiState())
        val uiState = state.asStateFlow()
        private var source: DetailsSource? = null
        private var loadJob: Job? = null
        private var lookupJob: Job? = null

        // Загружает один снимок для данного маршрута. Рекомпозиция не повторяет загрузку.
        fun open(source: DetailsSource) {
            if (this.source != null) return
            this.source = source
            retryRead()
        }

        // Принимает актуальный локальный снимок, уже прочитанный графом подготовки.
        fun showSavedSnapshot(recipe: CocktailRecipe) {
            if (state.value.writing || state.value.deleted) return
            source = DetailsSource.Saved(recipe.id)
            state.update { it.copy(load = LoadState.Content(RecipeDetails.Saved(recipe))) }
        }

        // Повторяет чтение того же рецепта после ошибки или отсутствия данных.
        fun retryRead() {
            val request = source ?: return
            if (state.value.load is LoadState.Content) return
            read(request)
        }

        // Актуализирует локальные подробности при возврате из редактора.
        fun refreshSavedRecipe() {
            val request = source as? DetailsSource.Saved ?: return
            read(request)
        }

        private fun read(request: DetailsSource) {
            if (loadJob?.isActive == true) return
            state.update { it.copy(load = LoadState.Loading, operationError = null) }
            loadJob =
                viewModelScope.launch {
                    val content =
                        when (request) {
                            is DetailsSource.External ->
                                getExternal(
                                    request.id,
                                    presentation.alcoholFilter,
                                ).toDetails { RecipeDetails.External(it) }
                            is DetailsSource.Saved -> getSaved(request.id).toDetails { RecipeDetails.Saved(it) }
                        }
                    state.update { it.copy(load = content) }
                    refreshLocalCopy()
                }
        }

        // Проверяет связь с текущей локальной копией без повторного сетевого запроса.
        fun refreshLocalCopy() {
            val original = details() as? RecipeDetails.External ?: return
            if (state.value.writing || lookupJob?.isActive == true) return
            val id = checkNotNull(original.recipe.sourceRecipeId)
            state.update { it.copy(localCopy = LocalCopy.Checking) }
            lookupJob =
                viewModelScope.launch {
                    val status =
                        when (val result = findCopy(id)) {
                            is DomainResult.Success -> if (result.data == null) LocalCopy.Missing else LocalCopy.Exists
                            is DomainResult.Failure -> LocalCopy.Failed(result.error)
                        }
                    state.update { it.copy(localCopy = status) }
                }
        }

        // Сохраняет оригинал и подготавливает одно уведомление только после создания записи.
        fun save() {
            val original = (details() as? RecipeDetails.External)?.original ?: return
            val current = state.value
            if (current.writing || current.localCopy != LocalCopy.Missing) return
            state.update { it.copy(writing = true, operationError = null) }
            viewModelScope.launch {
                when (val result = add(original)) {
                    is DomainResult.Success ->
                        state.update {
                            it.copy(
                                writing = false,
                                localCopy = LocalCopy.Exists,
                                savedNotice = it.savedNotice || result.data is CreateRecipeResult.Created,
                            )
                        }
                    is DomainResult.Failure -> state.update { it.copy(writing = false, operationError = result.error) }
                }
            }
        }

        // Запрашивает подтверждение локального удаления.
        fun requestDelete() {
            if (details() is RecipeDetails.Saved && !state.value.writing && !state.value.deleted) {
                state.update { it.copy(confirmDelete = true) }
            }
        }

        // Закрывает подтверждение без изменения данных.
        fun cancelDelete() {
            state.update { it.copy(confirmDelete = false) }
        }

        // Удаляет локальный рецепт из коллекции после подтверждения.
        fun deleteConfirmed() {
            val recipe = (details() as? RecipeDetails.Saved)?.recipe ?: return
            val current = state.value
            if (!current.confirmDelete || current.writing || current.deleted) return
            state.update { it.copy(writing = true, confirmDelete = false, operationError = null) }
            viewModelScope.launch {
                when (val result = delete(recipe.id)) {
                    is DomainResult.Success -> state.update { it.copy(writing = false, deleted = true) }
                    is DomainResult.Failure -> state.update { it.copy(writing = false, operationError = result.error) }
                }
            }
        }

        // Подтверждает доставку уведомления после его первой отрисовки на активном маршруте.
        fun acknowledgeSavedNotice(): Boolean {
            if (!state.value.savedNotice) return false
            state.update { it.copy(savedNotice = false) }
            return true
        }

        private fun details(): RecipeDetails? = (state.value.load as? LoadState.Content)?.value
    }

private fun <T> DomainResult<T>.toDetails(convert: (T) -> RecipeDetails): LoadState<RecipeDetails> =
    when (this) {
        is DomainResult.Success -> LoadState.Content(convert(data))
        is DomainResult.Failure -> if (error == DomainError.NotFound) LoadState.Empty else LoadState.Error(error)
    }
