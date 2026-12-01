package domain.error

/** Отказ при выборе ингредиентов, резервировании или получении рецепта. */
sealed class GenerationError(message: String, val retryAfter: Long? = null, cause: Throwable? = null) :
    RuntimeException(message, cause)

/** Выбор не удовлетворяет требованиям к составу запроса. */
class InvalidIngredientSelection(val reason: String, message: String) : GenerationError(message)

/** Исчерпан лимит либо уже есть активный запрос с этого IP. */
class GenerationRateLimited(retryAfter: Long) :
    GenerationError("Достигнут лимит генерации", retryAfter.coerceAtLeast(1))

/** Провайдер вернул непригодный ответ или рецепт нарушает правила каталога. */
class InvalidGenerationResult : GenerationError("Некорректный рецепт провайдера")

/** Генерация временно или конфигурационно недоступна. */
class GenerationUnavailable(retryAfter: Long? = null, cause: Throwable? = null) :
    GenerationError("Генерация недоступна", retryAfter, cause)

/** Истекло время ожидания результата генерации. */
class GenerationTimeout : GenerationError("Истекло время ожидания рецепта")
