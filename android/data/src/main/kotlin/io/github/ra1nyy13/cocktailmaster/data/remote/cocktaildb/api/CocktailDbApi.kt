package io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.api

import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.dto.CocktailDto
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.dto.CocktailPreviewDto
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.dto.DrinksDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

internal interface CocktailDbApi {
    @GET("search.php")
    suspend fun searchByName(
        @Query("s") name: String,
    ): Response<DrinksDto<CocktailPreviewDto>>

    @GET("filter.php")
    suspend fun searchByIngredient(
        @Query("i") ingredient: String,
    ): Response<DrinksDto<CocktailPreviewDto>>

    @GET("lookup.php")
    suspend fun details(
        @Query("i") id: String,
    ): Response<DrinksDto<CocktailDto>>

    @GET("filter.php")
    suspend fun byCategory(
        @Query("c") category: String,
    ): Response<DrinksDto<CocktailPreviewDto>>

    @GET("filter.php")
    suspend fun byAlcohol(
        @Query("a") alcohol: String,
    ): Response<DrinksDto<CocktailPreviewDto>>
}
