package application

import config.ServerConfig
import database.DatabaseFactory
import database.DatabaseMigrator
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * Инициализирует подключение к PostgreSQL и применяет миграции.
 */
fun Application.configureDatabase(config: ServerConfig): Database {
    val dataSource = DatabaseFactory().createDataSource(config)

    val database = try {
        DatabaseMigrator().migrate(dataSource)
        Database.connect(dataSource)
    } catch (exception: Exception) {
        // При ошибке инициализации базы
        // освобождаем созданный пул.
        dataSource.close()
        throw exception
    }

    monitor.subscribe(ApplicationStopped) {
        dataSource.close()
    }
    return database
}
