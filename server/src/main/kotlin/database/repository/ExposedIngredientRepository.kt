package database.repository

import database.table.IngredientAllowedActionsTable
import database.table.IngredientCategoriesTable
import database.table.IngredientsTable
import database.table.IngredientActionsTable
import domain.model.InvalidIngredientData
import domain.model.IngredientIdConflict
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.insert
import domain.error.GenerationUnavailable
import domain.model.CatalogIngredient
import domain.model.CatalogPage
import domain.model.IngredientFields
import domain.repository.IngredientRepository
import domain.repository.CatalogSelectionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.Connection
import java.sql.SQLException
import kotlin.uuid.Uuid

/** Выполняет транзакционные операции каталога через Exposed. */
class ExposedIngredientRepository(private val database: Database) : IngredientRepository, CatalogSelectionRepository {
    /** Возвращает страницу и размер каталога в одном снимке PostgreSQL. */
    override suspend fun getPage(limit: Int, offset: Long): CatalogPage = withContext(Dispatchers.IO) {
        transaction(transactionIsolation = Connection.TRANSACTION_REPEATABLE_READ, db = database) {
            val ids = IngredientsTable.select(IngredientsTable.id)
                .orderBy(IngredientsTable.id).limit(limit).offset(offset)
                .map { it[IngredientsTable.id] }
            CatalogPage(load(ids), IngredientsTable.selectAll().count())
        }
    }

    /** Читает ингредиент вместе с категорией и действиями по UUID. */
    override suspend fun getById(id: Uuid): CatalogIngredient? = withContext(Dispatchers.IO) {
        transaction(db = database) { load(listOf(id)).singleOrNull() }
    }

    /** Сохраняет ингредиент и разрешения одной транзакцией, сообщает о конфликте UUID. */
    override suspend fun create(id: Uuid, fields: IngredientFields): CatalogIngredient = withContext(Dispatchers.IO) {
        transaction(db = database) {
            validateReferences(fields)
            val inserted = IngredientsTable.insertIgnore {
                it[IngredientsTable.id] = id
                it[name] = fields.name
                it[categoryCode] = fields.categoryCode
                it[assetKey] = fields.assetKey
            }
            if (inserted.insertedCount == 0) throw IngredientIdConflict()
            insertActions(id, fields.allowedActions)
            load(listOf(id)).single()
        }
    }

    /** Полностью заменяет поля и разрешения одной транзакцией, возвращает null при отсутствии записи. */
    override suspend fun update(id: Uuid, fields: IngredientFields): CatalogIngredient? = withContext(Dispatchers.IO) {
        transaction(db = database) {
            validateReferences(fields)
            val updated = IngredientsTable.update({ IngredientsTable.id eq id }) {
                it[name] = fields.name
                it[categoryCode] = fields.categoryCode
                it[assetKey] = fields.assetKey
            }
            if (updated == 0) return@transaction null
            IngredientAllowedActionsTable.deleteWhere { ingredientId eq id }
            insertActions(id, fields.allowedActions)
            load(listOf(id)).single()
        }
    }

    /** Удаляет ингредиент вместе с разрешениями, возвращает признак удаления. */
    override suspend fun delete(id: Uuid): Boolean = withContext(Dispatchers.IO) {
        transaction(db = database) {
            IngredientsTable.deleteWhere { IngredientsTable.id eq id } > 0
        }
    }

    /** Проверяет существование категории и всех указанных действий. */
    private fun validateReferences(fields: IngredientFields) {
        val categoryExists = !IngredientCategoriesTable.selectAll()
            .where { IngredientCategoriesTable.code eq fields.categoryCode }.empty()
        val actionCount = IngredientActionsTable.selectAll()
            .where { IngredientActionsTable.code inList fields.allowedActions }.count()
        if (!categoryExists) throw InvalidIngredientData("UNKNOWN_CATEGORY", "categoryCode", "Категория не найдена")
        if (actionCount != fields.allowedActions.size.toLong()) throw InvalidIngredientData("UNKNOWN_ACTION", "allowedActions", "Неизвестное действие")
    }

    /** Добавляет разрешения внутри транзакции создания или замены. */
    private fun insertActions(id: Uuid, actions: List<String>) {
        for (action in actions) {
            IngredientAllowedActionsTable.insert {
                it[ingredientId] = id
                it[actionCode] = action
            }
        }
    }

    /** Загружает снимок выбранных ингредиентов одним SQL-запросом. */
    override suspend fun selection(ids: List<Uuid>) = withContext(Dispatchers.IO) {
        try {
            transaction(db = database) { load(ids) }
        } catch (failure: SQLException) {
            throw GenerationUnavailable(cause = failure)
        }
    }

    /** Собирает строки соединённых таблиц в доменные объекты. */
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
