package io.github.ra1nyy13.cocktailmaster.data.remote.network

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import retrofit2.Response
import java.io.IOException

internal class InvalidPayload : RuntimeException()

internal fun expectPayload(valid: Boolean) {
    if (!valid) throw InvalidPayload()
}

internal class NetworkExecutor(
    private val errors: NetworkErrorMapper = NetworkErrorMapper(),
) {
    suspend fun <T : Any, R> execute(
        backend: Boolean = false,
        selectedIds: List<String> = emptyList(),
        request: suspend () -> Response<T>,
        map: (T) -> R,
    ): DomainResult<R> =
        try {
            val response = request()
            currentCoroutineContext().ensureActive()
            if (response.isSuccessful) {
                val body = response.body() ?: throw InvalidPayload()
                DomainResult.Success(map(body))
            } else {
                DomainResult.Failure(
                    errors.http(response.code(), response.errorBody(), response.headers()["Retry-After"], backend, selectedIds),
                )
            }
        } catch (_: SerializationException) {
            currentCoroutineContext().ensureActive()
            DomainResult.Failure(DomainError.InvalidResponse)
        } catch (_: InvalidPayload) {
            currentCoroutineContext().ensureActive()
            DomainResult.Failure(DomainError.InvalidResponse)
        } catch (error: IOException) {
            currentCoroutineContext().ensureActive()
            DomainResult.Failure(errors.transport(error))
        }
}
