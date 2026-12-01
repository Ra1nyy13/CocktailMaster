package service

import application.*
import database.repository.ExposedIngredientRepository
import domain.model.CatalogIngredient
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import domain.model.GeneratedRecipe
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.SQLException
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.uuid.Uuid

/** Проверяет выбор, ограничивает нагрузку и резервирует попытку перед обращением к провайдеру. */
class GenerationService(
    private val repository: ExposedIngredientRepository,
    private val db: Database,
    private val provider: RecipeProvider,
    private val clock: Clock = Clock.systemUTC(),
    private val serverLimit: Int = 50,
    private val installationLimit: Int = 5
) {
    private val validator = RecipeValidator()
    private val recent = mutableListOf<Pair<String, Long>>()
    private val active = mutableSetOf<String>()

    /** Учитывает обращения за скользящую минуту, включая запросы с ошибками ввода. */
    @Synchronized
    fun countRequest(ip: String) {
        val now = clock.millis()
        recent.removeAll { now - it.second >= 60_000 }
        val personal = recent.filter { it.first == ip }
        val blockedUntil = listOfNotNull(
            personal.firstOrNull()?.second?.takeIf { personal.size >= 3 },
            recent.firstOrNull()?.second?.takeIf { recent.size >= 5 }
        ).maxOrNull()
        if (blockedUntil != null) rateLimited((blockedUntil + 60_000 - now + 999) / 1000)
        recent.add(ip to now)
    }

    /** Проверяет снимок каталога и освобождает слот при любом исходе запроса. */
    suspend fun generate(ip: String, installation: Uuid, ids: List<Uuid>): GeneratedRecipe {
        if (ids.size !in 2..8 || ids.distinct().size != ids.size) invalidSelection("INVALID_COUNT", "Выберите 2–8 разных ингредиентов")
        try {
            val selected = repository.selection(ids)
            if (selected.size != ids.size) invalidSelection("UNKNOWN_INGREDIENT", "Ингредиент отсутствует в каталоге")
            synchronized(active) {
                if (ip in active) rateLimited(5)
                if (active.size >= 2) unavailable(5)
                active.add(ip)
            }
            try {
                reserve(installation)
                val draft = provider.generate(selected)
                return try {
                    validator.validate(draft, selected)
                } catch (_: IllegalArgumentException) {
                    invalidResult()
                } catch (_: NoSuchElementException) {
                    invalidResult()
                } catch (_: IllegalStateException) {
                    invalidResult()
                }
            } finally {
                synchronized(active) { active.remove(ip) }
            }
        } catch (e: SQLException) {
            unavailable()
        }
    }

    /** Откатывает обе записи при исчерпании любой квоты. UUID и дата формируются типизированными значениями. */
    private suspend fun reserve(installation: Uuid) = withContext(Dispatchers.IO) {
        val today = LocalDate.now(clock.withZone(ZoneOffset.UTC))
        transaction(db = db) {
            maxAttempts = 1
            for ((key, limit) in listOf("global" to serverLimit, installation.toString() to installationLimit)) {
                val sql = """
                    INSERT INTO generation_daily_usage (client_key, usage_date, request_count)
                    VALUES ('$key', '$today', 1)
                    ON CONFLICT (client_key, usage_date) DO UPDATE
                    SET request_count = generation_daily_usage.request_count + 1
                    WHERE generation_daily_usage.request_count < $limit
                    RETURNING request_count
                """.trimIndent()
                val accepted = exec(sql, explicitStatementType = org.jetbrains.exposed.v1.core.statements.StatementType.SELECT) { it.next() }
                if (accepted != true) rateLimited(today.plusDays(1).atStartOfDay().toEpochSecond(ZoneOffset.UTC) - clock.instant().epochSecond)
            }
        }
    }

    /** Формирует предметную ошибку выбора для клиента. */
    private fun invalidSelection(reason: String, message: String): Nothing = throw ApiException(
        HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_SELECTION", message,
        details = listOf(ErrorDetail(reason, message, "ingredientIds"))
    )
}
