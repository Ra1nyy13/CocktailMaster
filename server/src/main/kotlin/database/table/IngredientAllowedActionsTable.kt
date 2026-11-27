package database.table

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table

/** Описывает связь ингредиента с разрешённым действием. */
object IngredientAllowedActionsTable : Table("ingredient_allowed_actions") {
    val ingredientId = reference(
        name = "ingredient_id",
        refColumn = IngredientsTable.id,
        onDelete = ReferenceOption.CASCADE,
        onUpdate = ReferenceOption.RESTRICT,
        fkName = "fk_ingredient_id"
    )
    val actionCode = reference(
        name = "action_code",
        refColumn = IngredientActionsTable.code,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.RESTRICT,
        fkName = "fk_action_code"
    )

    override val primaryKey = PrimaryKey(ingredientId, actionCode)
}
