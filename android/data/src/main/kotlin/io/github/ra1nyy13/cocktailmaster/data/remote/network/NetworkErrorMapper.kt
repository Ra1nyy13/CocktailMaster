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
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException

internal sealed interface NetworkOperation {
    data object CocktailDb : NetworkOperation

    data object IngredientList : NetworkOperation

    data object IngredientLookup : NetworkOperation

    data class Generation(
        val selectedIds: List<String>,
    ) : NetworkOperation
}

internal class NetworkErrorMapper(
    private val json: Json = networkJson,
) {
    fun http(
        status: Int,
        body: ResponseBody?,
        retryAfter: String? = null,
        operation: NetworkOperation = NetworkOperation.CocktailDb,
    ): DomainError {
        val error = if (operation == NetworkOperation.CocktailDb) null else body?.let(::decodeError)
        val retrySeconds = retryAfterSeconds(retryAfter)
        val isIngredientCatalog = operation == NetworkOperation.IngredientList || operation == NetworkOperation.IngredientLookup
        return when (status) {
            400 ->
                if (error?.code == "INVALID_REQUEST") {
                    DomainError.Validation(listOf(InputValidationError.InvalidServerRequest))
                } else {
                    DomainError.Unexpected
                }
            404 ->
                when {
                    operation == NetworkOperation.CocktailDb -> DomainError.NotFound
                    operation == NetworkOperation.IngredientLookup && error?.code == "INGREDIENT_NOT_FOUND" -> DomainError.NotFound
                    else -> DomainError.InvalidResponse
                }
            408 -> DomainError.Timeout
            504 -> if (isIngredientCatalog && retrySeconds != null) DomainError.TimeoutWithRetry(retrySeconds) else DomainError.Timeout
            422 ->
                if (operation is NetworkOperation.Generation && error?.code == "INVALID_INGREDIENT_SELECTION") {
                    selectionError(error, operation.selectedIds)
                } else {
                    DomainError.Unexpected
                }
            429 -> DomainError.RateLimited(retrySeconds)
            502 ->
                when {
                    error?.code == "INVALID_GENERATION_RESULT" -> DomainError.InvalidResponse
                    isIngredientCatalog && retrySeconds != null -> DomainError.ServiceUnavailableWithRetry(retrySeconds)
                    else -> DomainError.ServiceUnavailable
                }
            503 -> if (retrySeconds != null) DomainError.ServiceUnavailableWithRetry(retrySeconds) else DomainError.ServiceUnavailable
            in 500..599 -> DomainError.ServiceUnavailable
            else -> DomainError.Unexpected
        }
    }

    fun transport(error: IOException): DomainError =
        when (error) {
            is InstallationIdWriteException -> DomainError.Storage
            is UnknownHostException -> DomainError.DnsFailure
            is ConnectException, is NoRouteToHostException -> DomainError.ConnectionFailed
            else -> if (error.isNetworkTimeout()) DomainError.Timeout else DomainError.TransportFailure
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
        error: BackendErrorDto,
        selectedIds: List<String>,
    ): DomainError.Validation {
        val issues =
            error.details
                .filter { it.reason == "UNKNOWN_INGREDIENT" }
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
