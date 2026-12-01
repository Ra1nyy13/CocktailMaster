package service

import domain.error.*
import kotlinx.coroutines.*
import support.*
import java.time.LocalDate
import kotlin.test.*
import kotlin.uuid.Uuid

/** Проверяет координацию генерации только через тестовые реализации портов. */
class GenerationServiceTest {
    private val items = catalog(2)
    private val ids = items.map { it.id }
    private val selection = FakeCatalogSelectionRepository(items)
    private val quotas = FakeGenerationQuotaRepository()
    private val provider = FakeRecipeProvider()
    private val clock = MutableClock()
    private val installation = Uuid.random()

    /** Собирает сервис без HTTP и БД. */
    private fun service(provider: RecipeProvider = this.provider) = GenerationService(selection, quotas, provider, clock)

    /** Возвращает рецепт и резервирует обе квоты на текущую дату UTC. */
    @Test fun succeeds() = runBlocking {
        val recipe = service().generate("ip", installation, ids)
        assertEquals(items.map { it.id }, recipe.ingredients.map { it.catalogId })
        assertEquals(listOf(ids), selection.requests)
        assertEquals(listOf(items), provider.requests)
        assertEquals(FakeGenerationQuotaRepository.Reservation(installation, LocalDate.parse("2026-01-01"), 50, 5),
            quotas.requests.single())
    }

    /** Отклоняет один, девять или два одинаковых UUID до доступа к каталогу. */
    @Test fun rejectsInvalidCountOrDuplicates() = runBlocking {
        for (invalid in listOf(ids.take(1), List(9) { Uuid.random() }, listOf(ids.first(), ids.first()))) {
            val error = assertFailsWith<InvalidIngredientSelection> { service().generate("ip", installation, invalid) }
            assertEquals("INVALID_COUNT", error.reason)
        }
        assertTrue(selection.requests.isEmpty())
        assertTrue(quotas.requests.isEmpty())
        assertTrue(provider.requests.isEmpty())
    }

    /** Отклоняет UUID, отсутствующий в снимке каталога. */
    @Test fun rejectsUnknownIngredient() = runBlocking {
        val error = assertFailsWith<InvalidIngredientSelection> {
            service().generate("ip", installation, listOf(ids.first(), Uuid.random()))
        }
        assertEquals("UNKNOWN_INGREDIENT", error.reason)
        assertTrue(quotas.requests.isEmpty())
        assertTrue(provider.requests.isEmpty())
    }

    /** По отказу БД вычисляет Retry-After до полуночи и не вызывает провайдера. */
    @Test fun rejectsExhaustedQuota() = runBlocking {
        quotas.allowed = false
        val error = assertFailsWith<GenerationRateLimited> { service().generate("ip", installation, ids) }
        assertEquals(30L, error.retryAfter)
        assertTrue(provider.requests.isEmpty())
    }

    /** Обязательно валидирует результат любого провайдера. */
    @Test fun rejectsInvalidDraft() = runBlocking {
        val fake = FakeRecipeProvider { recipeDraft(it).copy(steps = emptyList()) }
        assertFailsWith<InvalidGenerationResult> { service(fake).generate("ip", installation, ids) }
        assertEquals(1, fake.requests.size)
        assertEquals(1, quotas.requests.size)
    }

    /** Передаёт ошибку внешнего источника и освобождает тот же IP. */
    @Test fun releasesSlotAfterProviderError() = runBlocking {
        var shouldFail = true
        val fake = FakeRecipeProvider {
            if (shouldFail) throw GenerationUnavailable()
            recipeDraft(it)
        }
        val service = service(fake)
        assertFailsWith<GenerationUnavailable> { service.generate("ip", installation, ids) }
        shouldFail = false
        assertEquals(2, service.generate("ip", installation, ids).ingredients.size)
    }

    /** Отмена уходит вызывающей корутине, а слот становится доступен для следующего запроса. */
    @Test fun releasesSlotOnCancellation() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        var paused = true
        val fake = FakeRecipeProvider {
            if (paused) {
                entered.complete(Unit)
                awaitCancellation()
            }
            recipeDraft(it)
        }
        val service = service(fake)
        val job = async { service.generate("ip", installation, ids) }
        entered.await()
        job.cancel()
        assertFailsWith<CancellationException> { job.await() }
        paused = false
        assertEquals(2, service.generate("ip", installation, ids).ingredients.size)
    }
}
