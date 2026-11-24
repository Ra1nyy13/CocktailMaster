package database.repository

import database.table.IngredientAllowedActionsTable
import database.table.IngredientCategoriesTable
import database.table.IngredientsTable
import domain.model.CatalogIngredient
import domain.model.CatalogPage
import domain.repository.IngredientRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.Connection
import kotlin.uuid.Uuid

class ExposedIngredientRepository(private val database: Database) : IngredientRepository {
    override suspend fun getPage(limit: Int, offset: Long): CatalogPage = withContext(Dispatchers.IO) {
        transaction(transactionIsolation = Connection.TRANSACTION_REPEATABLE_READ, db = database) {
            val ids = IngredientsTable.select(IngredientsTable.id)
                .orderBy(IngredientsTable.id).limit(limit).offset(offset)
                .map { it[IngredientsTable.id] }
            CatalogPage(load(ids), IngredientsTable.selectAll().count())
        }
    }

    override suspend fun getById(id: Uuid): CatalogIngredient? = withContext(Dispatchers.IO) {
        transaction(db = database) { load(listOf(id)).singleOrNull() }
    }

    private fun load(ids: List<Uuid>): List<CatalogIngredient> {
        if (ids.isEmpty()) return emptyList()
        return ((IngredientsTable innerJoin IngredientCategoriesTable) leftJoin IngredientAllowedActionsTable)
            .selectAll().where { IngredientsTable.id inList ids }
            .orderBy(IngredientsTable.id)
            .groupBy { it[IngredientsTable.id] }
            .map { (id, rows) ->
                val row = rows.first()
                CatalogIngredient(
                    id, row[IngredientsTable.name], row[IngredientsTable.categoryCode],
                    row[IngredientCategoriesTable.displayName], row[IngredientsTable.assetKey],
                    rows.mapNotNull { it.getOrNull(IngredientAllowedActionsTable.actionCode) }.toSet()
                )
            }
    }
}
