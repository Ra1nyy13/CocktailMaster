package database.repository

import com.zaxxer.hikari.HikariDataSource
import database.DatabaseMigrator
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database
import support.TestDatabaseConfig
import java.time.LocalDate
import kotlin.test.*
import kotlin.uuid.Uuid

/** Проверяет квоты на PostgreSQL и читает их после повторного подключения. */
class ExposedGenerationQuotaRepositoryTest {
    private val date = LocalDate.of(2026, 1, 1)

    /** Проверяет атомарность, конкуренцию, новую дату и сохранение после закрытия пула. */
    @Test fun atomicQuota() {
        val config = TestDatabaseConfig.fromEnvironment()
        config.isolatedSchema { schema ->
            val installation = Uuid.random()
            HikariDataSource(config.poolConfig(schema)).use { pool ->
                DatabaseMigrator().migrate(pool)
                val quotas = ExposedGenerationQuotaRepository(Database.connect(pool))
                runBlocking { assertTrue(quotas.tryReserve(installation, date, 2, 1)) }
            }

            HikariDataSource(config.poolConfig(schema)).use { pool ->
                val quotas = ExposedGenerationQuotaRepository(Database.connect(pool))
                runBlocking {
                    assertFalse(quotas.tryReserve(installation, date, 2, 1))
                    val others = List(2) { Uuid.random() }
                    val results = others.map { id -> async { quotas.tryReserve(id, date, 2, 1) } }.awaitAll()
                    assertEquals(1, results.count { it })
                    assertFalse(quotas.tryReserve(Uuid.random(), date, 2, 1))
                    assertTrue(quotas.tryReserve(installation, date.plusDays(1), 2, 1))
                    val rejected = others[results.indexOf(false)]
                    assertTrue(quotas.tryReserve(rejected, date, 3, 1))
                }
            }
        }
    }
}
