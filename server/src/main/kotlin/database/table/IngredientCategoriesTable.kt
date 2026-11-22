package com.cocktailmaster.database.table

import org.jetbrains.exposed.v1.core.Table

/**
 * Описывает таблицу категорий ингредиентов.
 */
object IngredientCategoriesTable: Table("ingredient_categories") {
    val code = text("code")
    val displayName = text("display_name")

    override val primaryKey = PrimaryKey(code)
}