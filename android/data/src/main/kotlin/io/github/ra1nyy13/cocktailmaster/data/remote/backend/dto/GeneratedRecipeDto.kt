package io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto

import io.github.ra1nyy13.cocktailmaster.data.remote.serialization.BigDecimalSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal

@Serializable
internal data class GenerateRequestDto(
    val ingredientIds: List<String>,
)

@Serializable
internal data class GeneratedRecipeDto(
    val id: String,
    val source: GeneratedSourceDto,
    val name: String,
    val instructions: String,
    val method: PreparationMethodDto,
    val ingredients: List<GeneratedIngredientDto>,
    val plan: StructuredPlanDto,
)

@Serializable
internal enum class GeneratedSourceDto { GEMINI, }

@Serializable
internal enum class PreparationMethodDto { SHAKE, STIR, BUILD }

@Serializable
internal enum class MixingMethodDto { SHAKE, STIR }

@Serializable
internal enum class MeasurementUnitDto { ML, L, G, PCS }

@Serializable
internal data class GeneratedIngredientDto(
    val id: String,
    val catalogId: String,
    val name: String,
    val quantity: MeasuredQuantityDto,
)

@Serializable
internal data class MeasuredQuantityDto(
    @Serializable(with = BigDecimalSerializer::class)
    val amount: BigDecimal,
    val unit: MeasurementUnitDto,
)

@Serializable
internal enum class PlanTypeDto { STRUCTURED, }

@Serializable
internal data class StructuredPlanDto(
    val type: PlanTypeDto,
    val steps: List<PreparationStepDto>,
)

@Serializable
internal sealed interface PreparationStepDto {
    @Serializable
    @SerialName("INGREDIENT")
    data class IngredientStep(
        val recipeIngredientId: String,
        val action: IngredientActionDto,
    ) : PreparationStepDto

    @Serializable
    @SerialName("MIXING")
    data class MixingStep(
        val method: MixingMethodDto,
    ) : PreparationStepDto
}
