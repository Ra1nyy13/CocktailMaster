package service.limiter

import domain.error.GenerationRateLimited
import java.time.Clock

/** Ограничивает частоту запросов в скользящем окне на IP и на сервер. */
class GenerationRateLimiter(private val clock: Clock = Clock.systemUTC()) {
    private val recent = mutableListOf<Pair<String, Long>>()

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
        if (blockedUntil != null) throw GenerationRateLimited((blockedUntil + 60_000 - now + 999) / 1000)
        recent.add(ip to now)
    }
}
