package application

import domain.error.*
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

/** Передаёт в обработчик HTTP-статус и код. */
class ApiException(val status: HttpStatusCode, val code: String, override val message: String) : RuntimeException(message)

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
        exception<GenerationError> { call, error ->
            error.retryAfter?.let { call.response.headers.append("Retry-After", it.toString()) }
            when (error) {
                is InvalidIngredientSelection -> call.error(
                    HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_SELECTION", error.message.orEmpty(),
                    listOf(ErrorDetail(error.reason, error.message.orEmpty(), "ingredientIds"))
                )
                is GenerationRateLimited -> call.error(HttpStatusCode.TooManyRequests, "GENERATION_RATE_LIMITED", error.message.orEmpty())
                is InvalidGenerationResult -> call.error(HttpStatusCode.BadGateway, "INVALID_GENERATION_RESULT", error.message.orEmpty())
                is GenerationUnavailable -> call.error(HttpStatusCode.ServiceUnavailable, "GENERATION_UNAVAILABLE", error.message.orEmpty())
                is GenerationTimeout -> call.error(HttpStatusCode.GatewayTimeout, "GENERATION_TIMEOUT", error.message.orEmpty())
            }
        }
        exception<ApiException> { call, cause ->
            call.error(cause.status, cause.code, cause.message)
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
