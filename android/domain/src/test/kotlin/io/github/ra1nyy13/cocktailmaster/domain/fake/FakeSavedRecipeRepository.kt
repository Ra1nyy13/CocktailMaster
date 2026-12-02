package io.github.ra1nyy13.cocktailmaster.domain.fake

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeWriteStatus
import io.github.ra1nyy13.cocktailmaster.domain.repository.SavedRecipeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class FakeSavedRecipeRepository : SavedRecipeRepository {
    private val mutex = Mutex()
    private val recipes = mutableMapOf<String, CocktailRecipe>()
    private val updates = MutableStateFlow<DomainResult<List<CocktailRecipe>>>(DomainResult.Success(emptyList()))
    var readError: DomainError? = null
    var writeError: DomainError? = null
    var beforeCreate: suspend () -> Unit = {}
    var beforeUpdate: suspend () -> Unit = {}
    var reads = 0
        private set
    var createCalls = 0
        private set
    var updateCalls = 0
        private set
    var deleteCalls = 0
        private set
    var writes = 0
        private set

    override fun observeAll() = updates

    override suspend fun getById(id: String): DomainResult<CocktailRecipe?> =
        mutex.withLock {
            reads++
            readError?.let { return@withLock DomainResult.Failure(it) }
            DomainResult.Success(recipes[key(id)])
        }

    override suspend fun findBySourceId(
        source: RecipeSource,
        sourceRecipeId: String,
    ): DomainResult<CocktailRecipe?> =
        mutex.withLock {
            readError?.let { return@withLock DomainResult.Failure(it) }
            DomainResult.Success(find(source, sourceRecipeId))
        }

    override suspend fun createIfAbsent(recipe: CocktailRecipe): DomainResult<CreateRecipeResult> {
        beforeCreate()
        return mutex.withLock {
            createCalls++
            writeError?.let { return@withLock DomainResult.Failure(it) }
            val key = key(recipe.id)
            val existing = recipes[key]
            val duplicate =
                if (recipe.source == RecipeSource.THECOCKTAILDB) {
                    find(recipe.source, requireNotNull(recipe.sourceRecipeId))
                } else {
                    existing?.takeIf { it.source == recipe.source }
                }
            if (duplicate != null) return@withLock DomainResult.Success(CreateRecipeResult.AlreadyExists(duplicate))
            if (existing != null) return@withLock DomainResult.Failure(DomainError.WriteConflict)
            recipes[key] = recipe
            changed()
            DomainResult.Success(CreateRecipeResult.Created(recipe))
        }
    }

    override suspend fun update(
        recipe: CocktailRecipe,
        expected: CocktailRecipe,
    ): DomainResult<RecipeWriteStatus> {
        beforeUpdate()
        return mutex.withLock {
            updateCalls++
            writeError?.let { return@withLock DomainResult.Failure(it) }
            val key = key(recipe.id)
            val actual = recipes[key] ?: return@withLock DomainResult.Success(RecipeWriteStatus.MISSING)
            if (actual != expected) return@withLock DomainResult.Success(RecipeWriteStatus.CONFLICT)
            recipes[key] = recipe
            changed()
            DomainResult.Success(RecipeWriteStatus.UPDATED)
        }
    }

    override suspend fun deleteById(id: String): DomainResult<Boolean> =
        mutex.withLock {
            deleteCalls++
            writeError?.let { return@withLock DomainResult.Failure(it) }
            val deleted = recipes.remove(key(id)) != null
            if (deleted) changed()
            DomainResult.Success(deleted)
        }

    fun emitFailure() {
        updates.value = DomainResult.Failure(DomainError.Storage)
    }

    private fun find(
        source: RecipeSource,
        sourceId: String,
    ): CocktailRecipe? = recipes.values.firstOrNull { it.source == source && it.sourceRecipeId == sourceId }

    private fun key(id: String): String = requireNotNull(InternalId.canonical(id))

    private fun changed() {
        writes++
        updates.value =
            DomainResult.Success(
                recipes.values.sortedWith(compareByDescending<CocktailRecipe> { it.savedAt }.thenBy { key(it.id) }),
            )
    }
}
