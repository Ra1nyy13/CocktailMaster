package database.repository

import domain.error.GenerationUnavailable
import domain.repository.GenerationQuotaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.IntegerColumnType
import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.core.statements.StatementType
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.SQLException
import java.time.LocalDate
import kotlin.uuid.Uuid

/** Хранит счётчики генерации в PostgreSQL. */
class ExposedGenerationQuotaRepository(private val db: Database) : GenerationQuotaRepository {
    /** Берёт блокировки в порядке общей и персональной квот, при отказе откатывает транзакцию. */
    override suspend fun tryReserve(installation: Uuid, date: LocalDate, serverLimit: Int, installationLimit: Int): Boolean =
        withContext(Dispatchers.IO) {
            try {
                transaction(db = db) {
                    maxAttempts = 1
                    val sql = """
                        INSERT INTO generation_daily_usage (client_key, usage_date, request_count)
                        VALUES (?, CAST(? AS date), 1)
                        ON CONFLICT (client_key, usage_date) DO UPDATE
                        SET request_count = generation_daily_usage.request_count + 1
                        WHERE generation_daily_usage.request_count < ?
                        RETURNING request_count
                    """.trimIndent()
                    for ((key, limit) in listOf("global" to serverLimit, installation.toString() to installationLimit)) {
                        val reserved = exec(
                            sql,
                            args = listOf(TextColumnType() to key, TextColumnType() to date.toString(), IntegerColumnType() to limit),
                            explicitStatementType = StatementType.SELECT
                        ) { it.next() }
                        if (reserved != true) {
                            rollback()
                            return@transaction false
                        }
                    }
                    true
                }
            } catch (failure: SQLException) {
                throw GenerationUnavailable(cause = failure)
            }
        }
}
