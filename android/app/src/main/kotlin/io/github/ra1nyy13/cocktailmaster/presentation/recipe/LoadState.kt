package io.github.ra1nyy13.cocktailmaster.presentation.recipe

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.RetryWindow

internal sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>

    data object Empty : LoadState<Nothing>

    data class Content<T>(
        val value: T,
    ) : LoadState<T>

    data class Error(
        val cause: DomainError,
        val retry: RetryWindow? = RetryWindow.from(cause),
    ) : LoadState<Nothing>
}
