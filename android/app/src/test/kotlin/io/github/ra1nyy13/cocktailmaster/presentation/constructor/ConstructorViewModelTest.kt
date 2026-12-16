package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ServerWait
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class ConstructorViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var fixture: ConstructorFixture
    private val model get() = fixture.model
    private val state get() = model.uiState.value

    @BeforeTest
    fun init() {
        Dispatchers.setMain(dispatcher)
        fixture = ConstructorFixture(ElapsedClock { dispatcher.scheduler.currentTime })
    }

    @AfterTest
    fun dispose() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun catalogWaitPhasesAndCancellationPreserveSelectionAndQuery() =
        runTest(dispatcher) {
            openCatalog()
            val lime = ingredientList[1]
            model.toggleIngredient(lime)
            model.search("лайм")
            val gate = CompletableDeferred<Unit>()
            fixture.load = { gate.await().let { DomainResult.Success(emptyList()) } }
            model.reloadCatalog()
            runCurrent()
            assertEquals(ServerWait.Initial, state.catalogWait)
            advanceTimeBy(5_000)
            runCurrent()
            assertEquals(ServerWait.Waiting, state.catalogWait)
            advanceTimeBy(25_000)
            runCurrent()
            assertEquals(ServerWait.Prolonged, state.catalogWait)
            model.cancelCatalog()
            gate.complete(Unit)
            runCurrent()
            assertEquals(IngredientCatalogState.Cancelled, state.catalog)
            assertEquals(listOf(lime), state.selected)
            assertEquals("лайм", state.query)
            assertEquals(ingredientList, state.loadedIngredients)
        }

    @Test
    fun loadsOnlyOnFirstPickerEntryAndReusesCatalog() =
        runTest(dispatcher) {
            runCurrent()
            assertEquals(IngredientCatalogState.NotLoaded, state.catalog)
            assertEquals(0, fixture.reads)
            val gate = CompletableDeferred<Unit>()
            fixture.load = { gate.await().let { DomainResult.Success(ingredientList) } }
            model.openPicker()
            model.openPicker()
            runCurrent()
            assertEquals(IngredientCatalogState.Loading, state.catalog)
            assertEquals(1, fixture.reads)
            gate.complete(Unit)
            runCurrent()
            model.openPicker()
            runCurrent()
            assertEquals(IngredientCatalogState.Content(ingredientList), state.catalog)
            assertEquals(1, fixture.reads)
        }

    @Test
    fun retainsCatalogErrorUntilExplicitReloadAndHandlesEmpty() =
        runTest(dispatcher) {
            fixture.load = { DomainResult.Failure(DomainError.NetworkUnavailable) }
            model.openPicker()
            runCurrent()
            assertEquals(IngredientCatalogState.Error(DomainError.NetworkUnavailable), state.catalog)
            model.openPicker()
            runCurrent()
            assertEquals(1, fixture.reads)
            fixture.load = { DomainResult.Success(emptyList()) }
            model.reloadCatalog()
            runCurrent()
            assertEquals(IngredientCatalogState.Empty, state.catalog)
            assertEquals(2, fixture.reads)
        }

    @Test
    fun blocksManualCatalogRetryWhileGatewayDelayRemains() =
        runTest(dispatcher) {
            val cause = DomainError.TimeoutWithRetry(180)
            fixture.load = { DomainResult.Failure(cause) }
            model.openPicker()
            runCurrent()
            val error = assertIs<IngredientCatalogState.Error>(state.catalog)
            assertEquals(cause, error.cause)
            assertTrue(checkNotNull(error.retry).remainingSeconds() > 0)

            model.reloadCatalog()
            runCurrent()

            assertEquals(1, fixture.reads)
            assertSame(error, state.catalog)
        }

    @Test
    fun combinesCaseInsensitiveSearchAndCategoryWithoutLosingSelection() =
        runTest(dispatcher) {
            openCatalog()
            val lime = ingredientList[1]
            model.toggleIngredient(lime)
            model.search("  ЛА  ")
            assertEquals(listOf(lime), state.filteredIngredients)
            assertEquals(listOf("BASE", "FRUIT", "HERB"), state.categories.map { it.code })
            model.selectCategory("HERB")
            assertTrue(state.filteredIngredients.isEmpty())
            assertIs<IngredientCatalogState.Content>(state.catalog)
            model.selectCategory("FRUIT")
            assertEquals(listOf(lime), state.filteredIngredients)
            model.openPicker()
            assertEquals(listOf(lime), state.selected)
            assertEquals(1, fixture.reads)
        }

    @Test
    fun respectsOrderLimitCanonicalUuidRemovalAndClear() =
        runTest(dispatcher) {
            val first = ingredientList.first()
            fixture.load = { DomainResult.Success(ingredientList + first.copy(id = first.id.uppercase())) }
            openCatalog()
            assertEquals(ingredientList, state.filteredIngredients)
            val reversed = ingredientList.reversed()
            reversed.forEach(model::toggleIngredient)
            assertEquals(reversed.take(8), state.selected)
            assertTrue(state.atLimit)
            val removed = reversed[3]
            model.toggleIngredient(removed.copy(id = removed.id.uppercase()))
            model.toggleIngredient(first)
            assertEquals(reversed.take(8).filterNot { it == removed } + first, state.selected)
            model.removeIngredient(first.id.uppercase())
            assertFalse(state.isSelected(first))
            model.clearSelection()
            assertTrue(state.selected.isEmpty())
        }

    @Test
    fun blocksSmallSelectionAndConcurrentGenerationAndStoresResultBeforeReady() =
        runTest(dispatcher) {
            openCatalog()
            model.toggleIngredient(ingredientList[2])
            model.generate()
            runCurrent()
            assertTrue(fixture.generations.isEmpty())
            model.toggleIngredient(ingredientList[1])
            val response = CompletableDeferred<DomainResult<CocktailRecipe>>()
            fixture.generate = { response.await() }
            model.generate()
            model.generate()
            model.removeIngredient(ingredientList[2].id)
            model.clearSelection()
            runCurrent()
            assertEquals(GenerationState.Running, state.generation)
            val ids = listOf(ingredientList[2].id, ingredientList[1].id)
            assertEquals(listOf(ids), fixture.generations)
            assertEquals(ids, state.selected.map { it.id })
            val recipe = recipeFixture(ids)
            response.complete(DomainResult.Success(recipe))
            runCurrent()
            val ready = assertIs<GenerationState.Ready>(state.generation)
            assertSame(recipe, fixture.sessions.find(ready.recipeId)?.recipe)
            assertEquals(listOf("mint", "lime"), ids.map { fixture.sessions.visualKeys(ready.recipeId)[it] })
            model.recipeOpened(ready.recipeId)
            assertEquals(GenerationState.Idle, state.generation)
            assertSame(recipe, fixture.sessions.find(ready.recipeId)?.recipe)
            assertEquals(ids, state.selected.map { it.id })
        }

    @Test
    fun ignoresLateCompletionOfCancelledGeneration() =
        runTest(dispatcher) {
            openWithSelection()
            var oldResult: Continuation<DomainResult<CocktailRecipe>>? = null
            fixture.generate = { suspendCoroutine { oldResult = it } }
            model.generate()
            runCurrent()
            val ids = state.selected.map { it.id }
            model.cancelGeneration()
            assertEquals(GenerationState.Idle, state.generation)
            assertEquals(ids, state.selected.map { it.id })
            val new = recipeFixture(ids, 101)
            fixture.generate = { DomainResult.Success(new) }
            model.generate()
            runCurrent()
            val old = recipeFixture(ids, 102)
            checkNotNull(oldResult).resume(DomainResult.Success(old))
            runCurrent()
            assertEquals(GenerationState.Ready(new.id), state.generation)
            assertSame(new, fixture.sessions.find(new.id)?.recipe)
            assertNull(fixture.sessions.find(old.id))
        }

    @Test
    fun retainsSelectionAndTypedErrorsAfterGenerationFailure() =
        runTest(dispatcher) {
            openWithSelection()
            val errors =
                listOf(
                    DomainError.NetworkUnavailable,
                    DomainError.Timeout,
                    DomainError.ServiceUnavailable,
                    DomainError.InvalidResponse,
                    DomainError.Validation(listOf(InputValidationError.UnknownSelectedIngredient())),
                )
            for (cause in errors) {
                fixture.generate = { DomainResult.Failure(cause) }
                model.generate()
                runCurrent()
                assertEquals(GenerationState.Failed(cause), state.generation)
                assertEquals(ingredientList.take(2), state.selected)
            }
            fixture.load = { DomainResult.Success(ingredientList.drop(1)) }
            model.reloadCatalog()
            runCurrent()
            assertEquals(listOf(ingredientList.first()), state.unavailableSelection)
            assertFalse(state.canGenerate)
            model.toggleIngredient(ingredientList.first())
            assertTrue(state.unavailableSelection.isEmpty())
        }

    @Test
    fun keepsMissingSelectionDuringReloadAndErrorUntilCatalogConfirmsItsReturn() =
        runTest(dispatcher) {
            openWithSelection()
            val missing = ingredientList.first()
            fixture.load = { DomainResult.Success(ingredientList.drop(1)) }
            model.reloadCatalog()
            runCurrent()
            assertEquals(listOf(missing), state.unavailableSelection)

            val refresh = CompletableDeferred<DomainResult<List<CatalogIngredient>>>()
            fixture.load = { refresh.await() }
            model.reloadCatalog()
            runCurrent()
            assertEquals(IngredientCatalogState.Loading, state.catalog)
            assertEquals(listOf(missing), state.unavailableSelection)
            assertFalse(state.canGenerate)
            model.generate()
            refresh.complete(DomainResult.Failure(DomainError.NetworkUnavailable))
            runCurrent()
            assertIs<IngredientCatalogState.Error>(state.catalog)
            assertEquals(listOf(missing), state.unavailableSelection)
            assertFalse(state.canGenerate)
            model.generate()
            runCurrent()
            assertTrue(fixture.generations.isEmpty())

            fixture.load = { DomainResult.Success(ingredientList) }
            model.reloadCatalog()
            runCurrent()
            assertTrue(state.unavailableSelection.isEmpty())
            assertTrue(state.canGenerate)
            assertEquals(ingredientList.take(2), state.selected)
            assertTrue(fixture.generations.isEmpty())
        }

    @Test
    fun blocksConfirmedMissingIdFromGenerationResponseEvenWithCachedCatalog() =
        runTest(dispatcher) {
            openWithSelection()
            val missing = ingredientList.first()
            fixture.generate = {
                DomainResult.Failure(
                    DomainError.Validation(listOf(InputValidationError.UnknownSelectedIngredient(0, missing.id.uppercase()))),
                )
            }
            model.generate()
            runCurrent()
            assertEquals(listOf(missing), state.unavailableSelection)
            assertFalse(state.canGenerate)
            assertFalse(missing in state.filteredIngredients)

            model.generate()
            runCurrent()
            assertEquals(1, fixture.generations.size)
            model.removeIngredient(missing.id)
            model.toggleIngredient(missing)
            model.toggleIngredient(ingredientList[2])
            assertEquals(ingredientList.subList(1, 3), state.selected)
            assertTrue(state.canGenerate)
        }

    @Test
    fun countsDownRateLimitAndServiceDelayWithoutAutomaticRequests() =
        runTest(dispatcher) {
            openWithSelection()
            for (cause in listOf(DomainError.RateLimited(3), DomainError.ServiceUnavailableWithRetry(3))) {
                fixture.generate = { DomainResult.Failure(cause) }
                model.generate()
                runCurrent()
                val count = fixture.generations.size
                assertEquals(GenerationState.Failed(cause, 3), state.generation)
                advanceTimeBy(1000)
                runCurrent()
                assertEquals(GenerationState.Failed(cause, 2), state.generation)
                model.generate()
                model.toggleIngredient(ingredientList.last())
                runCurrent()
                assertEquals(count, fixture.generations.size)
                assertFalse(state.canGenerate)
                advanceTimeBy(2000)
                runCurrent()
                assertEquals(GenerationState.Failed(cause, 0), state.generation)
                assertTrue(state.canGenerate)
                assertEquals(count, fixture.generations.size)
            }
        }

    @Test
    fun retryCannotSilentlyUseAnEditedSelectionDuringRateLimit() =
        runTest(dispatcher) {
            openWithSelection()
            fixture.generate = { DomainResult.Failure(DomainError.RateLimited(1)) }
            model.generate()
            runCurrent()
            assertTrue(state.canRetryGeneration)
            model.toggleIngredient(ingredientList.last())
            advanceTimeBy(1_000)
            runCurrent()
            model.retryGeneration()
            runCurrent()
            assertEquals(1, fixture.generations.size)
            assertFalse(state.canRetryGeneration)
            model.generate()
            runCurrent()
            assertEquals(state.selected.map { it.id }, fixture.generations.last())
        }

    @Test
    fun cancelledReadyResultIsReleasedAndCannotNavigate() =
        runTest(dispatcher) {
            openWithSelection()
            model.generate()
            runCurrent()
            val ready = assertIs<GenerationState.Ready>(state.generation)
            model.cancelGeneration()
            assertNull(fixture.sessions.find(ready.recipeId))
            assertEquals(GenerationState.Idle, state.generation)
        }

    private fun TestScope.openCatalog() {
        model.openPicker()
        runCurrent()
    }

    private fun TestScope.openWithSelection() {
        openCatalog()
        ingredientList.take(2).forEach(model::toggleIngredient)
    }
}
