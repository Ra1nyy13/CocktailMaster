package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorFixture
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ingredientList
import io.github.ra1nyy13.cocktailmaster.presentation.library.LibraryFixture
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparationGraph
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparationSource
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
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
import kotlin.test.assertNull
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
internal class PreparationSessionViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val library = LibraryFixture()
    private val store = RecipeSessionStore()
    private val model = library.sessionModel(store)

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun savedRouteRestoresAndRefreshesRoomSnapshotWithEmptyStore() =
        runTest(dispatcher) {
            val first = library.original.copy(savedAt = 19L)
            library.rows.value = listOf(first)
            model.open(PreparationGraph(first.id, PreparationSource.SAVED))
            runCurrent()
            assertEquals(LoadState.Content(first), model.load.value)
            val edited = first.copy(name = "Изменённый")
            library.rows.value = listOf(edited)
            model.refresh()
            runCurrent()
            assertEquals(LoadState.Content(edited), model.load.value)
            assertEquals(edited, store.current(first.id))
        }

    @Test
    fun lostGeneratedSessionUsesRoomOnlyIfTheResultWasSaved() =
        runTest(dispatcher) {
            val original = generated()
            model.open(PreparationGraph(original.recipe.id))
            runCurrent()
            assertEquals(LoadState.Empty, model.load.value)
            val saved = original.recipe.copy(savedAt = 2L)
            library.rows.value = listOf(saved)
            model.refresh()
            runCurrent()
            assertEquals(LoadState.Content(saved), model.load.value)
        }

    @Test
    fun newerGraphOwnsSessionAndSavedSnapshotDoesNotReplaceImportedOriginal() =
        runTest(dispatcher) {
            val original = generated()
            val id = store.save(original)
            val outgoing = store.acquire(id)
            val incoming = store.acquire(id)
            val edited = original.recipe.copy(name = "Правки", savedAt = 10L)
            store.useSaved(edited)
            store.release(id, outgoing)
            assertSame(original, store.find(id))
            assertEquals(edited, store.current(id))
            store.release(id, incoming)
            assertNull(store.current(id))
            assertNull(store.find(id))
        }

    private suspend fun generated(): ImportedRecipe =
        assertIs<DomainResult.Success<ImportedRecipe>>(ConstructorFixture().generationUseCase(ingredientList.take(2).map { it.id })).data
}
