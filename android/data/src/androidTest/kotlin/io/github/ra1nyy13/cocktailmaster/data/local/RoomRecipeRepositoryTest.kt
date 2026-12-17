package io.github.ra1nyy13.cocktailmaster.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.ra1nyy13.cocktailmaster.data.repository.SavedRecipeRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.DeleteRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEdits
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeWriteStatus
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.UpdateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.repository.CocktailCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.AddToFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.CreateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.DeleteRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.ObserveFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.UpdateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
internal class RoomRecipeRepositoryTest {
    private lateinit var database: CocktailDatabase
    private lateinit var repository: SavedRecipeRepositoryImpl

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(context(), CocktailDatabase::class.java).build()
        repository = SavedRecipeRepositoryImpl(database, database.recipeDao())
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun roundTripsAllSourcesAndDeletesCascadingRows() =
        runBlocking {
            for ((index, source) in RecipeSource.entries.withIndex()) {
                val recipe = storedSample(source, storedId(index + 1))
                assertNull(repository.getById(recipe.id).value())
                assertEquals(CreateRecipeResult.Created(recipe), repository.createIfAbsent(recipe).value())
                assertEquals(recipe, repository.getById(recipe.id.lowercase()).value())
                assertTrue(repository.deleteById(recipe.id.lowercase()).value())
                assertFalse(repository.deleteById(recipe.id).value())
                assertEquals(RecipeWriteStatus.MISSING, repository.update(recipe, recipe).value())
                assertTableCounts(0, 0, 0)
            }
        }

    @Test
    fun matchesForeignKeysRegardlessOfCaseAndKeepsOriginalIds() =
        runBlocking {
            val recipe = storedSample(RecipeSource.GEMINI)
            repository.createIfAbsent(recipe).value()
            val sqlite = database.openHelper.writableDatabase
            sqlite.execSQL("UPDATE recipe_ingredients SET recipe_id = lower(recipe_id)")
            sqlite.execSQL("UPDATE preparation_steps SET recipe_id = lower(recipe_id)")
            assertEquals(recipe, repository.getById(recipe.id).value())
            repository.observeAll().test { assertEquals(listOf(recipe), awaitItem().value()) }
            assertTrue(repository.deleteById(recipe.id.lowercase()).value())
            assertTableCounts(0, 0, 0)
        }

    @Test
    fun enforcesSqliteIdentityIndexesAndForeignKeys() =
        runBlocking {
            val recipe = storedSample(RecipeSource.THECOCKTAILDB)
            repository.createIfAbsent(recipe).value()
            val second = storedSample(id = storedId(2))
            repository.createIfAbsent(second).value()
            val sqlite = database.openHelper.writableDatabase
            assertThrows(SQLiteConstraintException::class.java) {
                sqlite.execSQL("UPDATE recipes SET id = ? WHERE id = ?", arrayOf(recipe.id.lowercase(), second.id))
            }
            assertThrows(SQLiteConstraintException::class.java) {
                sqlite.execSQL(
                    "UPDATE recipes SET source = 'THECOCKTAILDB', source_recipe_id = ? WHERE id = ?",
                    arrayOf("Drink-ID", second.id),
                )
            }
            assertThrows(SQLiteConstraintException::class.java) {
                sqlite.execSQL("UPDATE recipe_ingredients SET position = 1 WHERE recipe_id = ? AND position = 0", arrayOf(recipe.id))
            }
            assertThrows(SQLiteConstraintException::class.java) {
                sqlite.execSQL(
                    "UPDATE recipe_ingredients SET id = ? WHERE recipe_id = ? AND position = 0",
                    arrayOf(recipe.ingredients[1].id.lowercase(), recipe.id),
                )
            }
            assertThrows(SQLiteConstraintException::class.java) {
                sqlite.execSQL("UPDATE recipe_ingredients SET recipe_id = ? WHERE recipe_id = ?", arrayOf(storedId(99), recipe.id))
            }
            assertThrows(SQLiteConstraintException::class.java) {
                sqlite.execSQL(
                    "INSERT INTO preparation_steps VALUES (?, 0, 'INGREDIENT', ?, 'ADD', NULL)",
                    arrayOf(second.id, storedId(999)),
                )
            }
            val rowFromFirstOnly = storedId(42)
            sqlite.execSQL(
                "UPDATE recipe_ingredients SET id = ? WHERE recipe_id = ? AND position = 0",
                arrayOf(rowFromFirstOnly, recipe.id),
            )
            assertThrows(SQLiteConstraintException::class.java) {
                sqlite.execSQL(
                    "INSERT INTO preparation_steps VALUES (?, 0, 'INGREDIENT', ?, 'ADD', NULL)",
                    arrayOf(second.id, rowFromFirstOnly.lowercase()),
                )
            }
            assertTableCounts(2, 4, 0)
        }

