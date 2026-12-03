package io.github.ra1nyy13.cocktailmaster.domain.validation

/** Ошибка входных данных операции, пригодная для привязки к полю. */
sealed interface ValidationIssue

/** Ошибки выбора ингредиентов, запроса поиска и идентификатора операции. */
sealed interface InputValidationError : ValidationIssue {
    /** Ожидается полный формат внутреннего UUID. */
    data object InvalidInternalId : InputValidationError

    /** У внешнего рецепта отсутствует идентификатор. */
    data object BlankExternalId : InputValidationError

    /** В строке поиска нет содержательных символов. */
    data object BlankQuery : InputValidationError

    /** Сервер отклонил параметры запроса. */
    data object InvalidServerRequest : InputValidationError

    /** Сервер отклонил выбор ингредиентов без привязки к конкретной строке. */
    data object InvalidIngredientSelection : InputValidationError

    /** Выбранный ингредиент исчез из каталога, с доступной привязкой к исходному запросу. */
    data class UnknownSelectedIngredient(
        val index: Int? = null,
        val ingredientId: String? = null,
    ) : InputValidationError

    /** Количество выбранных ингредиентов выходит за пределы 2–8. */
    data class InvalidSelectionSize(
        val count: Int,
    ) : InputValidationError

    /** Выбранный элемент по индексу содержит невалидный UUID. */
    data class InvalidSelectedId(
        val index: Int,
    ) : InputValidationError

    /** Выбранный элемент повторяет UUID более раннего элемента. */
    data class DuplicateSelectedId(
        val index: Int,
    ) : InputValidationError
}
