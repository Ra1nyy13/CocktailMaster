package support

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Управляемые часы с общей отметкой времени для всех представлений зоны. */
class MutableClock private constructor(private val time: Time, private val zoneId: ZoneId) : Clock() {
    /** Создаёт часы с фиксированной начальной датой UTC. */
    constructor(instant: Instant = Instant.parse("2026-01-01T23:59:30Z")) : this(Time(instant), ZoneOffset.UTC)

    /** Смещает время без реального ожидания. */
    fun advance(duration: Duration) {
        time.value = time.value.plus(duration)
    }

    /** Возвращает выбранную часовую зону. */
    override fun getZone(): ZoneId = zoneId

    /** Создаёт представление той же отметки времени в другой зоне. */
    override fun withZone(zone: ZoneId): Clock = MutableClock(time, zone)

    /** Возвращает текущую тестовую отметку времени. */
    override fun instant(): Instant = time.value

    /** Хранит общую отметку времени. */
    private class Time(var value: Instant)
}
