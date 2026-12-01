package support

import domain.model.CatalogIngredient
import domain.model.CatalogPage
import domain.model.IngredientFields
import domain.model.IngredientIdConflict
import domain.repository.IngredientRepository
import kotlin.uuid.Uuid

/** Репозиторий в памяти с журналом переданных аргументов. */
class FakeIngredientRepository : IngredientRepository {
    private val items = linkedMapOf<Uuid, CatalogIngredient>()
    val calls = mutableListOf<List<Any>>()

    /** Записывает команду и добавляет ингредиент. */
    override suspend fun create(id: Uuid, fields: IngredientFields): CatalogIngredient {
        calls += listOf("create", id, fields)
        if (id in items) throw IngredientIdConflict()
        return save(id, fields)
    }

    /** Заменяет существующую запись. */
    override suspend fun update(id: Uuid, fields: IngredientFields): CatalogIngredient? {
        calls += listOf("update", id, fields)
        return if (id in items) save(id, fields) else null
    }

    /** Удаляет запись и возвращает признак удаления. */
    override suspend fun delete(id: Uuid): Boolean {
        calls += listOf("delete", id)
        return items.remove(id) != null
    }

    /** Возвращает страницу нашего тестового каталога. */
    override suspend fun getPage(limit: Int, offset: Long): CatalogPage {
        calls += listOf("page", limit, offset)
        return CatalogPage(items.values.drop(offset.coerceAtMost(items.size.toLong()).toInt()).take(limit), items.size.toLong())
    }

    /** Возвращает запись по UUID. */
    override suspend fun getById(id: Uuid): CatalogIngredient? {
        calls += listOf("find", id)
        return items[id]
    }

    /** Сохраняет значения, переданные сервисом. */
    private fun save(id: Uuid, fields: IngredientFields): CatalogIngredient =
        CatalogIngredient(id, fields.name, fields.categoryCode, "Категория", fields.assetKey, fields.allowedActions.toSet())
            .also { items[id] = it }
}
