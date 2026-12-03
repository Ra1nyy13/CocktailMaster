package io.github.ra1nyy13.cocktailmaster.domain.usecase

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeCocktailCatalog
import io.github.ra1nyy13.cocktailmaster.domain.fixture.external
import io.github.ra1nyy13.cocktailmaster.domain.fixture.manual
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.SearchMode
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetFeaturedCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.SearchCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

/** Проверяет маршрутизацию запросов, исходные данные и ошибки внешнего каталога. */
class CatalogUseCasesTest {
    private val repository = FakeCocktailCatalog()
    private val search = SearchCocktailsUseCase(repository)
    private val details = GetExternalRecipeUseCase(repository)
    private val featured = GetFeaturedCocktailsUseCase(repository)
    private val preview = CocktailPreview("10285", "Рецепт", null)
    private val empty = DomainResult.Success(emptyList<CocktailPreview>())
    private val offline = DomainResult.Failure(DomainError.NetworkUnavailable)

    @Test
    internal fun searchesByName() =
        runTest {
            repository.searchResult = DomainResult.Success(listOf(preview))
            assertEquals(repository.searchResult, search(" Лайм   тоник ", SearchMode.NAME))
            assertEquals(listOf("name" to "Лайм   тоник"), repository.requests)
        }

    @Test
    internal fun searchesByIngredient() =
        runTest {
            assertEquals(empty, search(" лёд ", SearchMode.INGREDIENT))
            assertEquals(listOf("ingredient" to "лёд"), repository.requests)
        }

    @Test
    internal fun rejectsBlankSearchWithoutLookup() =
        runTest {
            assertEquals(
                DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.BlankQuery))),
                search(" 	", SearchMode.NAME),
            )
            assertEquals(emptyList(), repository.requests)
        }

    @Test
    internal fun propagatesSearchError() =
        runTest {
            repository.searchResult = offline
            assertSame(offline, search("Лёд", SearchMode.NAME))
        }

    @Test
    internal fun acceptsNonUuidExternalIdAndPreservesDetails() =
        runTest {
            val recipe = external("10285")
            repository.detailResult = DomainResult.Success(recipe)
            assertEquals(recipe, assertIs<DomainResult.Success<ImportedRecipe>>(details(" 10285 ")).data.recipe)
            assertEquals(listOf("details" to "10285"), repository.requests)
        }

    @Test
    internal fun rejectsBlankExternalId() =
        runTest {
            assertEquals(DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.BlankExternalId))), details(" "))
            assertEquals(emptyList(), repository.requests)
        }

    @Test
    internal fun returnsNotFound() =
        runTest {
            assertEquals(DomainResult.Failure(DomainError.NotFound), details("1701"))
        }

    @Test
    internal fun propagatesDetailsError() =
        runTest {
            repository.detailResult = offline
            assertSame(offline, details("10285"))
        }

    @Test
    internal fun rejectsDifferentExternalRecipe() =
        runTest {
            repository.detailResult = DomainResult.Success(external("999"))
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), details("10285"))
        }

    @Test
    internal fun rejectsWrongSource() =
        runTest {
            repository.detailResult = DomainResult.Success(manual())
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), details("10285"))
        }

    @Test
    internal fun getsFeatured() =
        runTest {
            repository.featuredResult = DomainResult.Success(listOf(preview))
            assertEquals(repository.featuredResult, featured())
        }

    @Test
    internal fun acceptsEmptyFeatured() =
        runTest {
            assertEquals(empty, featured())
        }

    @Test
    internal fun propagatesFeaturedError() =
        runTest {
            repository.featuredResult = offline
            assertSame(offline, featured())
        }

    @Test
    internal fun forwardsFilterToFeaturedCatalog() =
        runTest {
            repository.featuredResult = DomainResult.Success(listOf(preview))
            assertEquals(repository.featuredResult, featured(AlcoholFilter.NON_ALCOHOLIC))
            assertEquals(AlcoholFilter.NON_ALCOHOLIC, repository.lastFeaturedFilter)
            assertEquals(repository.featuredResult, featured())
            assertEquals(AlcoholFilter.ALL, repository.lastFeaturedFilter)
        }
}
