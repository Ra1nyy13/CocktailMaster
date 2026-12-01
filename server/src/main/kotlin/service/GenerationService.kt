package service

import application.*
import domain.repository.CatalogSelectionRepository
import domain.repository.GenerationQuotaRepository
import domain.model.CatalogIngredient
import io.ktor.http.HttpStatusCode
import domain.model.GeneratedRecipe
import java.sql.SQLException
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.uuid.Uuid

/** Проверяет выбор, ограничивает нагрузку и резервирует попытку перед обращением к провайдеру. */
class GenerationService(
    private val repository: CatalogSelectionRepository,
    private val quotas: GenerationQuotaRepository,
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

    /** Резервирует попытку за текущие сутки UTC или рассчитывает Retry-After. */
    private suspend fun reserve(installation: Uuid) {
        val today = LocalDate.now(clock.withZone(ZoneOffset.UTC))
        if (!quotas.tryReserve(installation, today, serverLimit, installationLimit)) {
            rateLimited(today.plusDays(1).atStartOfDay().toEpochSecond(ZoneOffset.UTC) - clock.instant().epochSecond)
        }
    }

    /** Формирует предметную ошибку выбора для клиента. */
    private fun invalidSelection(reason: String, message: String): Nothing = throw ApiException(
        HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_SELECTION", message,
        details = listOf(ErrorDetail(reason, message, "ingredientIds"))
    )
}
