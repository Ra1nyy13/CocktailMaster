package io.github.ra1nyy13.cocktailmaster.domain.error

import io.github.ra1nyy13.cocktailmaster.domain.validation.ValidationIssue

/** Результат операции с типизированным ожидаемым отказом. */
sealed interface DomainResult<out T> {
    /** Успешный результат. Данные могут быть nullable, если операция допускает отсутствие записи. */
    data class Success<T>(
        val data: T,
    ) : DomainResult<T>

    /** Причина ожидаемого отказа операции. */
    data class Failure(
        val error: DomainError,
    ) : DomainResult<Nothing>
}

/** Причины отказов, понятные бизнес-операциям и вызывающему слою. */
sealed interface DomainError {
    /** Ошибки полей или входных данных операции. */
    data class Validation(
        val issues: List<ValidationIssue>,
    ) : DomainError

    /** Запрошенная запись отсутствует. */
    data object NotFound : DomainError

    /** Нет доступа к сети. */
    data object NetworkUnavailable : DomainError

    /** Имя сервиса не удалось разрешить через DNS. */
    data object DnsFailure : DomainError

    /** Не удалось установить соединение с сервисом. */
    data object ConnectionFailed : DomainError

    /** Передача данных прервалась на сетевом уровне. */
    data object TransportFailure : DomainError

    /** Время ожидания операции истекло. */
    data object Timeout : DomainError

    /** Шлюз превысил время ожидания и указал задержку перед следующим запросом. */
    data class TimeoutWithRetry(
        val retryAfterSeconds: Long,
    ) : DomainError

    /** Сервис ограничил частоту операций. Время ожидания задаётся в секундах. */
    data class RateLimited(
        val retryAfterSeconds: Long? = null,
    ) : DomainError

    /** Сервис временно недоступен. */
    data object ServiceUnavailable : DomainError

    /** Сервис временно недоступен и рекомендует выдержать задержку в секундах. */
    data class ServiceUnavailableWithRetry(
        val retryAfterSeconds: Long,
    ) : DomainError

    /** Ответ источника нарушает доменный контракт. */
    data object InvalidResponse : DomainError

    /** Локальное хранилище не выполнило операцию. */
    data object Storage : DomainError

    /** Локальный рецепт был изменён после чтения исходного снимка. */
    data object WriteConflict : DomainError

    /** Технический отказ, который адаптер не смог отнести к известному виду. */
    data object Unexpected : DomainError
}
