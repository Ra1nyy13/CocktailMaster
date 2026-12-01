package domain.repository

import java.time.LocalDate
import kotlin.uuid.Uuid

/** Хранилище атомарного резервирования общей и персональной суточных квот. */
fun interface GenerationQuotaRepository {
    /** Резервирует обе попытки или возвращает false без изменений счётчиков. */
    suspend fun tryReserve(installation: Uuid, date: LocalDate, serverLimit: Int, installationLimit: Int): Boolean
}
