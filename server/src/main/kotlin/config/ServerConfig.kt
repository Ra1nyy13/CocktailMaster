
package config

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
    val renderProxy: Boolean,
    val geminiKey: String?,
    val geminiModel: String?,
    val generationEnabled: Boolean
) {
    /** Читает и проверяет параметры запуска сервера. */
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
            val url = environment["DB_URL"]?.takeIf { it.isNotBlank() } ?: if ("DB_HOST" in environment) {
                "jdbc:postgresql://${requireEnv(environment, "DB_HOST")}:${requireEnv(environment, "DB_PORT")}/${requireEnv(environment, "DB_NAME")}"
            } else requireEnv(environment, "DB_URL")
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
                renderProxy = environment["RENDER"] == "true",
                geminiKey = if (generation) requireEnv(environment, "GEMINI_API_KEY") else null,
                geminiModel = if (generation) requireEnv(environment, "GEMINI_MODEL") else null,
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
