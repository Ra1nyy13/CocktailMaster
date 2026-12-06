package io.github.ra1nyy13.cocktailmaster.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ra1nyy13.cocktailmaster.data.repository.SavedRecipeRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeWriteStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
internal class RecipeMigrationTest {
    @get:Rule
    val migration = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), CocktailDatabase::class.java)

    private val databaseName = "room-instrumented-${UUID.randomUUID()}.db"

    @After
    fun deleteTestDatabase() {
        context().deleteDatabase(databaseName)
    }

    @Test
    fun migratesFromRealV1AndRetainsReadWriteAndExactSnapshots() =
        runBlocking {
            val originals = RecipeSource.entries.mapIndexed { index, source -> storedSample(source, storedId(index + 1)) }
            migration.createDatabase(databaseName, 1).use { sqlite ->
                originals.forEach { sqlite.insertV1(it.toStoredRecipe()) }
            }
            migration.runMigrationsAndValidate(databaseName, 2, true, MIGRATION_1_2).use(::checkV2)
            withDatabase { database ->
                val repository = SavedRecipeRepositoryImpl(database, database.recipeDao())
                for (recipe in originals) {
                    assertEquals(recipe, repository.getById(recipe.id.lowercase()).value())
                }
                val original = originals.first { it.source == RecipeSource.GEMINI }
                val edited = original.copy(name = "После миграции")
                assertEquals(RecipeWriteStatus.UPDATED, repository.update(edited, original).value())
                assertEquals(edited, repository.getById(original.id).value())
                assertTrue(repository.deleteById(original.id).value())
                assertNull(repository.getById(original.id).value())
                val created = storedSample(RecipeSource.MANUAL, storedId(9))
                assertEquals(CreateRecipeResult.Created(created), repository.createIfAbsent(created).value())
                assertEquals(created, repository.getById(created.id).value())
            }
        }

    @Test
    fun createsFreshV2AndPersistsAcrossReopen() =
        runBlocking {
            val recipe = storedSample(RecipeSource.GEMINI)
            withDatabase { database ->
                checkV2(database.openHelper.readableDatabase)
                val repository = SavedRecipeRepositoryImpl(database, database.recipeDao())
                repository.createIfAbsent(recipe).value()
            }
            withDatabase { database ->
                val repository = SavedRecipeRepositoryImpl(database, database.recipeDao())
                assertEquals(recipe, repository.getById(recipe.id).value())
            }
        }

    private fun open(): CocktailDatabase =
        Room
            .databaseBuilder(context(), CocktailDatabase::class.java, databaseName)
            .addMigrations(MIGRATION_1_2)
            .build()

    private suspend fun withDatabase(block: suspend (CocktailDatabase) -> Unit) {
        val database = open()
        try {
            block(database)
        } finally {
            database.close()
        }
    }

    private fun checkV2(database: SupportSQLiteDatabase) {
        assertEquals(2, database.version)
        database.query("PRAGMA index_xinfo('index_recipes_saved_at_id')").use { cursor ->
            val name = cursor.getColumnIndexOrThrow("name")
            val direction = cursor.getColumnIndexOrThrow("desc")
            val collation = cursor.getColumnIndexOrThrow("coll")
            assertTrue(cursor.moveToNext())
            assertEquals("saved_at", cursor.getString(name))
            assertEquals(1, cursor.getInt(direction))
            assertTrue(cursor.moveToNext())
            assertEquals("id", cursor.getString(name))
            assertEquals(0, cursor.getInt(direction))
            assertEquals("NOCASE", cursor.getString(collation))
        }
    }

    private fun SupportSQLiteDatabase.insertV1(aggregate: RecipeWithDetails) {
        with(aggregate.recipe) {
            execSQL(
                "INSERT INTO recipes (id, name, source, source_recipe_id, instructions, method, plan_type, saved_at, image_url) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf(id, name, source, sourceRecipeId, instructions, method, planType, savedAt, imageUrl),
            )
        }
        for (row in aggregate.ingredients) {
            with(row) {
                execSQL(
                    "INSERT INTO recipe_ingredients " +
                        "(recipe_id, id, position, catalog_id, name, origin, quantity_type, amount, unit, original_text) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    arrayOf(recipeId, id, position, catalogId, name, origin, quantityType, amount, unit, originalText),
                )
            }
        }
        for (step in aggregate.steps) {
            with(step) {
                execSQL(
                    "INSERT INTO preparation_steps " +
                        "(recipe_id, position, step_type, recipe_ingredient_id, action, mixing_method) VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf(recipeId, position, stepType, recipeIngredientId, action, mixingMethod),
                )
            }
        }
    }
}
