package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.AddToFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.FindSavedExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.RecipeEditorNotices
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Состояние явной записи на экране результата. */
internal sealed interface ResultSaveState {
    data object NotSaved : ResultSaveState

    data object Saving : ResultSaveState

    data object Saved : ResultSaveState

    data class Error(
        val cause: DomainError,
    ) : ResultSaveState
}

/** Сохраняет результат через общие операции избранного и сообщает о фактической записи. */
@HiltViewModel
internal class ResultViewModel
    @Inject
    constructor(
        private val sessions: RecipeSessionStore,
        private val add: AddToFavoritesUseCase,
        private val findExternal: FindSavedExternalRecipeUseCase,
        private val notices: RecipeEditorNotices,
    ) : ViewModel() {
        private val state = MutableStateFlow<ResultSaveState>(ResultSaveState.NotSaved)
        val saveState = state.asStateFlow()
        private var lookup: Job? = null

        /** Обновляет состояние сохранения по локальному снимку или внешнему ID. */
        fun show(recipe: CocktailRecipe) {
            if (state.value == ResultSaveState.Saving) return
            if (recipe.savedAt != null) {
                state.value = ResultSaveState.Saved
                return
            }
            val externalId = recipe.sourceRecipeId ?: return
            lookup?.cancel()
            lookup =
                viewModelScope.launch {
                    when (val copy = findExternal(externalId)) {
                        is DomainResult.Success -> {
                            if (copy.data != null) {
                                state.value = ResultSaveState.Saved
                            } else if (state.value !is ResultSaveState.Error) {
                                state.value = ResultSaveState.NotSaved
                            }
                        }
                        is DomainResult.Failure -> state.value = ResultSaveState.Error(copy.error)
                    }
                }
        }

        /** Атомарно добавляет оригинал в избранное и сообщает о завершении локальной операции. */
        fun save(
            recipeId: String,
            onSaved: () -> Unit,
        ) {
            if (state.value == ResultSaveState.Saving || state.value == ResultSaveState.Saved) return
            val original = sessions.find(recipeId) ?: return
            lookup?.cancel()
            state.value = ResultSaveState.Saving
            viewModelScope.launch {
                when (val result = add(original)) {
                    is DomainResult.Success -> {
                        val recipe =
                            when (val saved = result.data) {
                                is CreateRecipeResult.Created -> saved.recipe
                                is CreateRecipeResult.AlreadyExists -> saved.recipe
                            }
                        if (original.recipe.source == RecipeSource.GEMINI) sessions.useSaved(recipe)
                        if (result.data is CreateRecipeResult.Created) notices.enqueue()
                        state.value = ResultSaveState.Saved
                        onSaved()
                    }
                    is DomainResult.Failure -> state.value = ResultSaveState.Error(result.error)
                }
            }
        }
    }
