package io.github.ra1nyy13.cocktailmaster.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholType
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.SearchMode
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CatalogRequest
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.DetailsSource
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LocalCopy
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetails
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class LibraryViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    private val fixture = LibraryFixture()
    private val models = mutableListOf<ViewModel>()

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() {
        models.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    @Test
    fun filtersNameResultsLocallyEvenWhenFilterChangesDuringRequest() =
        runTest(dispatcher) {
            val model = track(fixture.catalogModel())
            runCurrent()
            var pending: Continuation<DomainResult<List<CocktailPreview>>>? = null
            fixture.searchByName = { suspendCoroutine { pending = it } }
            model.editQuery("Lime")
            model.submit()
            runCurrent()
            model.selectAlcohol(AlcoholFilter.NON_ALCOHOLIC)
            val all = AlcoholType.entries.map { CocktailPreview(it.name, it.name, null, it) }
            checkNotNull(pending).resume(DomainResult.Success(all))
            runCurrent()
            assertEquals(
                listOf(
                    AlcoholType.NON_ALCOHOLIC,
                ),
                assertIs<LoadState.Content<List<CocktailPreview>>>(model.uiState.value.results).value.map {
                    it.alcoholType
                },
            )
            model.selectAlcohol(AlcoholFilter.ALCOHOLIC)
            assertEquals(
                listOf(
                    AlcoholType.ALCOHOLIC,
                ),
                assertIs<LoadState.Content<List<CocktailPreview>>>(model.uiState.value.results).value.map {
                    it.alcoholType
                },
            )
            model.selectMode(SearchMode.INGREDIENT)
            model.selectAlcohol(AlcoholFilter.NON_ALCOHOLIC)
            assertEquals(AlcoholFilter.ALL, model.uiState.value.alcohol)
            assertEquals(all, assertIs<LoadState.Content<List<CocktailPreview>>>(model.uiState.value.results).value)
        }

    @Test
    fun ingredientSearchKeepsOneHundredDistinctCardsAndCancellationKeepsPreviousResults() =
        runTest(dispatcher) {
            val model = track(fixture.catalogModel())
            runCurrent()
            model.selectMode(SearchMode.INGREDIENT)
            model.editQuery("Vodka")
            val all = (1..100).map { CocktailPreview("$it", "Cocktail $it", null) }
            fixture.searchByIngredient = { DomainResult.Success(all + all.first().copy(name = "duplicate")) }
            model.submit()
            runCurrent()
            assertEquals(all, assertIs<LoadState.Content<List<CocktailPreview>>>(model.uiState.value.results).value)
            fixture.searchByIngredient = { suspendCoroutine { } }
            model.editQuery("Lime")
            model.submit()
            model.cancel()
            assertEquals(all, model.uiState.value.previousResults)
            assertEquals(CatalogRequest.Search("Lime", SearchMode.INGREDIENT), model.uiState.value.request)
        }

    @Test
    fun keepsAlcoholFiltersDisabledForIngredientResultsWhileEditingNextNameQuery() =
        runTest(dispatcher) {
            val model = track(fixture.catalogModel())
            runCurrent()
            val vodka = listOf(CocktailPreview("15346", "155 Belmont", null))
            fixture.searchByIngredient = { DomainResult.Success(vodka) }
            model.selectMode(SearchMode.INGREDIENT)
            model.editQuery("Vodka")
            model.submit()
            runCurrent()

            model.selectMode(SearchMode.NAME)
            model.editQuery("Mojito")
            model.selectAlcohol(AlcoholFilter.NON_ALCOHOLIC)
            runCurrent()

            val state = model.uiState.value
            assertEquals(SearchMode.NAME, state.mode)
            assertEquals("Mojito", state.query)
            assertEquals(CatalogRequest.Search("Vodka", SearchMode.INGREDIENT), state.request)
            assertEquals(LoadState.Content(vodka), state.results)
            assertEquals(AlcoholFilter.ALL, state.alcohol)
            assertFalse(state.alcoholFiltersEnabled)
            assertEquals(listOf("Vodka"), fixture.ingredientSearches)
            assertTrue(fixture.nameSearches.isEmpty())
        }

    @Test
    fun preservesPreviousIngredientResultsAndEnablesFiltersAfterSuccessfulNameRetry() =
        runTest(dispatcher) {
            val model = track(fixture.catalogModel())
            runCurrent()
            val vodka = listOf(CocktailPreview("15346", "155 Belmont", null))
            fixture.searchByIngredient = { DomainResult.Success(vodka) }
            model.selectMode(SearchMode.INGREDIENT)
            model.editQuery("Vodka")
            model.submit()
            runCurrent()

            model.selectMode(SearchMode.NAME)
            model.editQuery("Mojito")
            fixture.searchByName = { DomainResult.Failure(DomainError.Timeout) }
            model.submit()
            assertEquals(LoadState.Loading, model.uiState.value.results)
            assertEquals(vodka, model.uiState.value.previousResults)
            assertFalse(model.uiState.value.alcoholFiltersEnabled)
            runCurrent()

            model.editQuery("Another draft")
            model.selectAlcohol(AlcoholFilter.NON_ALCOHOLIC)
            assertEquals(LoadState.Error(DomainError.Timeout), model.uiState.value.results)
            assertEquals(vodka, model.uiState.value.previousResults)
            assertEquals(AlcoholFilter.ALL, model.uiState.value.alcohol)
            assertFalse(model.uiState.value.alcoholFiltersEnabled)

            val mojito = listOf(CocktailPreview("11000", "Mojito", null, AlcoholType.ALCOHOLIC))
            fixture.searchByName = { DomainResult.Success(mojito) }
            model.retry()
            runCurrent()
            assertEquals(listOf("Mojito", "Mojito"), fixture.nameSearches)
            assertEquals("Another draft", model.uiState.value.query)
            assertTrue(
                model.uiState.value.previousResults
                    .isEmpty(),
            )
            assertTrue(model.uiState.value.alcoholFiltersEnabled)
            model.selectAlcohol(AlcoholFilter.NON_ALCOHOLIC)
            assertEquals(LoadState.Empty, model.uiState.value.results)
            assertEquals(listOf("Mojito", "Mojito"), fixture.nameSearches)

            model.showFeatured()
            runCurrent()
            model.selectAlcohol(AlcoholFilter.ALCOHOLIC)
            runCurrent()
            assertEquals(listOf(AlcoholFilter.ALL, AlcoholFilter.NON_ALCOHOLIC, AlcoholFilter.ALCOHOLIC), fixture.featuredCalls)
        }

    @Test
    fun featuredLoadsOnceAndLimitsUniqueCardsWithoutReadingDetails() =
        runTest(dispatcher) {
            val items = (1..15).map { CocktailPreview("$it", "Коктейль $it", null) }
            fixture.featured = { DomainResult.Success(listOf(items.first()) + items) }
            val model = track(fixture.catalogModel())
            assertEquals(LoadState.Loading, model.uiState.value.results)
            runCurrent()
            assertEquals(LoadState.Content(items.take(12)), model.uiState.value.results)
            model.editQuery("lime")
            model.selectMode(SearchMode.INGREDIENT)
            runCurrent()
            assertEquals(listOf(AlcoholFilter.ALL), fixture.featuredCalls)
            assertTrue(fixture.nameSearches.isEmpty() && fixture.ingredientSearches.isEmpty())
            assertTrue(fixture.externalReads.isEmpty())
        }

    @Test
    fun retryUsesFailedRequestEvenWhenDraftAndModeHaveChanged() =
        runTest(dispatcher) {
            val model = track(fixture.catalogModel())
            runCurrent()
            model.submit()
            fixture.searchByIngredient = { DomainResult.Failure(DomainError.NetworkUnavailable) }
            model.editQuery("  mint ")
            model.selectMode(SearchMode.INGREDIENT)
            model.submit()
            runCurrent()
            assertEquals(LoadState.Error(DomainError.NetworkUnavailable), model.uiState.value.results)
            model.editQuery("Mojito")
            model.selectMode(SearchMode.NAME)
            fixture.searchByIngredient = { DomainResult.Success(emptyList()) }
            model.retry()
            runCurrent()
            assertEquals(listOf("mint", "mint"), fixture.ingredientSearches)
            assertEquals("Mojito", model.uiState.value.query)
            assertEquals(LoadState.Empty, model.uiState.value.results)
            model.submit()
            runCurrent()
            assertEquals(listOf("Mojito"), fixture.nameSearches)
        }

    @Test
    fun newerRequestWinsWhenCancelledRepositoryReturnsLate() =
        runTest(dispatcher) {
            val model = track(fixture.catalogModel())
            runCurrent()
            lateinit var obsolete: Continuation<DomainResult<List<CocktailPreview>>>
            fixture.searchByName = { suspendCoroutine { obsolete = it } }
            model.editQuery("first")
            model.submit()
            model.submit()
            runCurrent()
            assertEquals(listOf("first"), fixture.nameSearches)
            model.editQuery("second")
            model.selectMode(SearchMode.INGREDIENT)
            model.submit()
            runCurrent()
            obsolete.resume(DomainResult.Success(emptyList()))
            runCurrent()
            assertEquals(CatalogRequest.Search("second", SearchMode.INGREDIENT), model.uiState.value.request)
            assertEquals(LoadState.Content(listOf(fixture.preview)), model.uiState.value.results)
        }

    @Test
    fun cancellingIgnoresLateResultAndAllowsExplicitRetry() =
        runTest(dispatcher) {
            lateinit var pending: Continuation<DomainResult<List<CocktailPreview>>>
            fixture.featured = { suspendCoroutine { pending = it } }
            val model = track(fixture.catalogModel())
            runCurrent()
            model.cancel()
            pending.resume(DomainResult.Success(emptyList()))
            runCurrent()
            assertNull(model.uiState.value.results)
            fixture.featured = { DomainResult.Success(listOf(fixture.preview)) }
            model.retry()
            runCurrent()
            assertEquals(2, fixture.featuredCalls.size)
            assertEquals(LoadState.Content(listOf(fixture.preview)), model.uiState.value.results)
        }

    @Test
    fun subscriptionRestartsAfterTerminalErrorAndRemainsReactive() =
        runTest(dispatcher) {
            fixture.observe = { flowOf(DomainResult.Failure(DomainError.Storage)) }
            val model = track(fixture.favoritesModel())
            assertEquals(LoadState.Loading, model.uiState.value)
            runCurrent()
            assertEquals(LoadState.Error(DomainError.Storage), model.uiState.value)
            fixture.observe = { kotlinx.coroutines.flow.flow { fixture.rows.collect { emit(DomainResult.Success(it)) } } }
            model.retry()
            model.retry()
            runCurrent()
            assertEquals(2, fixture.subscriptions)
            assertEquals(LoadState.Empty, model.uiState.value)
            val snapshot = fixture.original.copy(savedAt = 1L)
            fixture.rows.value = listOf(snapshot)
            runCurrent()
            assertEquals(LoadState.Content(listOf(snapshot)), model.uiState.value)
            fixture.rows.value = emptyList()
            runCurrent()
            assertEquals(LoadState.Empty, model.uiState.value)
        }

    @Test
    fun originalRemainsVisibleWhenLocalCopyWasRenamedAndIsRecheckedOnReturn() =
        runTest(dispatcher) {
            fixture.rows.value = listOf(fixture.original.copy(name = "Локальное имя", savedAt = 1L))
            val model = track(fixture.detailsModel())
            model.open(DetailsSource.External(EXTERNAL_ID))
            runCurrent()
            val details = assertIs<LoadState.Content<RecipeDetails>>(model.uiState.value.load).value
            assertEquals(fixture.original, assertIs<RecipeDetails.External>(details).original.recipe)
            assertEquals(LocalCopy.Exists, model.uiState.value.localCopy)
            fixture.rows.value = emptyList()
            model.open(DetailsSource.External(EXTERNAL_ID))
            model.refreshLocalCopy()
            runCurrent()
            assertEquals(LocalCopy.Missing, model.uiState.value.localCopy)
            assertEquals(listOf(EXTERNAL_ID), fixture.externalReads)
            assertEquals(listOf(EXTERNAL_ID, EXTERNAL_ID), fixture.lookups)
        }

    @Test
    fun saveIsGuardedWhileWritingAndCreatedHasOneConsumableNotice() =
        runTest(dispatcher) {
            val model = track(fixture.detailsModel())
            model.open(DetailsSource.External(EXTERNAL_ID))
            runCurrent()
            val allowSave = CompletableDeferred<Unit>()
            fixture.beforeWrite = { allowSave.await() }
            model.save()
            model.save()
            runCurrent()
            assertTrue(model.uiState.value.writing)
            assertEquals(1, fixture.writes)
            assertFalse(model.acknowledgeSavedNotice())
            allowSave.complete(Unit)
            runCurrent()
            assertEquals(LocalCopy.Exists, model.uiState.value.localCopy)
            assertTrue(model.acknowledgeSavedNotice())
            assertFalse(model.acknowledgeSavedNotice())
            assertEquals(
                fixture.original,
                fixture.rows.value
                    .single()
                    .copy(savedAt = null),
            )
        }

    @Test
    fun concurrentLocalCopyWinsWithoutSnackbarOrOverwrite() =
        runTest(dispatcher) {
            val model = track(fixture.detailsModel())
            model.open(DetailsSource.External(EXTERNAL_ID))
            runCurrent()
            assertEquals(LocalCopy.Missing, model.uiState.value.localCopy)
            val renamed = fixture.original.copy(name = "Отредактированный рецепт", savedAt = 1L)
            fixture.rows.value = listOf(renamed)
            model.save()
            runCurrent()
            assertEquals(1, fixture.writes)
            assertEquals(renamed, fixture.rows.value.single())
            assertEquals(LocalCopy.Exists, model.uiState.value.localCopy)
            assertFalse(model.acknowledgeSavedNotice())
        }

    @Test
    fun cannotSaveAfterLookupFailureAndCanRetryFailedWrite() =
        runTest(dispatcher) {
            fixture.readError = DomainError.Storage
            val model = track(fixture.detailsModel())
            model.open(DetailsSource.External(EXTERNAL_ID))
            runCurrent()
            assertEquals(LocalCopy.Failed(DomainError.Storage), model.uiState.value.localCopy)
            model.save()
            assertEquals(0, fixture.writes)
            fixture.readError = null
            model.refreshLocalCopy()
            runCurrent()
            fixture.writeError = DomainError.Storage
            model.save()
            runCurrent()
            assertEquals(DomainError.Storage, model.uiState.value.operationError)
            assertFalse(model.acknowledgeSavedNotice())
            fixture.writeError = null
            model.save()
            runCurrent()
            assertNull(model.uiState.value.operationError)
            assertTrue(model.acknowledgeSavedNotice())
        }

    @Test
    fun externalReadDistinguishesErrorsAndMissingRecipeAndSupportsRetry() =
        runTest(dispatcher) {
            fixture.readExternal = { DomainResult.Failure(DomainError.NetworkUnavailable) }
            val model = track(fixture.detailsModel())
            model.open(DetailsSource.External(EXTERNAL_ID))
            runCurrent()
            assertEquals(LoadState.Error(DomainError.NetworkUnavailable), model.uiState.value.load)
            fixture.readExternal = { DomainResult.Success(null) }
            model.retryRead()
            runCurrent()
            assertEquals(LoadState.Empty, model.uiState.value.load)
            fixture.readExternal = { DomainResult.Success(fixture.original) }
            model.retryRead()
            runCurrent()
            assertIs<LoadState.Content<RecipeDetails>>(model.uiState.value.load)
            assertEquals(listOf(EXTERNAL_ID), fixture.lookups)
        }

    @Test
    fun offlineLocalSnapshotAndDeletionRequireConfirmationAndSingleWrite() =
        runTest(dispatcher) {
            val saved = fixture.original.copy(savedAt = 1L)
            fixture.rows.value = listOf(saved)
            fixture.readExternal = { DomainResult.Failure(DomainError.NetworkUnavailable) }
            val model = track(fixture.detailsModel())
            model.open(DetailsSource.Saved(saved.id))
            runCurrent()
            assertEquals(LoadState.Content(RecipeDetails.Saved(saved)), model.uiState.value.load)
            model.deleteConfirmed()
            model.requestDelete()
            model.cancelDelete()
            model.deleteConfirmed()
            assertEquals(0, fixture.deletes)
            val allowDelete = CompletableDeferred<Unit>()
            fixture.beforeDelete = { allowDelete.await() }
            model.requestDelete()
            model.deleteConfirmed()
            model.deleteConfirmed()
            runCurrent()
            assertTrue(model.uiState.value.writing)
            assertEquals(1, fixture.deletes)
            allowDelete.complete(Unit)
            runCurrent()
            assertTrue(model.uiState.value.deleted)
            assertTrue(fixture.externalReads.isEmpty() && fixture.lookups.isEmpty())
            assertTrue(fixture.rows.value.isEmpty())
        }

    @Test
    fun deletionFailureKeepsTheLocalRecipeAndCanBeRetried() =
        runTest(dispatcher) {
            val saved = fixture.original.copy(savedAt = 1L)
            fixture.rows.value = listOf(saved)
            fixture.writeError = DomainError.Storage
            val model = track(fixture.detailsModel())
            model.open(DetailsSource.Saved(saved.id))
            runCurrent()
            model.requestDelete()
            model.deleteConfirmed()
            runCurrent()
            assertFalse(model.uiState.value.deleted)
            assertEquals(DomainError.Storage, model.uiState.value.operationError)
            assertEquals(listOf(saved), fixture.rows.value)
            fixture.writeError = null
            model.requestDelete()
            model.deleteConfirmed()
            runCurrent()
            assertTrue(model.uiState.value.deleted)
            assertEquals(2, fixture.deletes)
        }

    private fun <T : ViewModel> track(model: T): T = model.also(models::add)
}
