package com.cocktailmaster.database

import javax.sql.DataSource
import org.flywaydb.core.Flyway

class DatabaseMigrator {

    fun migrate(dataSource: DataSource) {
        val flyway = Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .load()

        flyway.migrate()
    }
}