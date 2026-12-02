package io.github.ra1nyy13.cocktailmaster.domain.usecase

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeCocktailCatalog
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeSavedRecipeRepository
import io.github.ra1nyy13.cocktailmaster.domain.fixture.external
import io.github.ra1nyy13.cocktailmaster.domain.fixture.generated
import io.github.ra1nyy13.cocktailmaster.domain.fixture.id
import io.github.ra1nyy13.cocktailmaster.domain.fixture.loadImport
import io.github.ra1nyy13.cocktailmaster.domain.fixture.manual
import io.github.ra1nyy13.cocktailmaster.domain.fixture.row
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEdits
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.AddToFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.CreateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.UpdateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidationError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Проверяет локальное создание, атомарное сохранение и дедупликацию. */
class FavoritesCreateUseCasesTest {
    private val repository = FakeSavedRecipeRepository()
    private val clock = Clock.fixed(Instant.ofEpochMilli(1000), ZoneOffset.UTC)
    private val add = AddToFavoritesUseCase(repository, clock)
    private val create = CreateRecipeUseCase(repository, clock)

    @Test
    internal fun savesExternalOriginAndMeasures() =
        runTest {
            val recipe = external()
            val saved =
                assertIs<CreateRecipeResult.Created>(
                    assertIs<DomainResult.Success<CreateRecipeResult>>(add(loadImport(recipe))).data,
                ).recipe
            assertEquals(recipe.copy(savedAt = 1000), saved)
            assertEquals(IngredientQuantity.Unknown, saved.ingredients.first().quantity)
            assertEquals(1, repository.writes)
        }

    @Test
    internal fun returnsExistingForSameExternalIdDespiteDifferentInternalId() =
        runTest {
            val original = external()
            val expected =
                assertIs<CreateRecipeResult.Created>(
                    assertIs<DomainResult.Success<CreateRecipeResult>>(add(loadImport(original))).data,
                ).recipe
            assertEquals(DomainResult.Success(CreateRecipeResult.AlreadyExists(expected)), add(loadImport(external(n = 123))))
            assertEquals(1, repository.writes)
        }

    @Test
    internal fun preservesLocalEditsAndFirstSaveTime() =
        runTest {
            val original = external()
            val created = assertIs<DomainResult.Success<CreateRecipeResult>>(add(loadImport(original))).data
            val snapshot = assertIs<CreateRecipeResult.Created>(created).recipe
            val get = GetSavedRecipeUseCase(repository)
            val update = UpdateRecipeUseCase(repository)
            update(snapshot, RecipeEdits.from(snapshot).copy(name = "Локальное имя"))
            val stored = assertIs<DomainResult.Success<CocktailRecipe>>(get(snapshot.id)).data
            val later = Clock.fixed(Instant.ofEpochMilli(9000), ZoneOffset.UTC)
            assertEquals(
                DomainResult.Success(CreateRecipeResult.AlreadyExists(stored)),
                AddToFavoritesUseCase(repository, later)(loadImport(external(n = 200)), RecipeEdits.from(original).copy(name = "Черновик")),
            )
            assertEquals("Локальное имя", stored.name)
            assertEquals(1000L, stored.savedAt)
            assertEquals(2, repository.writes)
        }

    @Test
    internal fun deduplicatesGeminiByUuidIgnoringCase() =
        runTest {
            val first = generated()
            add(loadImport(first))
            val repeated =
                CocktailRecipe(
                    first.id.uppercase(),
                    first.name,
                    first.source,
                    null,
                    first.instructions,
                    first.method,
                    first.ingredients,
                    first.plan,
                    null,
                    null,
                )
            assertEquals(DomainResult.Success(CreateRecipeResult.AlreadyExists(first.copy(savedAt = 1000))), add(loadImport(repeated)))
            assertEquals(1, repository.writes)
        }

    @Test
    internal fun storesNewGenerationSeparately() =
        runTest {
            assertIs<CreateRecipeResult.Created>(assertIs<DomainResult.Success<CreateRecipeResult>>(add(loadImport(generated(n = 3)))).data)
            assertIs<CreateRecipeResult.Created>(assertIs<DomainResult.Success<CreateRecipeResult>>(add(loadImport(generated(n = 4)))).data)
            assertEquals(2, repository.writes)
        }

    @Test
    internal fun savesEditedGeminiWithSequentialPlan() =
        runTest {
            val original = generated()
            val result = add(loadImport(original), RecipeEdits.from(original).copy(method = PreparationMethod.STIR))
            val stored = assertIs<CreateRecipeResult.Created>(assertIs<DomainResult.Success<CreateRecipeResult>>(result).data).recipe
            assertEquals(PreparationPlan.SequentialPlan, stored.plan)
            assertEquals(original.id, stored.id)
            assertEquals(original.ingredients, stored.ingredients)
        }

