package domain.model

/** Объединяет изменяемые поля ингредиента. */
data class IngredientFields(
    val name: String,
    val categoryCode: String,
    val assetKey: String?,
    val allowedActions: List<String>
)

/** Содержит причину отказа в сохранении и имя поля. */
class InvalidIngredientData(val reason: String, val field: String, override val message: String) : RuntimeException()
/** Сообщает, что UUID уже занят существующим ингредиентом. */
class IngredientIdConflict : RuntimeException()
