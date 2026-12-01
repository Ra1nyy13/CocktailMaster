package database.repository

import database.DatabaseMigrator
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
    private fun withRepository(test: suspend (ExposedIngredientRepository) -> Unit) {
        val config = TestDatabaseConfig.fromEnvironment()
        config.isolatedSchema { schema ->
            HikariDataSource(config.poolConfig(schema)).use { pool ->
                DatabaseMigrator().migrate(pool)
                runBlocking { test(ExposedIngredientRepository(Database.connect(pool))) }
            }
        }
    }

    /**
     * Проверяет получение всех начальных ингредиентов.
     */
    @Test
    fun getAllReturnsIngredients() = withRepository { repository ->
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
    fun getByIdReturnsExistingIngredient() = withRepository { repository ->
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
    fun getByIdReturnsNullForUnknownIngredient() = withRepository { repository ->
        val ingredient = repository.getById(unknownId)

        assertNull(ingredient)
    }
}
