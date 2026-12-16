package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparationGraph
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparationSource
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Загружает и освобождает снимок в пределах графа приготовления. */
@HiltViewModel
internal class PreparationSessionViewModel
    @Inject
    constructor(
        private val sessions: RecipeSessionStore,
        private val getSaved: GetSavedRecipeUseCase,
    ) : ViewModel() {
        private val state = MutableStateFlow<LoadState<CocktailRecipe>>(LoadState.Loading)
        val load = state.asStateFlow()
        private var request: PreparationGraph? = null
        private var read: Job? = null
        private var owner: Any? = null

        /** Открывает сессию один раз, в том числе при восстановлении маршрута из сохранённых аргументов. */
        fun open(route: PreparationGraph) {
            if (request != null) return
            request = route
            owner = sessions.acquire(route.recipeId)
            refresh()
        }

        /** Возвращает метаданные внешнего вида, закреплённые за текущим UUID. */
        fun visualKeys(recipeId: String): Map<String, String> = sessions.visualKeys(recipeId)

        /** Обновляет локальный снимок и сохраняет оригинал внешнего рецепта. */
        fun refresh() {
            val route = request ?: return
            if (read?.isActive == true) return
            val original = sessions.find(route.recipeId)
            val snapshot = sessions.current(route.recipeId)
            if (route.source == PreparationSource.EXTERNAL) {
                state.value = original?.recipe?.let { LoadState.Content(it) } ?: LoadState.Empty
                return
            }
            if (route.source == PreparationSource.CONSTRUCTOR && snapshot != null && snapshot.savedAt == null) {
                state.value = LoadState.Content(snapshot)
                return
            }

            state.value = LoadState.Loading
            read =
                viewModelScope.launch {
                    state.value =
                        when (val result = getSaved(route.recipeId)) {
                            is DomainResult.Success -> {
                                val recipe = result.data
                                if (route.source == PreparationSource.CONSTRUCTOR && recipe.source != RecipeSource.GEMINI) {
                                    LoadState.Empty
                                } else {
                                    sessions.useSaved(recipe)
                                    LoadState.Content(recipe)
                                }
                            }
                            is DomainResult.Failure -> {
                                if (result.error == DomainError.NotFound) LoadState.Empty else LoadState.Error(result.error)
                            }
                        }
                }
        }

        /** Освобождает оригинал и снимок при удалении графа из стека. */
        override fun onCleared() {
            val route = request ?: return
            owner?.let { sessions.release(route.recipeId, it) }
        }
    }
