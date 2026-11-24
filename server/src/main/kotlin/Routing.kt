package com.cocktailmaster

import api.dto.IngredientPageResponse
import api.mapper.toResponse
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import service.IngredientService
import kotlin.uuid.Uuid

private fun parseId(value: String?): Uuid {
    if (value == null || value.length != 36) invalidRequest()
    return Uuid.parseOrNull(value) ?: invalidRequest()
}

fun Application.configureRouting(service: IngredientService) {
    routing {
        get("/") { call.respondText("Hello, World!") }
        get("/json/kotlinx-serialization") { call.respond(mapOf("hello" to "world")) }

        route("/api/v1/ingredients") {
            get {
                val query = call.request.queryParameters
                val limit = (query["limit"] ?: "50").toIntOrNull()?.takeIf { it in 1..100 } ?: invalidRequest()
                val offset = (query["offset"] ?: "0").toLongOrNull()?.takeIf { it >= 0 } ?: invalidRequest()
                val page = service.getPage(limit, offset)
                call.respond(IngredientPageResponse(page.items.map { it.toResponse() }, limit, offset, page.total))
            }
            get("/{id}") {
                val ingredient = service.getById(parseId(call.parameters["id"])) ?: ingredientNotFound()
                call.respond(ingredient.toResponse())
            }
        }
    }
}