    @Test
    fun externalIdentityTakesPrecedenceAndKeepsUpdatedCopy() =
        runBlocking {
            val external = storedSample(RecipeSource.THECOCKTAILDB)
            val conflicting = storedSample(id = storedId(2))
            repository.createIfAbsent(external).value()
            repository.createIfAbsent(conflicting).value()
            val edited = external.copy(name = "Локальное имя")
            assertEquals(RecipeWriteStatus.UPDATED, repository.update(edited, external).value())
            val repeated = storedSample(RecipeSource.THECOCKTAILDB, conflicting.id.lowercase(), savedAt = 999L)
            assertEquals(CreateRecipeResult.AlreadyExists(edited), repository.createIfAbsent(repeated).value())
            assertEquals(edited, repository.findBySourceId(RecipeSource.THECOCKTAILDB, "Drink-ID").value())
            assertNull(repository.findBySourceId(RecipeSource.THECOCKTAILDB, "drink-id").value())
            val distinct = storedSample(RecipeSource.THECOCKTAILDB, storedId(3), externalId = "drink-id")
            assertEquals(CreateRecipeResult.Created(distinct), repository.createIfAbsent(distinct).value())
            val collision = storedSample(RecipeSource.THECOCKTAILDB, conflicting.id, externalId = "Other")
            assertEquals(DomainResult.Failure(DomainError.WriteConflict), repository.createIfAbsent(collision))
        }

    @Test
    fun manualAndGeminiDeduplicateByUuidWithinSource() =
        runBlocking {
            for ((index, source) in listOf(RecipeSource.MANUAL, RecipeSource.GEMINI).withIndex()) {
                val original = storedSample(source, storedId(10 + index))
                repository.createIfAbsent(original).value()
                val repeated = storedSample(source, original.id.lowercase(), savedAt = 900L)
                assertEquals(CreateRecipeResult.AlreadyExists(original), repository.createIfAbsent(repeated).value())
                val alternative = if (source == RecipeSource.MANUAL) RecipeSource.GEMINI else RecipeSource.MANUAL
                assertEquals(
                    DomainResult.Failure(DomainError.WriteConflict),
                    repository.createIfAbsent(storedSample(alternative, original.id)),
                )
            }
            val sameName = storedSample(id = storedId(80))
            assertEquals(CreateRecipeResult.Created(sameName), repository.createIfAbsent(sameName).value())
        }

    @Test
    fun simultaneousCreationCommitsExactlyOneAggregate() =
        runBlocking {
            val first = storedSample(RecipeSource.THECOCKTAILDB, storedId(1))
            val second = storedSample(RecipeSource.THECOCKTAILDB, storedId(2))
            val results = race { index -> repository.createIfAbsent(listOf(first, second)[index]).value() }
            val created = results.filterIsInstance<CreateRecipeResult.Created>().single()
            val duplicate = results.filterIsInstance<CreateRecipeResult.AlreadyExists>().single()
            assertEquals(created.recipe, duplicate.recipe)
            assertTableCounts(1, 2, 0)
        }

    @Test
    fun simultaneousUpdatesCheckWholeExpectedSnapshotAndPreserveMetadata() =
        runBlocking {
            val original = storedSample(RecipeSource.GEMINI)
            repository.createIfAbsent(original).value()
            val edits = listOf(original.copy(name = "Первое"), original.copy(name = "Второе"))
            val results = race { index -> repository.update(edits[index], original).value() }
            assertEquals(setOf(RecipeWriteStatus.UPDATED, RecipeWriteStatus.CONFLICT), results.toSet())
            val winner = edits[results.indexOf(RecipeWriteStatus.UPDATED)]
            assertEquals(winner, repository.getById(original.id).value())
            assertEquals(RecipeWriteStatus.CONFLICT, repository.update(winner.copy(savedAt = 999L), winner).value())
            val wrongSource = storedSample(RecipeSource.MANUAL, winner.id)
            assertEquals(RecipeWriteStatus.CONFLICT, repository.update(wrongSource, winner).value())
            assertEquals(winner, repository.getById(original.id).value())
        }

