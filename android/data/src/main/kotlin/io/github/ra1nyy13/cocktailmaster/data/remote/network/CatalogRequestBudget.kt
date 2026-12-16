package io.github.ra1nyy13.cocktailmaster.data.remote.network

import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** Разделяет бюджет и единственный повтор между запросами одной операции каталога. */
internal class CatalogRequestBudget(
    private val connectivity: ConnectivityObserver?,
) {
    private var retried = false

    /** Отлавливает только истечение собственного бюджета и сохраняет внешнюю отмену. */
    suspend fun <T> run(block: suspend CatalogRequestBudget.() -> DomainResult<T>): DomainResult<T> =
        withTimeoutOrNull(BUDGET_MILLIS) { block() } ?: DomainResult.Failure(DomainError.Timeout)

    /** Повторяет текущую страницу или запрос записи при допустимом сетевом отказе. */
    suspend fun <T> request(block: suspend () -> Response<T>): Response<T> {
        val response =
            try {
                block()
            } catch (error: IOException) {
                if (!error.isNetworkTimeout() || !canRetry()) throw error
                if (!waitForRetry(null)) throw error
                return block()
            }
        if (response.code() !in retryableStatus || !canRetry()) return response
        val retryAfter = response.headers()["Retry-After"]
        var keepResponse = false
        try {
            keepResponse = !waitForRetry(retryAfter)
            return if (keepResponse) response else block()
        } finally {
            if (!keepResponse) response.errorBody()?.close()
        }
    }

    private suspend fun canRetry(): Boolean = !retried && internetNotRuledOut()

    private suspend fun internetNotRuledOut(): Boolean = connectivity.networkStatus() != ConnectivityStatus.UNAVAILABLE

    private suspend fun waitForRetry(retryAfter: String?): Boolean {
        retried = true
        val seconds = (retryAfterSeconds(retryAfter) ?: 0L).coerceIn(2L, BUDGET_MILLIS / 1000)
        delay(seconds * 1000)
        return internetNotRuledOut()
    }

    private companion object {
        const val BUDGET_MILLIS = 120_000L
        val retryableStatus = setOf(502, 503, 504)
    }
}

/** Наблюдает краткий снимок, оставляя запрос доступным при задержке системного callback. */
internal suspend fun ConnectivityObserver?.networkStatus(): ConnectivityStatus =
    withTimeoutOrNull(250) { this@networkStatus?.observeConnectivity()?.firstOrNull() } ?: ConnectivityStatus.UNKNOWN

/** Распознаёт сетевой тайм-аут, включая истечение срока вызова OkHttp. */
internal fun IOException.isNetworkTimeout(): Boolean =
    this is SocketTimeoutException || (this is InterruptedIOException && message == "timeout")

/** Читает положительную задержку Retry-After в секундах или в формате HTTP-даты. */
internal fun retryAfterSeconds(
    header: String?,
    now: Instant = Instant.now(),
): Long? {
    val value = header?.trim()?.takeIf(String::isNotEmpty) ?: return null
    if (value.all { it in '0'..'9' }) return value.toLongOrNull()?.takeIf { it > 0 }
    val time =
        try {
            ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
        } catch (_: DateTimeParseException) {
            return null
        }
    return (time.epochSecond - now.epochSecond).takeIf { it > 0 }
}
