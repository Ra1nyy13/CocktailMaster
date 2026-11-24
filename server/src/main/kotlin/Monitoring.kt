package com.cocktailmaster

import io.ktor.server.application.*
import io.ktor.http.*
import io.ktor.server.plugins.callid.*
import io.ktor.server.response.*

fun Application.configureMonitoring() {
    install(CallId) {
        generate { java.util.UUID.randomUUID().toString() }
        replyToHeader(HttpHeaders.XRequestId)
    }
}