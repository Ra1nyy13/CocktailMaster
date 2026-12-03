package io.github.ra1nyy13.cocktailmaster.data.integration

import io.github.ra1nyy13.cocktailmaster.data.fixture.LocalHttp
import io.github.ra1nyy13.cocktailmaster.data.fixture.drinks
import io.github.ra1nyy13.cocktailmaster.data.fixture.preview
import io.github.ra1nyy13.cocktailmaster.data.mapper.toDomain
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.api.CocktailDbApi
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.dto.CocktailPreviewDto
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.networkJson
import io.github.ra1nyy13.cocktailmaster.data.repository.CocktailCatalogRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholType
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class AlcoholSelectionsTest {
    @ParameterizedTest
    @CsvSource("Alcoholic,ALCOHOLIC", "non alcoholic,NON_ALCOHOLIC", "Optional alcohol,OPTIONAL", "other,UNKNOWN")
    fun preservesAlcoholData(
        value: String,
        expected: AlcoholType,
    ) {
        val raw = preview(extra = ""","strAlcoholic":" $value """")
        val item = networkJson.decodeFromString<CocktailPreviewDto>(raw).toDomain()
        assertEquals(expected, item.alcoholType)
    }

    @ParameterizedTest
    @CsvSource("ALL,c=Cocktail,UNKNOWN", "ALCOHOLIC,a=Alcoholic,ALCOHOLIC", "NON_ALCOHOLIC,a=Non_Alcoholic,NON_ALCOHOLIC")
    fun standaloneSelectionsUseOneRequestAndInferMissingData(
        filter: AlcoholFilter,
        query: String,
        type: AlcoholType,
    ) = runTest {
        LocalHttp().use { http ->
            val api = http.api(CocktailDbApi::class.java)
            val repository = CocktailCatalogRepositoryImpl(api, NetworkExecutor())
            http.enqueue(drinks(*(1..15).map { preview(id = "d$it") }.toTypedArray()))
            val items = assertIs<DomainResult.Success<List<CocktailPreview>>>(repository.getFeatured(filter)).data
            assertEquals(List(12) { type }, items.map { it.alcoholType })
            assertEquals("/api/v1/filter.php?$query", http.request().path)
            assertEquals(1, http.server.requestCount)
        }
    }

    @Test
    fun rejectsExplicitContradictionAndKeepsUnrecognizedValueUnknown() =
        runTest {
            LocalHttp().use { http ->
                val repository = CocktailCatalogRepositoryImpl(http.api(CocktailDbApi::class.java), NetworkExecutor())
                http.enqueue(drinks(preview(extra = ""","strAlcoholic":"Alcoholic"""")))
                http.enqueue(drinks(preview(extra = ""","strAlcoholic":"Something else"""")))
                assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repository.getFeatured(AlcoholFilter.NON_ALCOHOLIC))
                val items = assertIs<DomainResult.Success<List<CocktailPreview>>>(repository.getFeatured(AlcoholFilter.NON_ALCOHOLIC)).data
                assertEquals(AlcoholType.UNKNOWN, items.single().alcoholType)
            }
        }
}
