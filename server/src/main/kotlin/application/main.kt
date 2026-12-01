package application

import config.ServerConfig
import database.repository.ExposedIngredientRepository
import database.repository.ExposedGenerationQuotaRepository
import io.ktor.server.application.Application
import integration.gemini.GeminiClient
import service.GenerationService
import service.RecipeProvider
import service.IngredientService

/** Запускает Netty со штатной конфигурацией Ktor. */
fun main(args: Array<String>) {
    io.ktor.server.netty.EngineMain.main(args)
}

/** Загружает параметры окружения и инициализирует сервер. */
fun Application.module() = configureServer(ServerConfig.fromEnvironment())

/** Связывает хранилище, провайдер рецептов и HTTP-маршруты. */
fun Application.configureServer(config: ServerConfig, provider: RecipeProvider? = null) {
    val db = configureDatabase(config)
    val repository = ExposedIngredientRepository(db)
    configureMonitoring()
    configureSerialization()
    configureStatusPages()
    configureAuthentication(config.adminToken)
    val generator = if (config.generationEnabled) {
        GenerationService(repository, ExposedGenerationQuotaRepository(db), provider ?: GeminiClient(config.geminiKey!!, config.geminiModel!!))
    } else null
    configureRouting(IngredientService(repository), generator, config.renderProxy)
}
