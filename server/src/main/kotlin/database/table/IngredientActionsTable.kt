package com.cocktailmaster.database.table

import org.jetbrains.exposed.v1.core.Table

/**
 * Описывает таблицу возможных действий с ингредиентами.
 */
object IngredientActionsTable: Table("ingredient_actions"){
    val code = text("code")
    val displayName = text("display_name")

    override val primaryKey = PrimaryKey(code)
}