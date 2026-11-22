package com.cocktailmaster.database.table

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table

object IngredientsTable : Table("ingredients") {
    val id = uuid("id")
    val name = text("name")
    val categoryCode = reference(
        name = "category_code",
        refColumn = IngredientCategoriesTable.code,
        onDelete = ReferenceOption.RESTRICT,
        onUpdate = ReferenceOption.RESTRICT,
        fkName = "fk_category_code"
    )
    val assetKey = text("asset_key").nullable()

    override val primaryKey = PrimaryKey(id)
}