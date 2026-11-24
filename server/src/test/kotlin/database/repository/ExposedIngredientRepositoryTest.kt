package database.repository

import com.cocktailmaster.database.DatabaseMigrator
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.uuid.Uuid

/**
 * Интеграционные тесты чтения ингредиентов из PostgreSQL
 * через ExposedIngredientRepository.
 */
class ExposedIngredientRepositoryTest {

    private lateinit var dataSource: HikariDataSource
    private lateinit var repository: ExposedIngredientRepository

    private val limeId = Uuid.parse(
        "c456647a-1398-4236-97a8-57729a3ea065"
    )

    private val unknownId = Uuid.parse(
        "c456647a-1398-4236-97a8-57729a3ea000"
    )

    /**
     * Подготавливает подключение и репозиторий перед тестом.
     */
    @BeforeTest
    fun setUp() {
        val testDbUrl = requireNotNull(
            System.getenv("TEST_DB_URL")
        ) { "Не задана переменная TEST_DB_URL" }

        val config = HikariConfig().apply {
            jdbcUrl = testDbUrl
            username = requireNotNull(System.getenv("TEST_DB_USER"))
            password = requireNotNull(System.getenv("TEST_DB_PASSWORD"))
            maximumPoolSize = 2
        }

        val pool = HikariDataSource(config)

        try {
            DatabaseMigrator().migrate(pool)

            val database = Database.connect(pool)

            repository = ExposedIngredientRepository(database)
            dataSource = pool
        } catch (exception: Exception) {
            pool.close()
            throw exception
        }
    }

    /**
     * Освобождает соединения после теста.
     */
    @AfterTest
    fun tearDown() {
        if (::dataSource.isInitialized) {
            dataSource.close()
        }
    }

    /**
     * Проверяет получение всех начальных ингредиентов.
     */
    @Test
    fun getAllReturnsIngredients() = runBlocking {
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
    fun getByIdReturnsExistingIngredient() = runBlocking {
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
    fun getByIdReturnsNullForUnknownIngredient() = runBlocking {
        val ingredient = repository.getById(unknownId)

        assertNull(ingredient)
    }
}
