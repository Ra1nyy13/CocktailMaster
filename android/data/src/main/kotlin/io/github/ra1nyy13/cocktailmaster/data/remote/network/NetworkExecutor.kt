package io.github.ra1nyy13.cocktailmaster.data.remote.network

import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.SerializationException
import retrofit2.Response
import java.io.IOException

internal class InvalidPayload : RuntimeException()

internal fun expectPayload(valid: Boolean) {
    if (!valid) throw InvalidPayload()
}

internal class NetworkExecutor(
    private val errors: NetworkErrorMapper = NetworkErrorMapper(),
    private val connectivity: ConnectivityObserver? = null,
) {
    suspend fun <T : Any, R> execute(
        operation: NetworkOperation = NetworkOperation.CocktailDb,
        request: suspend () -> Response<T>,
        map: (T) -> R,
    ): DomainResult<R> {
        if (isOffline()) return DomainResult.Failure(DomainError.NetworkUnavailable)
        return try {
            val response = request()
            if (response.isSuccessful) {
                currentCoroutineContext().ensureActive()
                val body = response.body() ?: throw InvalidPayload()
                DomainResult.Success(map(body))
            } else {
                response.errorBody().use { body ->
                    currentCoroutineContext().ensureActive()
                    val error = errors.http(response.code(), body, response.headers()["Retry-After"], operation)
                    currentCoroutineContext().ensureActive()
                    DomainResult.Failure(error)
                }
            }
        } catch (_: SerializationException) {
            currentCoroutineContext().ensureActive()
            DomainResult.Failure(DomainError.InvalidResponse)
        } catch (_: InvalidPayload) {
            currentCoroutineContext().ensureActive()
            DomainResult.Failure(DomainError.InvalidResponse)
        } catch (error: IOException) {
            currentCoroutineContext().ensureActive()
            val transport = errors.transport(error)
            DomainResult.Failure(if (transport != DomainError.Storage && isOffline()) DomainError.NetworkUnavailable else transport)
        }
    }

    private suspend fun isOffline(): Boolean = connectivity?.observeConnectivity()?.firstOrNull() == ConnectivityStatus.UNAVAILABLE
}
