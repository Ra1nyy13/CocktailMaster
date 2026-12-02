package io.github.ra1nyy13.cocktailmaster.domain.model.ingredient

import java.math.BigDecimal

/** Мера, известная для строки ингредиента. */
sealed interface IngredientQuantity {
    /** Точное количество в фиксированной единице. Положительность проверяет валидатор. */
    data class Measured(
        val amount: BigDecimal,
        val unit: MeasurementUnit,
    ) : IngredientQuantity

    /** Оригинальная текстовая мера внешнего рецепта. */
    data class OriginalText(
        val text: String,
    ) : IngredientQuantity

    /** Количество отсутствует в источнике. */
    data object Unknown : IngredientQuantity
}

/** Поддерживаемые единицы числовых количеств. */
enum class MeasurementUnit { ML, L, G, PCS }

/** Действия со строкой ингредиента, согласованные с серверным контрактом. */
enum class IngredientAction { ADD, MUDDLE, SQUEEZE, SLICE }

/** Учитывает точное числовое значение, единицу и исходную текстовую меру. */
fun IngredientQuantity.sameMeasureAs(other: IngredientQuantity): Boolean =
    if (this is IngredientQuantity.Measured && other is IngredientQuantity.Measured) {
        unit == other.unit && amount.compareTo(other.amount) == 0
    } else {
        this == other
    }
