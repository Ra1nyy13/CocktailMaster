package application

import domain.error.GenerationTimeout
import domain.error.GenerationUnavailable
import api.dto.GenerateRequest
import api.dto.UpdateIngredientRequest
import api.dto.CreateIngredientRequest
import io.ktor.http.*
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import api.dto.IngredientPageResponse
import api.mapper.toResponse
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import service.IngredientService
import kotlin.uuid.Uuid

/** Разбирает канонический UUID, при ошибке формирует ответ 400. */
private fun parseId(value: String?): Uuid {
    if (value == null || value.length != 36) invalidRequest()
    return Uuid.parseOrNull(value) ?: invalidRequest()
}

/** Регистрирует маршруты здоровья, каталога и генерации. */
fun Application.configureRouting(service: IngredientService, generation: service.GenerationService?, renderProxy: Boolean) {
    routing {
        get("/health") { call.respond(mapOf("status" to "ok")) }

        post("/api/v1/generate") {
            val generator = generation ?: throw GenerationUnavailable()
            val ip = if (renderProxy) call.request.headers["CF-Connecting-IP"] ?: call.request.local.remoteHost
                else call.request.local.remoteHost
            generator.countRequest(ip)
            val recipe = kotlinx.coroutines.withTimeoutOrNull(60_000) {
                val installation = parseId(call.request.headers["X-Installation-ID"])
                val ids = call.receive<GenerateRequest>().ingredientIds.map(::parseId)
                generator.generate(ip, installation, ids)
            } ?: throw GenerationTimeout()
            call.respond(recipe.toResponse())
        }

        route("/api/v1/ingredients") {
            authenticate("admin") {
                put("/{id}") {
                    val id = parseId(call.parameters["id"])
                    val fields = call.receive<UpdateIngredientRequest>().fields()
                    val ingredient = service.update(id, fields) ?: ingredientNotFound()
                    call.respond(ingredient.toResponse())
                }
                delete("/{id}") {
                    if (!service.delete(parseId(call.parameters["id"]))) ingredientNotFound()
                    call.respond(HttpStatusCode.NoContent)
                }
                post {
                    val request = call.receive<CreateIngredientRequest>()
                    val ingredient = service.create(parseId(request.id), request.fields())
                    call.response.headers.append(HttpHeaders.Location, "/api/v1/ingredients/${ingredient.id}")
                    call.respond(HttpStatusCode.Created, ingredient.toResponse())
                }
            }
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
