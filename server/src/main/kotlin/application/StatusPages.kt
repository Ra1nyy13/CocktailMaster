package application

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

/** Содержит единый объект ошибки согласно OpenAPI. */
@Serializable
private data class ErrorResponse(val error: ErrorBody)

/** Описывает конкретную причину ошибки и связанное поле запроса. */
@Serializable
data class ErrorDetail(val reason: String, val message: String, val field: String? = null)

/** Передаёт стабильный код, пояснение и подробности ошибки. */
@Serializable
private data class ErrorBody(val code: String, val message: String, val details: List<ErrorDetail>)

/** Передаёт в обработчик HTTP-статус, код и параметры повтора. */
class ApiException(val status: HttpStatusCode, val code: String, override val message: String, val retry: Long? = null, val details: List<ErrorDetail> = emptyList()) : RuntimeException(message)

/** Отклоняет синтаксически некорректный запрос. */
fun invalidRequest(): Nothing = throw ApiException(HttpStatusCode.BadRequest, "INVALID_REQUEST", "Некорректный запрос")
/** Сообщает об отсутствии ингредиента по UUID. */
fun ingredientNotFound(): Nothing = throw ApiException(HttpStatusCode.NotFound, "INGREDIENT_NOT_FOUND", "Ингредиент не найден")

/** Отправляет JSON ошибки с заданным HTTP-статусом. */
private suspend fun ApplicationCall.error(status: HttpStatusCode, code: String, message: String, details: List<ErrorDetail> = emptyList()) =
    respond(status, ErrorResponse(ErrorBody(code, message, details)))

/** Сопоставляет ошибки сервиса и транспорта с контрактом OpenAPI. */
fun Application.configureStatusPages() {
    install(StatusPages) {
        status(HttpStatusCode.Unauthorized) { call, status ->
            call.error(status, "UNAUTHORIZED", "Требуется административный токен")
        }
        exception<domain.model.InvalidIngredientData> { call, cause ->
            call.error(HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_DATA", "Некорректные сведения об ингредиенте", listOf(ErrorDetail(cause.reason, cause.message, cause.field)))
        }
        exception<domain.model.IngredientIdConflict> { call, _ ->
            call.error(HttpStatusCode.Conflict, "INGREDIENT_ID_CONFLICT", "UUID ингредиента уже занят")
        }
        exception<ApiException> { call, cause ->
            cause.retry?.let { call.response.headers.append("Retry-After", it.toString()) }
            call.error(cause.status, cause.code, cause.message, cause.details)
        }
        exception<BadRequestException> { call, _ -> call.error(HttpStatusCode.BadRequest, "INVALID_REQUEST", "Некорректный запрос") }
        exception<Exception> { call, cause ->
            if (cause is CancellationException) throw cause
            if (generateSequence<Throwable>(cause) { it.cause }.filterIsInstance<java.sql.SQLException>()
                    .any { it.sqlState?.startsWith("08") == true || it is java.sql.SQLTransientConnectionException }) {
                call.error(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE", "База данных недоступна")
                return@exception
            }
            call.application.log.error("Ошибка при обработке запроса: {}", cause.javaClass.simpleName)
            call.error(HttpStatusCode.InternalServerError, "INTERNAL_ERROR", "Внутренняя ошибка сервера")
        }
    }
}

/** Сигнализирует о временной недоступности генерации. */
fun unavailable(retry: Long? = null): Nothing = throw ApiException(
    HttpStatusCode.ServiceUnavailable, "GENERATION_UNAVAILABLE", "Генерация недоступна", retry
)

/** Завершает запрос ошибкой превышения времени генерации. */
fun generationTimeout(): Nothing = throw ApiException(HttpStatusCode.GatewayTimeout, "GENERATION_TIMEOUT", "Истекло время ожидания рецепта")

/** Отклоняет попытку и указывает интервал до следующего запроса. */
fun rateLimited(seconds: Long): Nothing = throw ApiException(
    HttpStatusCode.TooManyRequests, "GENERATION_RATE_LIMITED", "Достигнут лимит генерации", seconds.coerceAtLeast(1)
)

/** Отклоняет непригодный ответ внешней модели. */
fun invalidResult(): Nothing = throw ApiException(HttpStatusCode.BadGateway, "INVALID_GENERATION_RESULT", "Некорректный рецепт провайдера")
