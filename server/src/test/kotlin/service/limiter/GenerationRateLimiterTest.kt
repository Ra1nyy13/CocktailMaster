package service.limiter

import domain.error.GenerationRateLimited
import java.time.Duration
import support.MutableClock
import kotlin.test.*

/** Проверяет границы скользящего окна без ожидания. */
class GenerationRateLimiterTest {
    private val clock = MutableClock()
    private val limiter = GenerationRateLimiter(clock)

    /** Четвёртый запрос с IP блокируется с округлением интервала вверх. */
    @Test fun blocksFourthRequestPerIp() {
        repeat(3) { limiter.countRequest("same") }
        clock.advance(Duration.ofMillis(1550))
        assertEquals(59L, assertFailsWith<GenerationRateLimited> { limiter.countRequest("same") }.retryAfter)
    }

    /** Шестой запрос с другого IP блокируется общим лимитом. */
    @Test fun blocksSixthGlobalRequest() {
        repeat(5) { limiter.countRequest("ip-$it") }
        assertEquals(60L, assertFailsWith<GenerationRateLimited> { limiter.countRequest("new") }.retryAfter)
    }

    /** Выбирает позднее из двух ограничений и освобождает место ровно на границе окна. */
    @Test fun expiresOnlyOldestRequests() {
        repeat(2) { limiter.countRequest("other") }
        clock.advance(Duration.ofSeconds(10))
        repeat(3) { limiter.countRequest("same") }
        assertEquals(60L, assertFailsWith<GenerationRateLimited> { limiter.countRequest("same") }.retryAfter)
        assertEquals(50L, assertFailsWith<GenerationRateLimited> { limiter.countRequest("new") }.retryAfter)
        clock.advance(Duration.ofSeconds(50))
        limiter.countRequest("new")
        assertEquals(10L, assertFailsWith<GenerationRateLimited> { limiter.countRequest("same") }.retryAfter)
        clock.advance(Duration.ofSeconds(10))
        limiter.countRequest("same")
    }
}