    @Test
    internal fun rejectsInvalidExternalResponseBeforeSaving() =
        runTest {
            val catalog = FakeCocktailCatalog().apply { detailResult = DomainResult.Success(external(" ")) }
            val result = GetExternalRecipeUseCase(catalog)("10285")
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), result)
            assertEquals(0, repository.createCalls)
        }

    @Test
    internal fun rejectsNewRowDisguisedAsImportedBeforeFirstSave() =
        runTest {
            val original = loadImport(external())
            val extra = row(12, origin = IngredientOrigin.IMPORTED).copy(quantity = IngredientQuantity.Unknown)
            val edits = RecipeEdits.from(original.recipe).copy(ingredients = original.recipe.ingredients + extra)

            val result = assertIs<DomainResult.Failure>(add(original, edits))
            val errors = assertIs<DomainError.Validation>(result.error).issues

            assertContains(errors, RecipeValidationError.InvalidIngredientOrigin(2))
            assertContains(errors, RecipeValidationError.QuantityRequired(2))
            assertEquals(0, repository.createCalls)
        }

    @Test
    internal fun savesEditedExternalRecipeWithMeasuredNewRowAndOriginalMeasures() =
        runTest {
            val original = loadImport(external())
            val ingredients = original.recipe.ingredients + row(12)
            val edits = RecipeEdits.from(original.recipe).copy(ingredients = ingredients)

            val result = assertIs<DomainResult.Success<CreateRecipeResult>>(add(original, edits))
            val stored = assertIs<CreateRecipeResult.Created>(result.data).recipe

            assertEquals(ingredients, stored.ingredients)
            assertEquals(original.recipe.id, stored.id)
            assertEquals(original.recipe.sourceRecipeId, stored.sourceRecipeId)
            assertEquals(1, repository.writes)
        }

    @Test
    internal fun propagatesStorageFailureWhenImporting() =
        runTest {
            repository.writeError = DomainError.Storage
            assertEquals(DomainResult.Failure(DomainError.Storage), add(loadImport(external())))
            assertEquals(0, repository.writes)
        }

    @Test
    internal fun atomicallySavesConcurrentRequests() =
        runTest {
            val arrived = Channel<Unit>(2)
            val release = CompletableDeferred<Unit>()
            repository.beforeCreate = {
                arrived.send(Unit)
                release.await()
            }
            val results =
                coroutineScope {
                    val first = async { add(loadImport(external(n = 5))) }
                    val second = async { add(loadImport(external(n = 6))) }
                    repeat(2) { arrived.receive() }
                    release.complete(Unit)
                    listOf(first.await(), second.await())
                }.map { assertIs<DomainResult.Success<CreateRecipeResult>>(it).data }
            assertEquals(1, results.filterIsInstance<CreateRecipeResult.Created>().size)
            assertEquals(
                results.filterIsInstance<CreateRecipeResult.Created>().single().recipe,
                results.filterIsInstance<CreateRecipeResult.AlreadyExists>().single().recipe,
            )
            assertEquals(1, repository.writes)
        }

    @Test
    internal fun createsManualWithInjectedIdsAndTime() =
        runTest {
            val sequence = listOf(id(1), id(10), id(11)).iterator()
            val useCase = CreateRecipeUseCase(repository, clock, generateId = sequence::next)
            val draftId = useCase.newDraftId()
            val rows = listOf(row(1).copy(id = useCase.newDraftId()), row(2).copy(id = useCase.newDraftId()))
            val cmd = RecipeEdits.from(manual()).copy(ingredients = rows)
            val created =
                assertIs<CreateRecipeResult.Created>(
                    assertIs<DomainResult.Success<CreateRecipeResult>>(useCase(draftId, cmd)).data,
                ).recipe
            assertEquals(id(1), created.id)
            assertEquals(listOf(id(10), id(11)), created.ingredients.map { it.id })
            assertEquals(1000L, created.savedAt)
            assertEquals(RecipeSource.MANUAL, created.source)
            assertEquals(PreparationPlan.SequentialPlan, created.plan)
            assertTrue(created.ingredients.all { it.catalogId == null })
        }

    @Test
    internal fun rejectsInvalidManualBeforeWriting() =
        runTest {
            val recipe = manual()
            assertIs<DomainError.Validation>(
                assertIs<DomainResult.Failure>(create(recipe.id, RecipeEdits.from(recipe).copy(name = ""))).error,
            )
            assertEquals(0, repository.createCalls)
        }

    @Test
    internal fun repeatedFormSaveReturnsFirstVersion() =
        runTest {
            val recipe = manual()
            create(recipe.id, RecipeEdits.from(recipe))
            assertEquals(
                DomainResult.Success(CreateRecipeResult.AlreadyExists(recipe.copy(savedAt = 1000))),
                create(recipe.id.uppercase(), RecipeEdits.from(recipe).copy(name = "Другое название")),
            )
            assertEquals(1, repository.writes)
        }

    @Test
    internal fun permitsDistinctManualRecipesWithSameNameAndComposition() =
        runTest {
            val recipe = manual()
            val edits = RecipeEdits.from(recipe)
            assertIs<CreateRecipeResult.Created>(assertIs<DomainResult.Success<CreateRecipeResult>>(create(id(1), edits)).data)
            assertIs<CreateRecipeResult.Created>(assertIs<DomainResult.Success<CreateRecipeResult>>(create(id(2), edits)).data)
            assertEquals(2, repository.writes)
        }

    @Test
    internal fun manualStorageFailureLeavesNoPartialData() =
        runTest {
            val recipe = manual()
            repository.writeError = DomainError.Storage
            assertEquals(DomainResult.Failure(DomainError.Storage), create(recipe.id, RecipeEdits.from(recipe)))
            assertEquals(DomainResult.Success(null), repository.getById(recipe.id))
            assertEquals(0, repository.writes)
        }
}
