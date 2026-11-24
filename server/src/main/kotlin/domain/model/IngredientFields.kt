package domain.model

data class IngredientFields(
    val name: String,
    val categoryCode: String,
    val assetKey: String?,
    val allowedActions: List<String>
)

class InvalidIngredientData : RuntimeException()
class IngredientIdConflict : RuntimeException()
