package io.github.ra1nyy13.cocktailmaster.data.remote.backend.api

import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.GenerateRequestDto
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.GeneratedRecipeDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

internal interface GenerationApi {
    @POST("generate")
    suspend fun generate(
        @Body request: GenerateRequestDto,
    ): Response<GeneratedRecipeDto>
}
