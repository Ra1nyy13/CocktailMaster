package com.cocktailmaster

import com.cocktailmaster.config.ServerConfig
import com.cocktailmaster.database.DatabaseFactory
import com.cocktailmaster.database.DatabaseMigrator
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * Инициализирует подключение к PostgreSQL и применяет миграции.
 */
fun Application.configureDatabase() {
    // 1. Загружаем проверенные настройки окружения.
    val config = ServerConfig.fromEnvironment()

    // 2. Создаём пул соединений.
    val dataSource = DatabaseFactory().createDataSource(config)

    // 3. Выполняем миграции.
    try {
        DatabaseMigrator().migrate(dataSource)
        Database.connect(dataSource)
    } catch (exception: Exception) {
        // При ошибке инициализации базы
        // освобождаем созданный пул.
        dataSource.close()
        throw exception
    }

    // 4. Закрываем пул при остановке приложения.
    monitor.subscribe(ApplicationStopped) {
        dataSource.close()
    }
}