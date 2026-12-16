package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.RetryWindow
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ServerWait

internal sealed interface IngredientCatalogState {
    data object NotLoaded : IngredientCatalogState

    data object Loading : IngredientCatalogState

    data object Cancelled : IngredientCatalogState

    data class Content(
        val ingredients: List<CatalogIngredient>,
    ) : IngredientCatalogState

    data object Empty : IngredientCatalogState

    data class Error(
        val cause: DomainError,
        val retry: RetryWindow? = RetryWindow.from(cause),
    ) : IngredientCatalogState
}

internal sealed interface GenerationState {
    data object Idle : GenerationState

    data object Running : GenerationState

    data class Failed(
        val cause: DomainError,
        val retrySeconds: Long = 0,
    ) : GenerationState

    data class Ready(
        val recipeId: String,
    ) : GenerationState
}

internal data class ConstructorUiState(
    val selected: List<CatalogIngredient> = emptyList(),
    val catalog: IngredientCatalogState = IngredientCatalogState.NotLoaded,
    val query: String = "",
    val categoryCode: String? = null,
    val generation: GenerationState = GenerationState.Idle,
    val sessionExpired: Boolean = false,
    val unavailableIngredientIds: Set<String> = emptySet(),
    val catalogWait: ServerWait = ServerWait.Initial,
    val generationWait: ServerWait = ServerWait.Initial,
    val loadedIngredients: List<CatalogIngredient> = emptyList(),
    val generationIds: List<String>? = null,
) {
    val catalogItems get() = (catalog as? IngredientCatalogState.Content)?.ingredients ?: loadedIngredients
    val categories get() = catalogItems.map { it.category }.distinctBy { it.code }
    val filteredIngredients
        get() =
            catalogItems.filter {
                it.identity !in unavailableIngredientIds &&
                    (categoryCode == null || it.category.code == categoryCode) && it.name.contains(query.trim(), ignoreCase = true)
            }
    val unavailableSelection get() = selected.filter { it.identity in unavailableIngredientIds }
    val generationLocked get() = generation is GenerationState.Running || generation is GenerationState.Ready
    val atLimit get() = selected.size >= MAX_INGREDIENTS
    val canGenerate
        get() =
            selected.size in MIN_INGREDIENTS..MAX_INGREDIENTS &&
                !generationLocked && unavailableSelection.isEmpty() && ((generation as? GenerationState.Failed)?.retrySeconds ?: 0L) == 0L

    val canRetryGeneration get() = generationIds == selected.map { it.id }

    fun isSelected(ingredient: CatalogIngredient): Boolean = selected.any { it.identity == ingredient.identity }
}

internal val CatalogIngredient.identity get() = InternalId.canonical(id)

internal const val MIN_INGREDIENTS = 2
internal const val MAX_INGREDIENTS = 8
