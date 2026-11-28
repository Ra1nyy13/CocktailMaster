package application

import io.ktor.server.application.*
import io.ktor.http.*
import io.ktor.server.plugins.callid.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.request.*

/** Назначает UUID и журналирует статус и длительность HTTP-запроса. */
fun Application.configureMonitoring() {
    install(CallLogging) {
        format { call ->
            "requestId=${call.callId} method=${call.request.httpMethod.value} path=${call.request.path()} " +
                "status=${call.response.status()?.value} durationMs=${call.processingTimeMillis()}"
        }
    }
    install(CallId) {
        generate { java.util.UUID.randomUUID().toString() }
        replyToHeader(HttpHeaders.XRequestId)
    }
}
