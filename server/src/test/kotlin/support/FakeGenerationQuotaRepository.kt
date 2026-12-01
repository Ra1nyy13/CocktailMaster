package support

import domain.repository.GenerationQuotaRepository
import java.time.LocalDate
import kotlin.uuid.Uuid

/** Фиксирует параметры резервирования и возвращает настроенный результат. */
class FakeGenerationQuotaRepository(var allowed: Boolean = true) : GenerationQuotaRepository {
    val requests = mutableListOf<Reservation>()

    /** Параметры, которые координирующий сервис передал хранилищу. */
    data class Reservation(val installation: Uuid, val date: LocalDate, val serverLimit: Int, val installationLimit: Int)

    /** Записывает обращение без доступа к PostgreSQL. */
    override suspend fun tryReserve(installation: Uuid, date: LocalDate, serverLimit: Int, installationLimit: Int): Boolean {
        requests.add(Reservation(installation, date, serverLimit, installationLimit))
        return allowed
    }
}
