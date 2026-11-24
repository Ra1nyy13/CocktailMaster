
package com.cocktailmaster.config

/**
 * Хранит проверенную конфигурацию серверного приложения.
 *
 * Экземпляр создаётся через фабричный метод fromEnvironment().
 */
class ServerConfig private constructor(
    val dbUrl: String,
    val dbUser: String,
    val dbPassword: String,
    val adminToken: String,
    val generationEnabled: Boolean
) {
    companion object {

        /**
         * Создаёт конфигурацию из переменных окружения.
         *
         * @param environment источник переменных окружения.
         * По умолчанию используется окружение текущего процесса.
         * @return проверенная конфигурация сервера.
         * @throws IllegalArgumentException если настройки некорректны.
         */
        fun fromEnvironment(
            environment: Map<String, String> = System.getenv()
        ): ServerConfig {

            // Получаем обязательные параметры.
            // Метод requireEnv проверяет их самостоятельно.
            val url = requireEnv(environment, "DB_URL")
            val user = requireEnv(environment, "DB_USER")
            val password = requireEnv(environment, "DB_PASSWORD")
            val token = requireEnv(environment, "ADMIN_TOKEN")

            // Если переменная отсутствует, используем false.
            val generationRaw =
                environment["GENERATION_ENABLED"] ?: "false"

            // Некорректное значение не должно молча превращаться в false.
            val generation = generationRaw.toBooleanStrictOrNull()
                ?: throw IllegalArgumentException(
                    "GENERATION_ENABLED must be true or false"
                )

            // Создаём объект только после успешной проверки всех параметров.
            return ServerConfig(
                dbUrl = url,
                dbUser = user,
                dbPassword = password,
                adminToken = token,
                generationEnabled = generation
            )
        }

        /**
         * Возвращает обязательную непустую переменную окружения.
         *
         * @throws IllegalArgumentException если переменная
         * отсутствует или содержит только пробелы.
         */
        private fun requireEnv(
            environment: Map<String, String>,
            name: String
        ): String {

            // Проверяем существование переменной.
            val value = requireNotNull(environment[name]) {
                "$name is missing"
            }

            // Проверяем, что значение не пустое и не состоит из пробелов.
            require(value.isNotBlank()) {
                "$name must not be blank"
            }

            // Возвращаем проверенную строку.
            return value
        }
    }
}
