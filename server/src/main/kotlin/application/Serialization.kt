package application

import io.ktor.server.application.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation

/** Подключает сериализацию запросов и ответов в JSON. */
fun Application.configureSerialization() {
    install(ContentNegotiation) {
        json()
    }
}
