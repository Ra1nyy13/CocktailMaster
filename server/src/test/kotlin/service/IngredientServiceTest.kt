package service

import domain.model.IngredientFields
import domain.model.InvalidIngredientData
import kotlinx.coroutines.runBlocking
import support.FakeIngredientRepository
import kotlin.test.*
import kotlin.uuid.Uuid

/** Проверяет бизнес-правила и вызовы репозитория без подключения к БД. */
class IngredientServiceTest {
    private val repository = FakeIngredientRepository()
    private val service = IngredientService(repository)
    private val id = Uuid.random()
    private val fields = IngredientFields("Лайм", "FRUIT", null, listOf("ADD", "SLICE"))

    /** Проверяет причину отказа и отсутствие записи в репозиторий. */
    private fun rejected(input: IngredientFields, reason: String, field: String) = runBlocking {
        val creation = assertFailsWith<InvalidIngredientData> { service.create(id, input) }
        val update = assertFailsWith<InvalidIngredientData> { service.update(id, input) }
        for (error in listOf(creation, update)) {
            assertEquals(reason, error.reason)
            assertEquals(field, error.field)
        }
        assertTrue(repository.calls.isEmpty())
    }

    /** Проверяет непустое название. */
    @Test fun emptyName() = rejected(fields.copy(name = " "), "EMPTY_NAME", "name")

    /** Проверяет код категории. */
    @Test fun emptyCategory() = rejected(fields.copy(categoryCode = ""), "EMPTY_CATEGORY", "categoryCode")

    /** Проверяет значение ключа ресурса. */
    @Test fun emptyAssetKey() = rejected(fields.copy(assetKey = " "), "EMPTY_ASSET_KEY", "assetKey")

    /** Проверяет обязательность ADD. */
    @Test fun missingAdd() = rejected(fields.copy(allowedActions = listOf("SLICE")), "ADD_REQUIRED", "allowedActions")

    /** Проверяет уникальность действий. */
    @Test fun duplicateActions() = rejected(fields.copy(allowedActions = listOf("ADD", "ADD")), "DUPLICATE_ACTION", "allowedActions")

    /** Передаёт данные создания в репозиторий. */
    @Test fun createsIngredient() = runBlocking {
        assertEquals(id, service.create(id, fields).id)
        assertEquals(listOf<Any>("create", id, fields), repository.calls.single())
    }

    /** Передаёт данные замены и возвращает обновлённую запись. */
    @Test fun updatesIngredient() = runBlocking {
        repository.create(id, fields)
        val changed = fields.copy(name = "Лимон")
        assertEquals("Лимон", service.update(id, changed)?.name)
        assertEquals(listOf<Any>("update", id, changed), repository.calls.last())
    }

    /** Отказывает до обращения к репозиторию при невалидной замене. */
    @Test fun rejectsInvalidUpdate() = runBlocking {
        assertFailsWith<InvalidIngredientData> { service.update(id, fields.copy(name = "")) }
        assertTrue(repository.calls.isEmpty())
    }

    /** Передаёт limit и offset репозиторию. */
    @Test fun forwardsPagination() = runBlocking {
        repository.create(id, fields)
        val page = service.getPage(10, 1)
        assertTrue(page.items.isEmpty())
        assertEquals(1L, page.total)
        assertEquals(listOf<Any>("page", 10, 1L), repository.calls.last())
    }

    /** Возвращает найденную запись и null для неизвестного UUID. */
    @Test fun findsById() = runBlocking {
        assertEquals(repository.create(id, fields), service.getById(id))
        val unknown = Uuid.random()
        assertNull(service.getById(unknown))
        assertEquals(listOf<Any>("find", unknown), repository.calls.last())
    }

    /** Передаёт UUID и сохраняет результаты первого и повторного удаления. */
    @Test fun deletesById() = runBlocking {
        repository.create(id, fields)
        assertTrue(service.delete(id))
        assertFalse(service.delete(id))
        assertEquals(listOf<Any>("delete", id), repository.calls.last())
    }
}
