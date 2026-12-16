package io.github.ra1nyy13.cocktailmaster.domain.model.settings

// Последние сохраненные настройки внешнего вида. Значения по умолчанию используются для отсутствующих ключей.
data class AppSettings(
    val darkTheme: Boolean = true,
    val dynamicColors: Boolean = false,
)
