package service.limiter

import application.rateLimited
import application.unavailable

/** Выдаёт не более одного слота на IP и двух слотов на сервер. */
class GenerationConcurrencyLimiter {
    private val active = mutableSetOf<String>()

    /** Выполняет операцию в слоте и освобождает его при возврате, исключении или отмене. */
    suspend fun <T> withSlot(ip: String, operation: suspend () -> T): T {
        synchronized(active) {
            if (ip in active) rateLimited(5)
            if (active.size >= 2) unavailable(5)
            active.add(ip)
        }
        try {
            return operation()
        } finally {
            synchronized(active) { active.remove(ip) }
        }
    }
}
