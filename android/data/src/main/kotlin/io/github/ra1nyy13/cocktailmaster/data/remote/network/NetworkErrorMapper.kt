package io.github.ra1nyy13.cocktailmaster.data.remote.network

import io.github.ra1nyy13.cocktailmaster.data.installation.InstallationIdWriteException
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.BackendErrorDto
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.ErrorResponseDto
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

internal class NetworkErrorMapper(
    private val json: Json = networkJson,
) {
    fun http(
        status: Int,
        body: ResponseBody?,
        retryAfter: String? = null,
        backend: Boolean = false,
        selectedIds: List<String> = emptyList(),
    ): DomainError {
        val error = body?.use { if (backend) decodeError(it) else null }
        val retrySeconds =
            retryAfter
                ?.trim()
                ?.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }
                ?.toLongOrNull()
                ?.takeIf { it > 0 }
        return when (status) {
            400 ->
                if (error?.code == "INVALID_REQUEST") {
                    DomainError.Validation(listOf(InputValidationError.InvalidServerRequest))
                } else {
                    DomainError.Unexpected
                }
            404 -> DomainError.NotFound
            408, 504 -> DomainError.Timeout
            422 -> selectionError(error, selectedIds)
            429 -> DomainError.RateLimited(retrySeconds)
            502 -> if (error?.code == "INVALID_GENERATION_RESULT") DomainError.InvalidResponse else DomainError.ServiceUnavailable
            503 -> if (retrySeconds != null) DomainError.ServiceUnavailableWithRetry(retrySeconds) else DomainError.ServiceUnavailable
            in 500..599 -> DomainError.ServiceUnavailable
            else -> DomainError.Unexpected
        }
    }

    fun transport(error: IOException): DomainError =
        when (error) {
            is InstallationIdWriteException -> DomainError.Storage
            is UnknownHostException, is ConnectException, is NoRouteToHostException -> DomainError.NetworkUnavailable
            is SocketTimeoutException -> DomainError.Timeout
            is InterruptedIOException -> if (error.message == "timeout") DomainError.Timeout else DomainError.Unexpected
            else -> DomainError.Unexpected
        }

    private fun decodeError(body: ResponseBody): BackendErrorDto? =
        try {
            json.decodeFromString<ErrorResponseDto>(body.string()).error
        } catch (_: SerializationException) {
            null
        } catch (_: IOException) {
            null
        }

    private fun selectionError(
        error: BackendErrorDto?,
        selectedIds: List<String>,
    ): DomainError.Validation {
        val unknown =
            if (error?.code == "INVALID_INGREDIENT_SELECTION") {
                error.details.filter { it.reason == "UNKNOWN_INGREDIENT" }
            } else {
                emptyList()
            }
        val issues =
            unknown
                .mapNotNull { detail ->
                    val field = detail.field
                    if (field == null) {
                        InputValidationError.UnknownSelectedIngredient()
                    } else {
                        val index =
                            ingredientField
                                .matchEntire(field)
                                ?.groupValues
                                ?.get(1)
                                ?.toIntOrNull()
                        val id = index?.let { selectedIds.getOrNull(it) }
                        if (id == null) null else InputValidationError.UnknownSelectedIngredient(index, id)
                    }
                }.distinct()
        return DomainError.Validation(issues.ifEmpty { listOf(InputValidationError.InvalidIngredientSelection) })
    }

    private companion object {
        val ingredientField = Regex("ingredientIds\\[([0-9]+)]")
    }
}
