package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Сообщение и доступность повтора для общей сетевой ошибки. */
internal data class ErrorUi(
    @param:StringRes val message: Int,
    val status: ContentStatus,
    val canRetry: Boolean,
)

/** Оставляет специализированные сообщения конкретному экрану и унифицирует сетевые отказы. */
internal object ErrorUiMapper {
    /** Преобразует типизированную причину в ресурсы интерфейса. */
    fun map(
        error: DomainError,
        @StringRes fallback: Int,
        @StringRes invalidResponse: Int = R.string.network_invalid_response,
    ): ErrorUi {
        val message =
            when (error) {
                DomainError.NetworkUnavailable -> R.string.constructor_offline
                DomainError.DnsFailure -> R.string.network_dns_error
                DomainError.ConnectionFailed -> R.string.network_connection_error
                DomainError.TransportFailure -> R.string.network_transport_error
                DomainError.Timeout, is DomainError.TimeoutWithRetry -> R.string.constructor_timeout
                DomainError.ServiceUnavailable, is DomainError.ServiceUnavailableWithRetry -> R.string.constructor_unavailable
                is DomainError.RateLimited -> R.string.constructor_rate_limited
                DomainError.InvalidResponse -> invalidResponse
                else -> fallback
            }
        return ErrorUi(
            message,
            if (error == DomainError.NetworkUnavailable) ContentStatus.Offline else ContentStatus.Error,
            error !is DomainError.Validation && error != DomainError.NotFound,
        )
    }
}

/** Монотонный срок повтора, сохранённый вместе с ошибкой. */
internal class RetryWindow private constructor(
    private val deadline: TimeMark,
) {
    /** Оставшееся время с округлением вверх. */
    fun remainingSeconds(): Long {
        val remaining = -deadline.elapsedNow()
        if (remaining <= 0.seconds) return 0
        val seconds = remaining.inWholeSeconds
        return seconds + if (seconds < Long.MAX_VALUE && remaining > seconds.seconds) 1 else 0
    }

    companion object {
        /** Создаёт срок только при получении Retry-After. */
        fun from(error: DomainError): RetryWindow? =
            when (error) {
                is DomainError.RateLimited -> error.retryAfterSeconds
                is DomainError.ServiceUnavailableWithRetry -> error.retryAfterSeconds
                is DomainError.TimeoutWithRetry -> error.retryAfterSeconds
                else -> null
            }?.let { RetryWindow(TimeSource.Monotonic.markNow() + it.seconds) }
    }
}

/** Фазы ожидания ответа собственного сервера. */
internal enum class ServerWait {
    Initial,
    Waiting,
    Prolonged,
}

/** Обновляет подсказку по мере ожидания и отменяет таймер вместе с запросом. */
internal suspend fun <T> reportServerWait(
    update: (ServerWait) -> Unit,
    request: suspend () -> T,
): T =
    coroutineScope {
        val timer =
            launch {
                delay(5_000)
                update(ServerWait.Waiting)
                delay(25_000)
                update(ServerWait.Prolonged)
            }
        try {
            request()
        } finally {
            timer.cancel()
        }
    }

/** Подбирает нейтральное пояснение к наблюдаемой длительности сетевой операции. */
@StringRes
internal fun ServerWait.message(
    @StringRes initial: Int,
): Int =
    when (this) {
        ServerWait.Initial -> initial
        ServerWait.Waiting -> R.string.network_waiting
        ServerWait.Prolonged -> R.string.network_waiting_long
    }

/** Статус по умолчанию для локальных сценариев и фейков, которым сеть не требуется. */
internal object UnknownConnectivity : ConnectivityObserver {
    override fun observeConnectivity() = flowOf(ConnectivityStatus.UNKNOWN)
}

/** Наблюдает сеть только пока экран подписан на индикацию. */
internal fun ConnectivityObserver.screenStatus(scope: CoroutineScope) =
    observeConnectivity().stateIn(scope, SharingStarted.WhileSubscribed(5_000), ConnectivityStatus.UNKNOWN)

/** Ненавязчиво сообщает об отсутствии доступа в интернет. */
@Composable
internal fun OfflineNotice(status: ConnectivityStatus) {
    if (status == ConnectivityStatus.UNAVAILABLE) {
        Text(
            stringResource(R.string.constructor_offline),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Общая карточка сетевого отказа с учётом Retry-After. */
@Composable
internal fun NetworkErrorContent(
    error: DomainError,
    @StringRes fallback: Int,
    retry: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes invalidResponse: Int = R.string.network_invalid_response,
    window: RetryWindow? = null,
) {
    val ui = ErrorUiMapper.map(error, fallback, invalidResponse)
    var seconds by remember(window) { mutableLongStateOf(window?.remainingSeconds() ?: 0) }
    LaunchedEffect(window) {
        while (seconds > 0) {
            delay(250)
            seconds = window?.remainingSeconds() ?: 0
        }
    }
    ContentState(
        ui.status,
        stringResource(ui.message),
        modifier,
        description = if (seconds > 0) stringResource(R.string.retry_after, seconds) else null,
        actionLabel = stringResource(R.string.retry).takeIf { ui.canRetry && seconds == 0L },
        onAction = retry,
    )
}
