package com.cocktailmaster

import com.cocktailmaster.config.ServerConfig
import database.repository.ExposedIngredientRepository
import io.ktor.server.application.Application
import service.IngredientService

fun main(args: Array<String>) {
    io.ktor.server.netty.EngineMain.main(args)
}

fun Application.module() = configureServer(ServerConfig.fromEnvironment())

fun Application.configureServer(config: ServerConfig) {
    val repository = ExposedIngredientRepository(configureDatabase(config))
    configureMonitoring()
    configureSerialization()
    configureStatusPages()
    configureAuthentication(config.adminToken)
    configureRouting(IngredientService(repository), config.generationEnabled)
}
