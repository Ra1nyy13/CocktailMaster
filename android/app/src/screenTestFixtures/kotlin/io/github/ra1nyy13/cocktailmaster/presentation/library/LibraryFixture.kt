package io.github.ra1nyy13.cocktailmaster.presentation.library

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeWriteStatus
import io.github.ra1nyy13.cocktailmaster.domain.repository.CocktailCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.IngredientCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.SavedRecipeRepository
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetFeaturedCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.SearchCocktailsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GetIngredientsUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.AddToFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.CreateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.DeleteRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.FindSavedExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.GetSavedRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.ObserveFavoritesUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites.UpdateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.ObserveShakingUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.PresentationPolicy
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CatalogViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ElapsedClock
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.fixtureId
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.favorites.FavoritesViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.FakeShakeDetector
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationSessionViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ResultViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.RecipeEditorNotices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

internal const val EXTERNAL_ID = "11000"

internal fun externalRecipe(id: String = EXTERNAL_ID): CocktailRecipe =
    CocktailRecipe(
        fixtureId(500),
        "Вечерний цитрус",
        RecipeSource.THECOCKTAILDB,
        id,
        "Смешайте сок и мяту.",
        null,
        listOf(
            RecipeIngredient(fixtureId(501), null, "Лайм", IngredientQuantity.OriginalText("1 oz"), IngredientOrigin.IMPORTED),
            RecipeIngredient(fixtureId(502), null, "Мята", IngredientQuantity.Unknown, IngredientOrigin.IMPORTED),
        ),
        PreparationPlan.SequentialPlan,
        null,
        null,
    )

