package service

import application.*
import domain.repository.CatalogSelectionRepository
import domain.repository.GenerationQuotaRepository
import domain.model.CatalogIngredient
import io.ktor.http.HttpStatusCode
import domain.model.GeneratedRecipe
import java.sql.SQLException
import service.limiter.GenerationConcurrencyLimiter
import service.limiter.GenerationRateLimiter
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
    private val installationLimit: Int = 5,
    private val rateLimiter: GenerationRateLimiter = GenerationRateLimiter(clock),
    private val concurrency: GenerationConcurrencyLimiter = GenerationConcurrencyLimiter()
) {
    private val validator = RecipeValidator()
    /** Учитывает входящий запрос до проверки тела и заголовков. */
    fun countRequest(ip: String) = rateLimiter.countRequest(ip)

    /** Проверяет снимок каталога и освобождает слот при любом исходе запроса. */
    suspend fun generate(ip: String, installation: Uuid, ids: List<Uuid>): GeneratedRecipe {
        if (ids.size !in 2..8 || ids.distinct().size != ids.size) invalidSelection("INVALID_COUNT", "Выберите 2–8 разных ингредиентов")
        try {
            val selected = repository.selection(ids)
            if (selected.size != ids.size) invalidSelection("UNKNOWN_INGREDIENT", "Ингредиент отсутствует в каталоге")
            return concurrency.withSlot(ip) {
                reserve(installation)
                val draft = provider.generate(selected)
                try {
                    validator.validate(draft, selected)
                } catch (_: IllegalArgumentException) {
                    invalidResult()
                } catch (_: NoSuchElementException) {
                    invalidResult()
                } catch (_: IllegalStateException) {
                    invalidResult()
                }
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
