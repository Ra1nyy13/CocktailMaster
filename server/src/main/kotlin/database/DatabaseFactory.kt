package com.cocktailmaster.database

import com.cocktailmaster.config.ServerConfig
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource

class DatabaseFactory {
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