package io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class ErrorResponseDto(
    val error: BackendErrorDto,
)

@Serializable
internal data class BackendErrorDto(
    val code: String,
    val message: String,
    val details: List<ErrorDetailDto>,
)

@Serializable
internal data class ErrorDetailDto(
    val reason: String,
    val message: String,
    val field: String? = null,
)