    @Test
    fun rollsBackCreationWhenLaterStepInsertionFails() =
        runBlocking {
            rejectSecondStep()
            val recipe = storedSample(RecipeSource.GEMINI)
            repository.observeAll().test {
                assertTrue(awaitItem().value().isEmpty())
                assertEquals(DomainResult.Failure(DomainError.Storage), repository.createIfAbsent(recipe))
                assertTableCounts(0, 0, 0)
                assertNull(repository.getById(recipe.id).value())
                expectNoEvents()
            }
        }

    @Test
    fun rollsBackUpdatedParentAndReplacedChildrenWhenStepInsertionFails() =
        runBlocking {
            val original = storedSample(RecipeSource.GEMINI)
            repository.createIfAbsent(original).value()
            rejectSecondStep()
            val ingredients = original.ingredients.reversed()
            val edited = original.copy(name = "Новая запись", ingredients = ingredients)
            repository.observeAll().test {
                assertEquals(listOf(original), awaitItem().value())
                assertEquals(DomainResult.Failure(DomainError.Storage), repository.update(edited, original))
                assertEquals(original, repository.getById(original.id).value())
                assertTableCounts(1, 2, 3)
                expectNoEvents()
            }
        }

    @Test
    fun observesConsistentAggregatesSortedByTimeAndCaseInsensitiveId() =
        runBlocking {
            val older = storedSample(RecipeSource.GEMINI, storedId(1), savedAt = 10L)
            val tieFirst = storedSample(id = storedId(2).lowercase(), savedAt = 20L)
            val tieSecond = storedSample(id = storedId(3), savedAt = 20L)
            ObserveFavoritesUseCase(repository)().test {
                assertTrue(awaitItem().value().isEmpty())
                repository.createIfAbsent(older).value()
                assertEquals(listOf(older), awaitItem().value())
                repository.createIfAbsent(tieSecond).value()
                assertEquals(listOf(tieSecond, older), awaitItem().value())
                repository.createIfAbsent(tieFirst).value()
                assertEquals(listOf(tieFirst, tieSecond, older), awaitItem().value())

                sql("UPDATE recipe_ingredients SET amount = '31.00' WHERE recipe_id = ? AND position = 0", older.id)
                val withAmount = awaitItem().value()
                assertEquals(
                    measured("31.00"),
                    withAmount
                        .last()
                        .ingredients
                        .first()
                        .quantity,
                )
                val firstStep = (older.plan as PreparationPlan.StructuredPlan).steps.first() as PreparationStep.IngredientStep
                sql(
                    "UPDATE preparation_steps SET recipe_ingredient_id = upper(recipe_ingredient_id) WHERE recipe_id = ? AND position = 0",
                    older.id,
                )
                val withStep = awaitItem().value().last()
                val newSteps = (withStep.plan as PreparationPlan.StructuredPlan).steps
                assertEquals(firstStep.copy(recipeIngredientId = firstStep.recipeIngredientId.uppercase()), newSteps.first())
                assertEquals(withAmount.last().ingredients, withStep.ingredients)
                repository.deleteById(older.id).value()
                assertEquals(listOf(tieFirst, tieSecond), awaitItem().value())
            }
        }

    @Test
    fun emitsStorageFailureThenRecoversOnNextInvalidation() =
        runBlocking {
            val recipe = storedSample()
            repository.createIfAbsent(recipe).value()
            repository.observeAll().test {
                assertEquals(listOf(recipe), awaitItem().value())
                sql("UPDATE recipes SET plan_type = 'BROKEN' WHERE id = ?", recipe.id)
                assertEquals(DomainResult.Failure(DomainError.Storage), awaitItem())
                assertEquals(DomainResult.Failure(DomainError.Storage), repository.getById(recipe.id))
                sql("UPDATE recipes SET plan_type = 'SEQUENTIAL' WHERE id = ?", recipe.id)
                assertEquals(listOf(recipe), awaitItem().value())
            }
        }

