package service.limiter

import domain.error.GenerationRateLimited
import domain.error.GenerationUnavailable

/** Выдаёт не более одного слота на IP и двух слотов на сервер. */
class GenerationConcurrencyLimiter {
    private val active = mutableSetOf<String>()

    /** Выполняет операцию в слоте и освобождает его при возврате, исключении или отмене. */
    suspend fun <T> withSlot(ip: String, operation: suspend () -> T): T {
        synchronized(active) {
            if (ip in active) throw GenerationRateLimited(5)
            if (active.size >= 2) throw GenerationUnavailable(5)
            active.add(ip)
        }
        try {
            return operation()
        } finally {
            synchronized(active) { active.remove(ip) }
        }
    }
}
