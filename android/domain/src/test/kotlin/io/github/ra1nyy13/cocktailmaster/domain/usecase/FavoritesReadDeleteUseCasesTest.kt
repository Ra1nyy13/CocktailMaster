package io.github.ra1nyy13.cocktailmaster.domain.usecase

import app.cash.turbine.test
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeSavedRecipeRepository
import io.github.ra1nyy13.cocktailmaster.domain.fixture.external
import io.github.ra1nyy13.cocktailmaster.domain.fixture.id
import io.github.ra1nyy13.cocktailmaster.domain.fixture.loadImport
import io.github.ra1nyy13.cocktailmaster.domain.fixture.manual
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.DeleteRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEdits
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.AddToFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.CreateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.DeleteRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.FindSavedExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.ObserveFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.UpdateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Проверяет чтение, эмиссии и локальное удаление. */
class FavoritesReadDeleteUseCasesTest {
    private val repository = FakeSavedRecipeRepository()
    private val clock = Clock.fixed(Instant.ofEpochMilli(1000), ZoneOffset.UTC)
    private val add = AddToFavoritesUseCase(repository, clock)
    private val create = CreateRecipeUseCase(repository, clock)
    private val get = GetSavedRecipeUseCase(repository)
    private val findExternal = FindSavedExternalRecipeUseCase(repository)
    private val update = UpdateRecipeUseCase(repository)
    private val delete = DeleteRecipeUseCase(repository)
    private val observe = ObserveFavoritesUseCase(repository)

    private suspend fun saved(recipe: CocktailRecipe) = assertIs<DomainResult.Success<CocktailRecipe>>(get(recipe.id)).data

    private suspend fun persist(recipe: CocktailRecipe): CocktailRecipe {
        val result =
            if (recipe.source == RecipeSource.MANUAL) create(recipe.id, RecipeEdits.from(recipe)) else add(loadImport(recipe))
        return assertIs<CreateRecipeResult.Created>(assertIs<DomainResult.Success<CreateRecipeResult>>(result).data).recipe
    }

    @Test
    internal fun readsSavedRecipeByCanonicalUuid() =
        runTest {
            val recipe = persist(manual())
            assertEquals(DomainResult.Success(recipe), get(recipe.id.uppercase()))
        }

    @Test
    internal fun missingLocalRecipeReturnsNotFound() =
        runTest {
            assertEquals(DomainResult.Failure(DomainError.NotFound), get(id(25)))
        }

    @Test
    internal fun rejectsInvalidIdWithoutRead() =
        runTest {
            assertEquals(DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.InvalidInternalId))), get("1-2-3-4-5"))
            assertEquals(0, repository.reads)
        }

    @Test
    internal fun propagatesReadError() =
        runTest {
            repository.readError = DomainError.Storage
            assertEquals(DomainResult.Failure(DomainError.Storage), get(id(25)))
        }

    @Test
    internal fun observesEmptyThenCreateThenEditThenDelete() =
        runTest {
            val draft = manual()
            observe().test {
                assertEquals(DomainResult.Success(emptyList()), awaitItem())
                val recipe = persist(draft)
                assertEquals(DomainResult.Success(listOf(recipe)), awaitItem())
                update(recipe, RecipeEdits.from(recipe).copy(name = "Локальный рецепт"))
                assertEquals(DomainResult.Success(listOf(saved(recipe))), awaitItem())
                assertEquals(DomainResult.Success(DeleteRecipeResult.DELETED), delete(recipe.id))
                assertEquals(DomainResult.Success(emptyList()), awaitItem())
            }
        }

    @Test
    internal fun observedFavoritesSortedByFirstSave() =
        runTest {
            val earlier = manual(n = 1).copy(savedAt = 100L)
            val later = manual(n = 2).copy(savedAt = 200L)
            repository.createIfAbsent(later)
            repository.createIfAbsent(earlier)
            observe().test {
                assertEquals(DomainResult.Success(listOf(later, earlier)), awaitItem())
            }
        }

    @Test
    internal fun observesFailureThenRecovery() =
        runTest {
            observe().test {
                assertEquals(DomainResult.Success(emptyList()), awaitItem())
                repository.emitFailure()
                assertEquals(DomainResult.Failure(DomainError.Storage), awaitItem())
                assertEquals(DomainResult.Success(listOf(persist(manual()))), awaitItem())
            }
        }

    @Test
    internal fun deletesOnlyTarget() =
        runTest {
            val target = persist(manual())
            val other = persist(manual(n = 20))
            assertEquals(DomainResult.Success(DeleteRecipeResult.DELETED), delete(target.id))
            assertEquals(DomainResult.Failure(DomainError.NotFound), get(target.id))
            assertEquals(DomainResult.Success(other), get(other.id))
        }

    @Test
    internal fun repeatedDeletionMeansAlreadyAbsent() =
        runTest {
            val recipe = persist(manual())
            delete(recipe.id)
            assertEquals(DomainResult.Success(DeleteRecipeResult.ALREADY_ABSENT), delete(recipe.id))
            assertEquals(2, repository.writes)
        }

    @Test
    internal fun propagatesDeleteError() =
        runTest {
            val recipe = persist(manual())
            repository.writeError = DomainError.Storage
            assertEquals(DomainResult.Failure(DomainError.Storage), delete(recipe.id))
            assertEquals(recipe, saved(recipe))
        }

    @Test
    internal fun rejectsInvalidDeleteWithoutCallingRepository() =
        runTest {
            assertIs<DomainError.Validation>(assertIs<DomainResult.Failure>(delete("invalid")).error)
            assertEquals(0, repository.deleteCalls)
        }

    @Test
    internal fun canReimportAfterDeletion() =
        runTest {
            val first = persist(external(n = 30))
            delete(first.id)
            val second = persist(external(n = 31))
            assertEquals(first.sourceRecipeId, second.sourceRecipeId)
            assertEquals(id(31), second.id)
        }

    @Test
    internal fun findsEditedLocalCopyByOriginalIdThenObservesItsAbsenceAfterDeletion() =
        runTest {
            val original = persist(external(n = 30))
            val sourceId = requireNotNull(original.sourceRecipeId)
            update(original, RecipeEdits.from(original).copy(name = "Локальное название"))
            assertEquals(DomainResult.Success(saved(original)), findExternal(" $sourceId "))
            delete(original.id)
            assertEquals(DomainResult.Success(null), findExternal(sourceId))
        }

    @Test
    internal fun validatesExternalLookupAndPropagatesStorageFailure() =
        runTest {
            repository.readError = DomainError.Storage
            assertEquals(DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.BlankExternalId))), findExternal(" "))
            assertEquals(DomainResult.Failure(DomainError.Storage), findExternal("1234"))
        }
}
