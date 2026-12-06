package io.github.ra1nyy13.cocktailmaster.data.repository

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import io.github.ra1nyy13.cocktailmaster.data.local.CocktailDatabase
import io.github.ra1nyy13.cocktailmaster.data.local.InvalidStoredRecipe
import io.github.ra1nyy13.cocktailmaster.data.local.RecipeDao
import io.github.ra1nyy13.cocktailmaster.data.local.toDomainRecipe
import io.github.ra1nyy13.cocktailmaster.data.local.toStoredRecipe
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeWriteStatus
import io.github.ra1nyy13.cocktailmaster.domain.repository.SavedRecipeRepository
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class SavedRecipeRepositoryImpl
    @Inject
    constructor(
        private val database: CocktailDatabase,
        private val dao: RecipeDao,
    ) : SavedRecipeRepository {
        // Ошибка снимка допускает восстановление на следующей инвалидации. После ошибки самого источника нужен новый коллектор.
        override fun observeAll(): Flow<DomainResult<List<CocktailRecipe>>> =
            database.invalidationTracker
                .createFlow("recipes", "recipe_ingredients", "preparation_steps")
                .map {
                    storageResult {
                        DomainResult.Success(dao.readAll().map { it.toDomainRecipe() })
                    }
                }.catch { error ->
                    if (error !is SQLiteException) throw error
                    emit(storageFailure())
                }.distinctUntilChanged()

        override suspend fun getById(id: String): DomainResult<CocktailRecipe?> =
            storageResult { DomainResult.Success(dao.readById(id)?.toDomainRecipe()) }

        override suspend fun findBySourceId(
            source: RecipeSource,
            sourceRecipeId: String,
        ): DomainResult<CocktailRecipe?> =
            storageResult { DomainResult.Success(dao.readBySource(source.name, sourceRecipeId)?.toDomainRecipe()) }

        override suspend fun createIfAbsent(recipe: CocktailRecipe): DomainResult<CreateRecipeResult> =
            storageResult {
                database.withTransaction {
                    if (recipe.source == RecipeSource.THECOCKTAILDB) {
                        val externalId = recipe.sourceRecipeId ?: throw InvalidStoredRecipe()
                        val existing = dao.readBySource(recipe.source.name, externalId)?.toDomainRecipe()
                        if (existing != null) {
                            return@withTransaction DomainResult.Success(CreateRecipeResult.AlreadyExists(existing))
                        }
                    }
                    val byId = dao.readById(recipe.id)
                    if (byId != null) {
                        val existing = byId.toDomainRecipe()
                        return@withTransaction if (recipe.source != RecipeSource.THECOCKTAILDB && recipe.source == existing.source) {
                            DomainResult.Success(CreateRecipeResult.AlreadyExists(existing))
                        } else {
                            DomainResult.Failure(DomainError.WriteConflict)
                        }
                    }

                    val stored = recipe.toStoredRecipe()
                    dao.insertRecipe(stored.recipe)
                    dao.insertIngredients(stored.ingredients)
                    dao.insertSteps(stored.steps)
                    DomainResult.Success(CreateRecipeResult.Created(recipe))
                }
            }

        override suspend fun update(
            recipe: CocktailRecipe,
            expected: CocktailRecipe,
        ): DomainResult<RecipeWriteStatus> =
            storageResult {
                database.withTransaction {
                    val actual =
                        dao.readById(recipe.id)?.toDomainRecipe()
                            ?: return@withTransaction DomainResult.Success(RecipeWriteStatus.MISSING)
                    if (actual != expected || !actual.hasSameMetadata(recipe)) {
                        return@withTransaction DomainResult.Success(RecipeWriteStatus.CONFLICT)
                    }

                    val stored = recipe.toStoredRecipe()
                    dao.updateRecipe(stored.recipe)
                    dao.deleteSteps(recipe.id)
                    dao.deleteIngredients(recipe.id)
                    dao.insertIngredients(stored.ingredients)
                    dao.insertSteps(stored.steps)
                    DomainResult.Success(RecipeWriteStatus.UPDATED)
                }
            }

        override suspend fun deleteById(id: String): DomainResult<Boolean> =
            storageResult { DomainResult.Success(dao.deleteRecipe(id) != 0) }
    }

private fun CocktailRecipe.hasSameMetadata(other: CocktailRecipe): Boolean =
    id == other.id && source == other.source && sourceRecipeId == other.sourceRecipeId && savedAt == other.savedAt

private suspend fun <T> storageResult(block: suspend () -> DomainResult<T>): DomainResult<T> =
    try {
        block()
    } catch (_: SQLiteException) {
        storageFailure()
    } catch (_: InvalidStoredRecipe) {
        storageFailure()
    }

private suspend fun storageFailure(): DomainResult.Failure {
    currentCoroutineContext().ensureActive()
    return DomainResult.Failure(DomainError.Storage)
}
