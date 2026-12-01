package domain.model

/** Точное положительное количество в поддерживаемой единице. */
data class IngredientQuantity(val amount: Double, val unit: MeasurementUnit)

/** Единицы количества, доступные в рецепте. */
enum class MeasurementUnit { ML, L, G, PCS }
