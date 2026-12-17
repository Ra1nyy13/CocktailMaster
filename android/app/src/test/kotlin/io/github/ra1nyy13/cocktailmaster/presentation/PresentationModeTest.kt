package io.github.ra1nyy13.cocktailmaster.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholType
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.SearchMode
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CatalogRequest
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorFixture
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.GenerationState
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ingredientList
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.recipeFixture
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorMode
import io.github.ra1nyy13.cocktailmaster.presentation.library.EXTERNAL_ID
import io.github.ra1nyy13.cocktailmaster.presentation.library.LibraryFixture
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.DetailsSource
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class PresentationModeTest {
    private val dispatcher = StandardTestDispatcher()
    private val policy = PresentationPolicy(true)
    private val fixture = LibraryFixture(policy)
    private val models = mutableListOf<ViewModel>()

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() {
        models.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    @Test
    fun featuredAndNameSearchStayRestrictedThroughRetryAndReset() =
        runTest(dispatcher) {
            val confirmed = (1..15).map { CocktailPreview("safe-$it", "Коктейль $it", null, AlcoholType.NON_ALCOHOLIC) }
            val excluded =
                AlcoholType.entries.filter { it != AlcoholType.NON_ALCOHOLIC }.map {
                    CocktailPreview(it.name, it.name, null, it)
                }
            fixture.featured = { DomainResult.Success(excluded + confirmed) }
            val model = track(fixture.catalogModel())
            runCurrent()
            assertEquals(confirmed.take(12), assertIs<LoadState.Content<List<CocktailPreview>>>(model.uiState.value.results).value)
            assertFalse(model.uiState.value.alcoholFiltersEnabled)
            assertTrue(model.uiState.value.presentationMode)

            model.selectMode(SearchMode.INGREDIENT)
            model.selectAlcohol(AlcoholFilter.ALCOHOLIC)
            model.editQuery(" Lime ")
            fixture.searchByName = { DomainResult.Failure(DomainError.Timeout) }
            model.submit()
            runCurrent()
            assertEquals(CatalogRequest.Search("Lime", SearchMode.NAME), model.uiState.value.request)
            assertEquals(confirmed.take(12), model.uiState.value.previousResults)

            model.editQuery("Другое название")
            fixture.searchByName = { DomainResult.Success(excluded + confirmed + confirmed.first()) }
            model.retry()
            runCurrent()
            assertEquals(confirmed, assertIs<LoadState.Content<List<CocktailPreview>>>(model.uiState.value.results).value)
            assertEquals(listOf("Lime", "Lime"), fixture.nameSearches)
            assertTrue(fixture.ingredientSearches.isEmpty())

            model.showFeatured()
            runCurrent()
            model.open()
            assertEquals(List(2) { AlcoholFilter.NON_ALCOHOLIC }, fixture.featuredCalls)
            assertEquals(AlcoholFilter.NON_ALCOHOLIC, model.uiState.value.alcohol)
            assertEquals(confirmed.take(12), assertIs<LoadState.Content<List<CocktailPreview>>>(model.uiState.value.results).value)
        }

    @Test
    fun detailedLookupUsesSameRestrictionEvenAfterRetry() =
        runTest(dispatcher) {
            fixture.readExternal = { DomainResult.Success(null) }
            val model = track(fixture.detailsModel())
            model.open(DetailsSource.External(EXTERNAL_ID))
            runCurrent()
            model.retryRead()
            runCurrent()
            assertEquals(LoadState.Empty, model.uiState.value.load)
            assertEquals(List(2) { AlcoholFilter.NON_ALCOHOLIC }, fixture.detailFilters)
            assertTrue(fixture.lookups.isEmpty())
        }

    @Test
    fun constructorOnlySendsAllowedUuidsToGeneration() =
        runTest(dispatcher) {
            val constructor = ConstructorFixture(presentation = policy)
            val allowed =
                checkNotNull(policy.offlineIngredients).mapIndexed { index, item ->
                    ingredientList[index].copy(id = item.id, name = item.name)
                }
            val prohibited = ingredientList.first()
            val fakeRecipe = recipeFixture(ingredientList.take(2).map { it.id })
            constructor.load = { DomainResult.Success(listOf(prohibited) + allowed) }
            constructor.generate = { ids ->
                DomainResult.Success(
                    fakeRecipe.copy(
                        ingredients =
                            fakeRecipe.ingredients.zip(ids).map { (row, id) ->
                                row.copy(catalogId = id, name = allowed.first { it.id == id }.name)
                            },
                    ),
                )
            }
            val model = track(constructor.model)
            model.openPicker()
            runCurrent()
            assertEquals(allowed, model.uiState.value.catalogItems)
            model.toggleIngredient(prohibited)
            model.toggleIngredient(prohibited.copy(name = "Лайм"))
            model.generate()
            assertTrue(constructor.generations.isEmpty())
            allowed.take(2).forEach(model::toggleIngredient)
            model.generate()
            runCurrent()
            assertEquals(listOf(allowed.take(2).map { it.id }), constructor.generations)
            assertIs<GenerationState.Ready>(model.uiState.value.generation)
        }

    @Test
    fun editorAddsAndUpdatesAllowedIngredientsWithoutNetwork() =
        runTest(dispatcher) {
            fixture.loadIngredients = { error("Презентационный редактор не обращается к справочнику") }
            val model = track(fixture.editorModel())
            model.open(RecipeEditorMode.Create)
            model.loadCatalog()
            model.chooseIngredient(null, "Ром", ingredientList.first().id)
            model.chooseIngredient(null, "Вода", null)
            assertTrue(checkNotNull(model.uiState.value.form).ingredients.isEmpty())

            val options = checkNotNull(model.offlineIngredients)
            assertEquals(listOf("Вода", "Тоник", "Кола", "Sprite", "Лайм", "Мята", "Сахар", "Лёд"), options.map { it.name })
            val (water, tonic) = options
            model.editName("Тоник с водой")
            model.editInstructions("Смешайте.")
            model.selectMethod(PreparationMethod.BUILD)
            model.chooseIngredient(null, "Ром", water.id)
            model.chooseIngredient(null, tonic.name, tonic.id)
            checkNotNull(model.uiState.value.form).ingredients.forEach { model.editAmount(it.id, "30") }
            model.save()
            runCurrent()
            val saved = fixture.rows.value.single()
            assertEquals(listOf(water.id, tonic.id), saved.ingredients.map { it.catalogId })
            assertEquals(listOf(water.name, tonic.name), saved.ingredients.map { it.name })
            assertEquals(1, fixture.writes)
            assertEquals(1, fixture.editorNotices.pending.value)

            model.chooseIngredient(saved.ingredients.first().id, "Ром", ingredientList.first().id)
            model.editName("Тоник со льдом")
            model.save()
            runCurrent()
            assertEquals(1, fixture.updates)
            assertEquals(
                saved.ingredients,
                fixture.rows.value
                    .single()
                    .ingredients,
            )
            assertEquals(2, fixture.editorNotices.pending.value)
        }

    @Test
    fun ordinaryModeKeepsIngredientSearchAndFreeTextEditor() =
        runTest(dispatcher) {
            val ordinary = LibraryFixture()
            val catalog = track(ordinary.catalogModel())
            runCurrent()
            assertEquals(listOf(AlcoholFilter.ALL), ordinary.featuredCalls)
            assertTrue(catalog.uiState.value.alcoholFiltersEnabled)
            assertFalse(catalog.uiState.value.presentationMode)
            catalog.selectMode(SearchMode.INGREDIENT)
            catalog.editQuery("Vodka")
            catalog.submit()
            runCurrent()
            assertEquals(listOf("Vodka"), ordinary.ingredientSearches)
            val editor = track(ordinary.editorModel())
            editor.open(RecipeEditorMode.Create)
            editor.chooseIngredient(null, "Ром", null)
            assertEquals("Ром", checkNotNull(editor.uiState.value.form).ingredients.single().name)
        }

    private fun <T : ViewModel> track(model: T): T = model.also(models::add)
}
