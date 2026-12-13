package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorFixture
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.fixtureId
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ingredientList
import io.github.ra1nyy13.cocktailmaster.presentation.library.LibraryFixture
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
internal class ResultViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val fixture = LibraryFixture()
    private val sessions = RecipeSessionStore()
    private val model = fixture.resultModel(sessions)

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun successfulGeminiWriteIsSingleAndSelectsPersistedVersion() =
        runTest(dispatcher) {
            val original =
                assertIs<DomainResult.Success<ImportedRecipe>>(
                    ConstructorFixture().generationUseCase(ingredientList.take(2).map { it.id }),
                ).data
            val id = sessions.save(original)
            val gate = CompletableDeferred<Unit>()
            fixture.beforeWrite = { gate.await() }
            model.save(id) {}
            model.save(id) {}
            runCurrent()
            assertEquals(ResultSaveState.Saving, model.saveState.value)
            assertEquals(1, fixture.writes)
            gate.complete(Unit)
            runCurrent()
            assertEquals(ResultSaveState.Saved, model.saveState.value)
            assertEquals(1, fixture.editorNotices.pending.value)
            assertSame(original, sessions.find(id))
            assertEquals(fixture.rows.value.single(), sessions.current(id))
        }

    @Test
    fun externalDeduplicationPreservesOriginalAndNeverNotifies() =
        runTest(dispatcher) {
            val original = fixture.externalOriginal()
            val id = sessions.save(original)
            val source = original.recipe
            val existing =
                CocktailRecipe(
                    fixtureId(999),
                    "Моя копия",
                    source.source,
                    source.sourceRecipeId,
                    source.instructions,
                    source.method,
                    source.ingredients,
                    source.plan,
                    19L,
                    source.imageUrl,
                )
            fixture.rows.value = listOf(existing)
            model.save(id) {}
            runCurrent()
            assertEquals(ResultSaveState.Saved, model.saveState.value)
            assertEquals(listOf(existing), fixture.rows.value)
            assertSame(original.recipe, sessions.current(id))
            assertEquals(0, fixture.editorNotices.pending.value)
            assertEquals(listOf(original.recipe.sourceRecipeId), fixture.externalReads)
        }

    @Test
    fun errorKeepsRecipeAndLaterRetryNotifiesOnlyOnActualInsert() =
        runTest(dispatcher) {
            val original = fixture.externalOriginal()
            val id = sessions.save(original)
            fixture.writeError = DomainError.Storage
            model.save(id) {}
            runCurrent()
            assertEquals(ResultSaveState.Error(DomainError.Storage), model.saveState.value)
            assertSame(original.recipe, sessions.current(id))
            assertEquals(0, fixture.editorNotices.pending.value)
            fixture.writeError = null
            model.save(id) {}
            runCurrent()
            assertEquals(ResultSaveState.Saved, model.saveState.value)
            assertEquals(1, fixture.editorNotices.pending.value)
            assertSame(original.recipe, sessions.current(id))
        }

    @Test
    fun roomRecipeIsAlreadySaved() =
        runTest(dispatcher) {
            val recipe = fixture.original.copy(savedAt = 20L)
            model.show(recipe)
            model.save(recipe.id) {}
            runCurrent()
            assertEquals(ResultSaveState.Saved, model.saveState.value)
            assertEquals(0, fixture.writes)
        }
}
