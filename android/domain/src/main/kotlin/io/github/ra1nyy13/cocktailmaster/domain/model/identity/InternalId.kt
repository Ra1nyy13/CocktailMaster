package io.github.ra1nyy13.cocktailmaster.domain.model.identity

import java.util.Locale
import java.util.UUID

/** Каноническое представление UUID для поиска и сравнения внутри приложения. */
object InternalId {
    private val format = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

    /** Возвращает UUID в нижнем регистре или null при нарушении полного формата. */
    fun canonical(value: String): String? = value.takeIf(format::matches)?.lowercase(Locale.ROOT)

    /** Генерирует новый UUID для рецепта или строки состава. */
    fun generate(): String = UUID.randomUUID().toString()
}
