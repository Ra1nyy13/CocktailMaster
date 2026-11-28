package database

import config.ServerConfig
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource

/** Создаёт пул JDBC для миграций и обработки запросов. */
class DatabaseFactory {
    /** Открывает пул с параметрами подключения приложения. */
    fun createDataSource(
        config: ServerConfig
    ): HikariDataSource{
        val hikariConfig = HikariConfig().apply {
            jdbcUrl = config.dbUrl
            username = config.dbUser
            password = config.dbPassword
            maximumPoolSize = 5
        }

        return HikariDataSource(hikariConfig)
    }
}