    @Test
    fun existingUseCasesSaveEditPrepareAndDeleteWithoutNetwork() =
        runBlocking {
            val time = Clock.fixed(Instant.ofEpochMilli(1000), ZoneOffset.UTC)
            val manual = storedSample()
            val created = CreateRecipeUseCase(repository, time)(manual.id, RecipeEdits.from(manual)).value()
            assertEquals(CreateRecipeResult.Created(manual.copy(savedAt = 1000)), created)
            val external = storedSample(RecipeSource.THECOCKTAILDB, storedId(3), savedAt = null)
            var detailRequests = 0
            val catalog =
                object : CocktailCatalogRepository {
                    override suspend fun getDetails(
                        sourceRecipeId: String,
                        filter: AlcoholFilter,
                    ) = DomainResult.Success(external).also { detailRequests++ }

                    override suspend fun searchByName(query: String): Nothing = error("Доступ к каталогу отключён")

                    override suspend fun searchByIngredient(ingredient: String): Nothing = error("Доступ к каталогу отключён")

                    override suspend fun getFeatured(filter: AlcoholFilter): Nothing = error("Доступ к каталогу отключён")
                }
            val imported = GetExternalRecipeUseCase(catalog)(checkNotNull(external.sourceRecipeId)).value()
            val save = AddToFavoritesUseCase(repository, time)
            assertTrue(save(imported).value() is CreateRecipeResult.Created)
            val read = GetSavedRecipeUseCase(repository)(external.id.lowercase()).value()
            val edit = UpdateRecipeUseCase(repository)
            assertEquals(UpdateRecipeResult.Unchanged(read), edit(read, RecipeEdits.from(read)).value())
            val updated = edit(read, RecipeEdits.from(read).copy(name = "Офлайн")).value() as UpdateRecipeResult.Updated
            assertEquals(CreateRecipeResult.AlreadyExists(updated.edit.recipe), save(imported).value())
            val steps = BuildPreparationSequenceUseCase()(updated.edit.recipe).value()
            assertEquals(
                external.ingredients.map { it.id },
                steps.filterIsInstance<PreparationStep.IngredientStep>().map { it.recipeIngredientId },
            )
            assertEquals(DeleteRecipeResult.DELETED, DeleteRecipeUseCase(repository)(external.id).value())
            assertEquals(DeleteRecipeResult.ALREADY_ABSENT, DeleteRecipeUseCase(repository)(external.id).value())
            assertEquals(1, detailRequests)
        }

    private fun rejectSecondStep() {
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_second_step BEFORE INSERT ON preparation_steps " +
                "WHEN NEW.position = 1 BEGIN SELECT RAISE(ABORT, 'test write failure'); END",
        )
    }

    private suspend fun sql(
        statement: String,
        vararg args: Any,
    ) {
        database.withTransaction { database.openHelper.writableDatabase.execSQL(statement, args) }
    }

    private fun assertTableCounts(
        recipes: Int,
        ingredients: Int,
        steps: Int,
    ) {
        val sqlite = database.openHelper.readableDatabase
        for ((table, count) in mapOf("recipes" to recipes, "recipe_ingredients" to ingredients, "preparation_steps" to steps)) {
            sqlite.query("SELECT COUNT(*) FROM $table").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(count, cursor.getInt(0))
            }
        }
    }

    private suspend fun <T> race(action: suspend (Int) -> T): List<T> =
        coroutineScope {
            val ready = Channel<Unit>(2)
            val start = CompletableDeferred<Unit>()
            val writers =
                List(2) { index ->
                    async {
                        ready.send(Unit)
                        start.await()
                        action(index)
                    }
                }
            repeat(2) { ready.receive() }
            ready.close()
            start.complete(Unit)
            writers.awaitAll()
        }
}

internal fun context(): Context = ApplicationProvider.getApplicationContext()

internal fun <T> DomainResult<T>.value(): T =
    when (this) {
        is DomainResult.Success -> data
        is DomainResult.Failure -> error("Ожидался успешный результат, получен $error")
    }
