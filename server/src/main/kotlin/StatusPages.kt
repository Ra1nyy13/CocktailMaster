package com.cocktailmaster

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

@Serializable
private data class ErrorResponse(val error: ErrorBody)

@Serializable
private data class ErrorBody(val code: String, val message: String, val details: List<String>)

class ApiException(val status: HttpStatusCode, val code: String, override val message: String) : RuntimeException(message)

fun invalidRequest(): Nothing = throw ApiException(HttpStatusCode.BadRequest, "INVALID_REQUEST", "Некорректный запрос")
fun ingredientNotFound(): Nothing = throw ApiException(HttpStatusCode.NotFound, "INGREDIENT_NOT_FOUND", "Ингредиент не найден")

private suspend fun ApplicationCall.error(status: HttpStatusCode, code: String, message: String) =
    respond(status, ErrorResponse(ErrorBody(code, message, emptyList())))

fun Application.configureStatusPages() {
    install(StatusPages) {
        status(HttpStatusCode.Unauthorized) { call, status ->
            call.error(status, "UNAUTHORIZED", "Требуется административный токен")
        }
        exception<domain.model.InvalidIngredientData> { call, _ ->
            call.error(HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_DATA", "Некорректные сведения об ингредиенте")
        }
        exception<domain.model.IngredientIdConflict> { call, _ ->
            call.error(HttpStatusCode.Conflict, "INGREDIENT_ID_CONFLICT", "UUID ингредиента уже занят")
        }
        exception<ApiException> { call, cause -> call.error(cause.status, cause.code, cause.message) }
        exception<BadRequestException> { call, _ -> call.error(HttpStatusCode.BadRequest, "INVALID_REQUEST", "Некорректный запрос") }
        exception<Exception> { call, cause ->
            if (cause is CancellationException) throw cause
            call.application.log.error("Ошибка при обработке запроса", cause)
            call.error(HttpStatusCode.InternalServerError, "INTERNAL_ERROR", "Внутренняя ошибка сервера")
        }
    }
}