internal class LibraryFixture(
    private val presentation: PresentationPolicy = PresentationPolicy(false),
) {
    val editorNotices = RecipeEditorNotices()
    val shakes = FakeShakeDetector()
    val original = externalRecipe()
    val preview = CocktailPreview(EXTERNAL_ID, original.name, null)
    val rows = MutableStateFlow<List<CocktailRecipe>>(emptyList())
    val featuredCalls = mutableListOf<AlcoholFilter>()
    val nameSearches = mutableListOf<String>()
    val ingredientSearches = mutableListOf<String>()
    val externalReads = mutableListOf<String>()
    val detailFilters = mutableListOf<AlcoholFilter>()
    val localReads = mutableListOf<String>()
    val lookups = mutableListOf<String>()
    var subscriptions = 0
        private set
    var writes = 0
        private set
    var updates = 0
        private set
    var deletes = 0
        private set

    var featured: suspend () -> DomainResult<List<CocktailPreview>> = { DomainResult.Success(listOf(preview)) }
    var searchByName: suspend (String) -> DomainResult<List<CocktailPreview>> = { DomainResult.Success(listOf(preview)) }
    var searchByIngredient: suspend (String) -> DomainResult<List<CocktailPreview>> = { DomainResult.Success(listOf(preview)) }
    var readExternal: suspend (String) -> DomainResult<CocktailRecipe?> = { DomainResult.Success(externalRecipe(it)) }
    var observe: () -> Flow<DomainResult<List<CocktailRecipe>>> = { rows.map { DomainResult.Success(it) } }
    var readError: DomainError? = null
    var writeError: DomainError? = null
    var beforeWrite: suspend () -> Unit = {}
    var beforeDelete: suspend () -> Unit = {}
    var ingredients: DomainResult<List<CatalogIngredient>> = DomainResult.Failure(DomainError.NetworkUnavailable)

    var loadIngredients: suspend () -> DomainResult<List<CatalogIngredient>> = { ingredients }

    private val catalog =
        object : CocktailCatalogRepository {
            override suspend fun getFeatured(filter: AlcoholFilter): DomainResult<List<CocktailPreview>> {
                featuredCalls += filter
                return featured()
            }

            override suspend fun searchByName(query: String): DomainResult<List<CocktailPreview>> {
                nameSearches += query
                return this@LibraryFixture.searchByName(query)
            }

            override suspend fun searchByIngredient(ingredient: String): DomainResult<List<CocktailPreview>> {
                ingredientSearches += ingredient
                return this@LibraryFixture.searchByIngredient(ingredient)
            }

            override suspend fun getDetails(
                sourceRecipeId: String,
                filter: AlcoholFilter,
            ): DomainResult<CocktailRecipe?> {
                externalReads += sourceRecipeId
                detailFilters += filter
                return readExternal(sourceRecipeId)
            }
        }

    private val local =
        object : SavedRecipeRepository {
            override fun observeAll(): Flow<DomainResult<List<CocktailRecipe>>> {
                subscriptions++
                return observe()
            }

            override suspend fun getById(id: String): DomainResult<CocktailRecipe?> {
                localReads += id
                return readError?.let { DomainResult.Failure(it) }
                    ?: DomainResult.Success(rows.value.firstOrNull { it.id.equals(id, ignoreCase = true) })
            }

            override suspend fun findBySourceId(
                source: RecipeSource,
                sourceRecipeId: String,
            ): DomainResult<CocktailRecipe?> {
                lookups += sourceRecipeId
                return readError?.let { DomainResult.Failure(it) }
                    ?: DomainResult.Success(rows.value.firstOrNull { it.source == source && it.sourceRecipeId == sourceRecipeId })
            }

            override suspend fun createIfAbsent(recipe: CocktailRecipe): DomainResult<CreateRecipeResult> {
                writes++
                beforeWrite()
                writeError?.let { return DomainResult.Failure(it) }
                val existing =
                    rows.value.firstOrNull {
                        it.id == recipe.id || recipe.source == RecipeSource.THECOCKTAILDB &&
                            it.source == recipe.source && it.sourceRecipeId == recipe.sourceRecipeId
                    }
                if (existing != null) return DomainResult.Success(CreateRecipeResult.AlreadyExists(existing))
                rows.value += recipe
                return DomainResult.Success(CreateRecipeResult.Created(recipe))
            }

            override suspend fun update(
                recipe: CocktailRecipe,
                expected: CocktailRecipe,
            ): DomainResult<RecipeWriteStatus> {
                updates++
                beforeWrite()
                writeError?.let { return DomainResult.Failure(it) }
                val current = rows.value.firstOrNull { it.id == recipe.id } ?: return DomainResult.Success(RecipeWriteStatus.MISSING)
                if (current != expected) return DomainResult.Success(RecipeWriteStatus.CONFLICT)
                rows.value = rows.value.map { if (it.id == recipe.id) recipe else it }
                return DomainResult.Success(RecipeWriteStatus.UPDATED)
            }

            override suspend fun deleteById(id: String): DomainResult<Boolean> {
                deletes++
                beforeDelete()
                writeError?.let { return DomainResult.Failure(it) }
                val retained = rows.value.filterNot { it.id.equals(id, ignoreCase = true) }
                val changed = retained.size != rows.value.size
                rows.value = retained
                return DomainResult.Success(changed)
            }
        }

    fun catalogModel(open: Boolean = true) =
        CatalogViewModel(
            GetFeaturedCocktailsUseCase(catalog),
            SearchCocktailsUseCase(catalog),
            presentation = presentation,
        ).also { if (open) it.open() }

    fun favoritesModel(open: Boolean = true) = FavoritesViewModel(ObserveFavoritesUseCase(local)).also { if (open) it.open() }

    // Подключает редактор к тому же локальному хранилищу и управляемому справочнику.
    fun editorModel(
        sessions: RecipeSessionStore = RecipeSessionStore(),
        generateId: () -> String = InternalId::generate,
    ) = RecipeEditorViewModel(
        CreateRecipeUseCase(local, generateId = generateId),
        UpdateRecipeUseCase(local),
        GetSavedRecipeUseCase(local),
        GetIngredientsUseCase(
            object : IngredientCatalogRepository {
                override suspend fun getAll() = loadIngredients()

                override suspend fun getById(id: String) = DomainResult.Success(null)
            },
        ),
        editorNotices,
        AddToFavoritesUseCase(local),
        sessions,
        presentation = presentation,
    )

    suspend fun externalOriginal(): ImportedRecipe =
        checkNotNull((GetExternalRecipeUseCase(catalog)(EXTERNAL_ID) as? DomainResult.Success)?.data)

    fun resultModel(sessions: RecipeSessionStore) =
        ResultViewModel(sessions, AddToFavoritesUseCase(local), FindSavedExternalRecipeUseCase(local), editorNotices)

    fun sessionModel(sessions: RecipeSessionStore) = PreparationSessionViewModel(sessions, GetSavedRecipeUseCase(local))

    fun preparationModel(clock: ElapsedClock? = null) =
        PreparationViewModel(
            BuildPreparationSequenceUseCase(),
            ObserveShakingUseCase(shakes),
            clock ?: ElapsedClock { System.nanoTime() / 1_000_000L },
        )

    fun detailsModel() =
        RecipeDetailsViewModel(
            GetExternalRecipeUseCase(catalog),
            GetSavedRecipeUseCase(local),
            FindSavedExternalRecipeUseCase(local),
            AddToFavoritesUseCase(local),
            DeleteRecipeUseCase(local),
            presentation,
        )
}
