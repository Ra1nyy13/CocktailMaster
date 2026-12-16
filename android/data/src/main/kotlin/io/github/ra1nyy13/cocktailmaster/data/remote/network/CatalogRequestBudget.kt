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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Разделяет бюджет и единственный повтор между запросами одной операции каталога. */
internal class CatalogRequestBudget(
    private val connectivity: ConnectivityObserver?,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private val startedAt = clock.markNow()
    private var retried = false

    /** Отлавливает только истечение собственного бюджета и сохраняет внешнюю отмену. */
    suspend fun <T> run(block: suspend CatalogRequestBudget.() -> DomainResult<T>): DomainResult<T> =
        withTimeoutOrNull(BUDGET) { block() } ?: DomainResult.Failure(DomainError.Timeout)

    /** Повторяет текущую страницу или запрос записи при допустимом сетевом отказе. */
    suspend fun <T> request(block: suspend () -> Response<T>): Response<T> {
        val response =
            try {
                block()
            } catch (error: IOException) {
                if (!error.isNetworkTimeout() || !waitForRetry(MIN_RETRY_DELAY)) throw error
                return block()
            }
        if (response.code() !in retryableStatus || retried) return response
        val receivedAt = clock.markNow()
        val retryAfter = retryAfterSeconds(response.headers()["Retry-After"])
        val wait = maxOf(MIN_RETRY_DELAY, (retryAfter ?: 0L).seconds)
        var keepResponse = false
        try {
            if (!waitForRetry(wait)) {
                val failure = response.withRemainingRetryAfter(retryAfter, receivedAt.elapsedNow())
                keepResponse = true
                return failure
            }
        } finally {
            if (!keepResponse) response.errorBody()?.close()
        }
        return block()
    }

    private suspend fun internetNotRuledOut(): Boolean = connectivity.networkStatus() != ConnectivityStatus.UNAVAILABLE

    private fun remainingBudget(): Duration = BUDGET - startedAt.elapsedNow()

    private suspend fun waitForRetry(wait: Duration): Boolean {
        if (retried || wait >= remainingBudget()) return false
        val retryAt = clock.markNow() + wait
        if (!internetNotRuledOut()) return false
        val remainingWait = -retryAt.elapsedNow()
        if (remainingWait >= remainingBudget()) return false
        retried = true
        delay(remainingWait)
        // Оставляем время вернуть уже полученный ответ, если повтор перед дедлайном невозможен.
        return withTimeoutOrNull(remainingBudget() - 1.milliseconds) { internetNotRuledOut() } == true
    }

    private companion object {
        val BUDGET = 120.seconds
        val MIN_RETRY_DELAY = 2.seconds
        val retryableStatus = setOf(502, 503, 504)
    }
}

private fun <T> Response<T>.withRemainingRetryAfter(
    retryAfterSeconds: Long?,
    elapsed: Duration,
): Response<T> {
    val elapsedSeconds = elapsed.inWholeSeconds
    val body = errorBody() ?: return this
    if (retryAfterSeconds == null || elapsedSeconds == 0L) return this
    val remaining = retryAfterSeconds - elapsedSeconds
    val rawResponse =
        raw()
            .newBuilder()
            .removeHeader("Retry-After")
            .apply { if (remaining > 0) header("Retry-After", remaining.toString()) }
            .build()
    return Response.error(body, rawResponse)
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
