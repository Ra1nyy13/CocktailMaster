package com.cocktailmaster.database.repository

import com.cocktailmaster.database.table.IngredientAllowedActionsTable
import com.cocktailmaster.database.table.IngredientsTable
import com.cocktailmaster.domain.model.CatalogIngredient
import com.cocktailmaster.domain.repository.IngredientRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.uuid.Uuid

class ExposedIngredientRepository(
    private val database: Database
): IngredientRepository {
    override suspend fun getAll(): List<CatalogIngredient> {
        return withContext(Dispatchers.IO) {
            transaction(db = database) {

                val rows = (IngredientsTable innerJoin IngredientAllowedActionsTable)
                    .selectAll()
                    .toList()

                val grouped = rows.groupBy {
                    it[IngredientsTable.id]
                }

                grouped.map { (id, ingredientRows) ->
                    val row = ingredientRows.first()

                    val actions = ingredientRows.map {
                        it[IngredientAllowedActionsTable.actionCode]
                    }.toSet()

                    CatalogIngredient(
                        id = id,
                        name = row[IngredientsTable.name],
                        categoryCode = row[IngredientsTable.categoryCode],
                        assetKey = row[IngredientsTable.assetKey],
                        allowedActions = actions
                    )
                }
            }
        }
    }

    override suspend fun getById(id: Uuid): CatalogIngredient? {
        return withContext(Dispatchers.IO) {
            transaction(db = database) {
                val row = IngredientsTable.selectAll()
                    .where{ IngredientsTable.id eq id }
                    .singleOrNull()
                    ?: return@transaction null

                val actions = IngredientAllowedActionsTable
                    .selectAll()
                    .where { IngredientAllowedActionsTable.ingredientId eq id }
                    .map {
                        it[IngredientAllowedActionsTable.actionCode]
                    }
                    .toSet()

                CatalogIngredient(
                    id = row[IngredientsTable.id],
                    name = row[IngredientsTable.name],
                    categoryCode = row[IngredientsTable.categoryCode],
                    assetKey = row[IngredientsTable.assetKey],
                    allowedActions = actions
                )
            }
        }
    }
}