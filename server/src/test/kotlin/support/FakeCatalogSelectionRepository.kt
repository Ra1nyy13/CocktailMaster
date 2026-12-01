package support

import domain.model.CatalogIngredient
import domain.repository.CatalogSelectionRepository
import kotlin.uuid.Uuid

/** Возвращает найденные записи и фиксирует обращения к каталогу. */
class FakeCatalogSelectionRepository(private val items: List<CatalogIngredient>) : CatalogSelectionRepository {
    val requests = mutableListOf<List<Uuid>>()

    /** Выбирает только переданные UUID. */
    override suspend fun selection(ids: List<Uuid>): List<CatalogIngredient> {
        requests.add(ids)
        return items.filter { it.id in ids }
    }
}
