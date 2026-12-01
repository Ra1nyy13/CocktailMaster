package database.repository

import database.DatabaseMigrator
import database.table.IngredientAllowedActionsTable
import domain.model.IngredientFields
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.assertTrue
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.uuid.Uuid
import support.TestDatabaseConfig

/**
 * Интеграционные тесты чтения ингредиентов из PostgreSQL
 * через ExposedIngredientRepository.
 */
class ExposedIngredientRepositoryTest {

    private val limeId = Uuid.parse(
        "c456647a-1398-4236-97a8-57729a3ea065"
    )

    private val unknownId = Uuid.parse(
        "c456647a-1398-4236-97a8-57729a3ea000"
    )

    /** Запускает тест на новой схеме с исходными данными. */
    private fun withRepository(test: suspend (ExposedIngredientRepository, Database) -> Unit) {
        val config = TestDatabaseConfig.fromEnvironment()
        config.isolatedSchema { schema ->
            HikariDataSource(config.poolConfig(schema)).use { pool ->
                DatabaseMigrator().migrate(pool)
                val db = Database.connect(pool)
                runBlocking { test(ExposedIngredientRepository(db), db) }
            }
        }
    }

    /**
     * Проверяет получение всех начальных ингредиентов.
     */
    @Test
    fun getAllReturnsIngredients() = withRepository { repository, _ ->
        val page = repository.getPage(1, 2)
        val ingredients = page.items
        assertEquals(3L, page.total)
        val empty = repository.getPage(1, 3)
        assertEquals(3L, empty.total)
        assertEquals(emptyList(), empty.items)

        assertEquals(1, ingredients.size)

        val lime = ingredients.single { it.name == "Лайм" }

        assertEquals(
            setOf("ADD", "SLICE", "SQUEEZE"),
            lime.allowedActions
        )
    }

    /**
     * Проверяет получение ингредиента по существующему UUID.
     */
    @Test
    fun getByIdReturnsExistingIngredient() = withRepository { repository, _ ->
        val ingredient = assertNotNull(
            repository.getById(limeId)
        )

        assertEquals("Лайм", ingredient.name)
        assertEquals("FRUIT", ingredient.categoryCode)
        assertEquals(
            setOf("ADD", "SLICE", "SQUEEZE"),
            ingredient.allowedActions
        )
    }

    /**
     * Проверяет отсутствие ингредиента по неизвестному UUID.
     */
    @Test
    fun getByIdReturnsNullForUnknownIngredient() = withRepository { repository, _ ->
        val ingredient = repository.getById(unknownId)

        assertNull(ingredient)
    }

    /** Проверяет каскадное удаление разрешений через настоящий внешний ключ. */
    @Test
    fun removesAllowedActions() = withRepository { repository, db ->
        val id = Uuid.random()
        repository.create(id, IngredientFields("Тест", "FRUIT", null, listOf("ADD", "SLICE")))
        /** Подсчитывает связи создаваемого ингредиента в PostgreSQL. */
        fun actions() = transaction(db) {
            IngredientAllowedActionsTable.selectAll().where { IngredientAllowedActionsTable.ingredientId eq id }.count()
        }
        assertEquals(2L, actions())
        assertTrue(repository.delete(id))
        assertEquals(0L, actions())
        assertNull(repository.getById(id))
    }
}
