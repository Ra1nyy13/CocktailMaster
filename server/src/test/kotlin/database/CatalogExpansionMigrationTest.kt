package database

import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.FlywayException
import support.TestDatabaseConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Проверяет начальный каталог, обновление V3 и откат при коллизиях данных. */
class CatalogExpansionMigrationTest {
    @Test
    fun cleanDatabaseReceivesStableCatalogAndActions() = withDatabase { pool ->
        DatabaseMigrator().migrate(pool)

        assertEquals("Дополнения", categories(pool)["ADDITIVE"])
        val rows = ingredients(pool)
        assertEquals(
            mapOf(
                "water" to "06dfb410-3bd3-4c57-bac1-992a934dda68",
                "lime" to "c456647a-1398-4236-97a8-57729a3ea065",
                "mint" to "b16408e9-58db-47a7-bf0a-23aea7a95144",
                "gin" to "833c99c3-f2ff-5af4-b649-4e11b102346b",
                "vodka" to "85744048-a0ac-598a-a97a-b1efd976595d",
                "tonic" to "15bcf1de-0093-503f-80be-8a1652131fae",
                "rum" to "9b8480a8-4935-5016-801d-905104146f94",
                "whiskey" to "1603e1a9-99cf-5a7b-bcbd-8e95fbe7af72",
                "sugar" to "1d8ecdab-e9a9-5d01-90f4-ef0a0ed0aab2",
            ),
            rows.associate { it.key to it.id },
        )
        assertEquals(
            mapOf(
                "BASE" to setOf("water", "gin", "vodka", "tonic", "rum", "whiskey"),
                "FRUIT" to setOf("lime"),
                "HERB" to setOf("mint"),
                "SWEETENER" to setOf("sugar"),
            ),
            rows.groupBy { it.category }.mapValues { (_, entries) -> entries.map { it.key }.toSet() },
        )
        rows.forEach { row ->
            val actions = when (row.key) {
                "lime" -> "ADD,SLICE,SQUEEZE"
                "mint" -> "ADD,MUDDLE"
                else -> "ADD"
            }
            assertEquals(actions, row.actions, row.key)
        }
    }

    @Test
    fun upgradingV3PreservesIndependentIngredientsAndTheirActions() = withDatabase { pool ->
        flyway(pool, "3").migrate()
        execute(
            pool,
            """
            INSERT INTO ingredients VALUES ('eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee', 'Имбирь', 'HERB', 'ginger');
            INSERT INTO ingredient_allowed_actions VALUES ('eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee', 'SLICE');
            """.trimIndent(),
        )
        val old = ingredients(pool).single { it.key == "ginger" }

        DatabaseMigrator().migrate(pool)
        DatabaseMigrator().migrate(pool)

        val rows = ingredients(pool)
        assertEquals(10, rows.size)
        assertEquals(old, rows.single { it.key == "ginger" })
        assertEquals("5", flyway(pool).info().current().version.version)
    }

    @Test
    fun upgradingV4OnlyAddsTheCategory() = withDatabase { pool ->
        flyway(pool, "4").migrate()
        val before = ingredients(pool)
        val beforeCategories = categories(pool)
        DatabaseMigrator().migrate(pool)
        assertEquals("5", flyway(pool).info().current().version.version)
        assertEquals(before, ingredients(pool))
        assertEquals(beforeCategories + ("ADDITIVE" to "Дополнения"), categories(pool))
    }

    @Test
    fun upgradingV4PreservesConflictingCustomCategory() = withDatabase { pool ->
        flyway(pool, "4").migrate()
        execute(pool, "INSERT INTO ingredient_categories VALUES ('ADDITIVE', 'Своя категория')")
        val before = ingredients(pool)
        val beforeCategories = categories(pool)
        assertFailsWith<FlywayException> { DatabaseMigrator().migrate(pool) }
        assertEquals("4", flyway(pool).info().current().version.version)
        assertEquals(before, ingredients(pool))
        assertEquals(beforeCategories, categories(pool))
    }

    @Test
    fun rollsBackTheEntireUpgradeOnANameKeyOrUuidCollision() {
        val conflicts =
            listOf(
                "('eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee', '  ДЖИН  ', 'BASE', NULL)" to "conflicts with ingredient",
                "('eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee', 'Настойка', 'BASE', 'gin')" to "conflicts with ingredient",
                "('833c99c3-f2ff-5af4-b649-4e11b102346b', 'Вермут', 'BASE', 'vermouth')" to "already represents a different ingredient",
            )
        conflicts.forEach { (row, message) ->
            withDatabase { pool ->
                flyway(pool, "3").migrate()
                execute(pool, "INSERT INTO ingredients VALUES $row")
                val before = ingredients(pool)

                val failure = assertFailsWith<FlywayException> { DatabaseMigrator().migrate(pool) }

                assertTrue(failure.message.orEmpty().contains(message))
                assertEquals(before, ingredients(pool))
                assertEquals("3", flyway(pool).info().current().version.version)
                pool.connection.use { connection ->
                    connection.createStatement().use { statement ->
                        statement.executeQuery("SELECT count(*) FROM ingredient_categories WHERE code = 'SWEETENER'").use {
                            assertTrue(it.next())
                            assertEquals(0, it.getInt(1))
                        }
                    }
                }
            }
        }
    }

    private fun withDatabase(block: (HikariDataSource) -> Unit) {
        val database = TestDatabaseConfig.fromEnvironment()
        database.isolatedSchema { schema ->
            HikariDataSource(database.poolConfig(schema)).use(block)
        }
    }

    private fun flyway(pool: HikariDataSource, target: String = "latest") =
        Flyway.configure().dataSource(pool).locations("classpath:db/migration").target(target).load()

    private fun execute(pool: HikariDataSource, sql: String) {
        pool.connection.use { connection -> connection.createStatement().use { it.execute(sql) } }
    }

    private fun categories(pool: HikariDataSource): Map<String, String> =
        pool.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT code, display_name FROM ingredient_categories").use { result ->
                    buildMap { while (result.next()) put(result.getString(1), result.getString(2)) }
                }
            }
        }

    private fun ingredients(pool: HikariDataSource): List<IngredientRow> =
        pool.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery(
                    """
                    SELECT i.id, i.name, i.category_code, i.asset_key,
                        string_agg(a.action_code, ',' ORDER BY a.action_code) AS actions
                    FROM ingredients i
                    LEFT JOIN ingredient_allowed_actions a ON a.ingredient_id = i.id
                    GROUP BY i.id ORDER BY i.id
                    """.trimIndent(),
                ).use { result ->
                    buildList {
                        while (result.next()) {
                            add(
                                IngredientRow(
                                    result.getString("id"),
                                    result.getString("name"),
                                    result.getString("category_code"),
                                    result.getString("asset_key").orEmpty(),
                                    result.getString("actions").orEmpty(),
                                ),
                            )
                        }
                    }
                }
            }
        }

    private data class IngredientRow(
        val id: String,
        val name: String,
        val category: String,
        val key: String,
        val actions: String,
    )
}
