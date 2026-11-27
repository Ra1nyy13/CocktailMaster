package database

import javax.sql.DataSource
import org.flywaydb.core.Flyway

/** Управляет применением версионных миграций Flyway. */
class DatabaseMigrator {

    /** Применяет ожидающие миграции к указанной базе. */
    fun migrate(dataSource: DataSource) {
        val flyway = Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .load()

        flyway.migrate()
    }
}
