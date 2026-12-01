package service.limiter

import domain.error.GenerationRateLimited
import domain.error.GenerationUnavailable
import kotlinx.coroutines.runBlocking
import kotlin.test.*

/** Проверяет независимые условия выдачи слота и освобождение после ошибки. */
class GenerationConcurrencyLimiterTest {
    private val limiter = GenerationConcurrencyLimiter()

    /** Различает конфликт IP и занятость всех слотов. */
    @Test fun enforcesPersonalAndGlobalSlots() = runBlocking {
        limiter.withSlot("first") {
            assertEquals(5L, assertFailsWith<GenerationRateLimited> { limiter.withSlot("first") {} }.retryAfter)
            limiter.withSlot("second") {
                assertEquals(5L, assertFailsWith<GenerationUnavailable> { limiter.withSlot("third") {} }.retryAfter)
            }
        }
        assertEquals("available", limiter.withSlot("first") { "available" })
    }

    /** Успешный повтор возможен после исключения внутри слота. */
    @Test fun releasesSlotAfterFailure() = runBlocking {
        assertFailsWith<IllegalStateException> { limiter.withSlot("ip") { error("test") } }
        assertEquals("available", limiter.withSlot("ip") { "available" })
    }
}
