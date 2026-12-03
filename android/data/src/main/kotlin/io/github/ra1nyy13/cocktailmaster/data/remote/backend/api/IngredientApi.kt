package io.github.ra1nyy13.cocktailmaster.data.remote.backend.api

import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.IngredientDto
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.IngredientPageDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

internal interface IngredientApi {
    @GET("ingredients")
    suspend fun page(
        @Query("limit") limit: Int,
        @Query("offset") offset: Long,
    ): Response<IngredientPageDto>

    @GET("ingredients/{id}")
    suspend fun ingredient(
        @Path("id") id: String,
    ): Response<IngredientDto>
}
