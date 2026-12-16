package io.github.ra1nyy13.cocktailmaster.data.repository

import io.github.ra1nyy13.cocktailmaster.data.mapper.toDomain
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.api.IngredientApi
import io.github.ra1nyy13.cocktailmaster.data.remote.network.CatalogRequestBudget
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkOperation
import io.github.ra1nyy13.cocktailmaster.data.remote.network.expectPayload
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.repository.IngredientCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class IngredientCatalogRepositoryImpl(
    private val api: IngredientApi,
    private val network: NetworkExecutor,
    private val maxPages: Int = 100,
    private val connectivity: ConnectivityObserver? = null,
) : IngredientCatalogRepository {
    override suspend fun getAll(): DomainResult<List<CatalogIngredient>> =
        CatalogRequestBudget(connectivity).run { loadAll(this) }

    private suspend fun loadAll(budget: CatalogRequestBudget): DomainResult<List<CatalogIngredient>> {
        val ingredients = linkedMapOf<String, CatalogIngredient>()
        var offset = 0L
        repeat(maxPages) {
            currentCoroutineContext().ensureActive()
            when (val result = loadPage(offset, budget)) {
                is DomainResult.Failure -> return result
                is DomainResult.Success -> {
                    val page = result.data
                    page.items.forEach { ingredients.putIfAbsent(it.id, it) }
                    offset += page.items.size
                    if (offset >= page.total) return DomainResult.Success(ingredients.values.toList())
                }
            }
        }
        return DomainResult.Failure(DomainError.InvalidResponse)
    }

    override suspend fun getById(id: String): DomainResult<CatalogIngredient?> {
        val key =
            InternalId.canonical(id)
                ?: return DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.InvalidInternalId)))
        val result =
            CatalogRequestBudget(connectivity).run {
                network.execute(NetworkOperation.IngredientLookup, request = { request { api.ingredient(key) } }) { dto ->
                    dto.toDomain().also { expectPayload(it.id == key) }
                }
            }
        return if (result == DomainResult.Failure(DomainError.NotFound)) DomainResult.Success(null) else result
    }

    private suspend fun loadPage(
        offset: Long,
        budget: CatalogRequestBudget,
    ): DomainResult<Page> =
        network.execute(NetworkOperation.IngredientList, request = { budget.request { api.page(PAGE_SIZE, offset) } }) { dto ->
            expectPayload(dto.limit == PAGE_SIZE && dto.offset == offset && dto.total >= 0L && dto.items.size <= PAGE_SIZE)
            expectPayload(offset <= Long.MAX_VALUE - dto.items.size)
            expectPayload(if (dto.items.isEmpty()) offset >= dto.total else offset + dto.items.size <= dto.total)
            Page(dto.items.map { it.toDomain() }, dto.total)
        }

    private data class Page(
        val items: List<CatalogIngredient>,
        val total: Long,
    )

    private companion object {
        const val PAGE_SIZE = 100
    }
}
