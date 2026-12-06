package io.github.ra1nyy13.cocktailmaster.data.local

import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidator

internal class InvalidStoredRecipe : RuntimeException("Некорректный агрегат локального рецепта")

private val storageValidator = RecipeValidator()

internal fun CocktailRecipe.toStoredRecipe(): RecipeWithDetails {
    val date = savedAt ?: throw InvalidStoredRecipe()
    validateForStorage()
    val root = RecipeEntity(id, name, source.name, sourceRecipeId, instructions, method?.name, plan.storageType(), date, imageUrl)
    val rows = ingredients.mapIndexed { position, ingredient -> ingredient.toStoredRow(id, position) }
    val steps = (plan as? PreparationPlan.StructuredPlan)?.steps.orEmpty()
    return RecipeWithDetails(root, rows, steps.mapIndexed { position, step -> step.toStoredRow(id, position) })
}

internal fun RecipeWithDetails.toDomainRecipe(): CocktailRecipe {
    val key = InternalId.canonical(recipe.id) ?: throw InvalidStoredRecipe()
    val rows =
        ingredients.mapIndexed { index, row ->
            requireStored(index == row.position && key == InternalId.canonical(row.recipeId))
            row.toDomainRow()
        }
    val plan =
        when (recipe.planType) {
            "SEQUENTIAL" -> {
                requireStored(steps.isEmpty())
                PreparationPlan.SequentialPlan
            }
            "STRUCTURED" ->
                PreparationPlan.StructuredPlan(
                    steps.mapIndexed { index, step ->
                        requireStored(index == step.position && key == InternalId.canonical(step.recipeId))
                        step.toDomainStep()
                    },
                )
            else -> throw InvalidStoredRecipe()
        }
    return CocktailRecipe(
        id = recipe.id,
        name = recipe.name,
        source = recipe.source.storedEnum(),
        sourceRecipeId = recipe.sourceRecipeId,
        instructions = recipe.instructions,
        method = recipe.method?.storedEnum<PreparationMethod>(),
        ingredients = rows,
        plan = plan,
        savedAt = recipe.savedAt,
        imageUrl = recipe.imageUrl,
    ).also { it.validateForStorage() }
}

private fun CocktailRecipe.validateForStorage() {
    val issues =
        if (source == RecipeSource.MANUAL) {
            storageValidator.validateForManualCreation(this)
        } else {
            storageValidator.validateForImport(this)
        }
    requireStored(issues.isEmpty())
}

private fun PreparationPlan.storageType(): String =
    when (this) {
        PreparationPlan.SequentialPlan -> "SEQUENTIAL"
        is PreparationPlan.StructuredPlan -> "STRUCTURED"
    }

private fun RecipeIngredient.toStoredRow(
    recipeId: String,
    position: Int,
): RecipeIngredientEntity {
    val measured = quantity as? IngredientQuantity.Measured
    return RecipeIngredientEntity(
        recipeId = recipeId,
        id = id,
        position = position,
        catalogId = catalogId,
        name = name,
        origin = origin.name,
        quantityType =
            when (quantity) {
                is IngredientQuantity.Measured -> "MEASURED"
                is IngredientQuantity.OriginalText -> "ORIGINAL_TEXT"
                IngredientQuantity.Unknown -> "UNKNOWN"
            },
        amount = measured?.amount?.toString(),
        unit = measured?.unit?.name,
        originalText = (quantity as? IngredientQuantity.OriginalText)?.text,
    )
}

private fun RecipeIngredientEntity.toDomainRow(): RecipeIngredient {
    val quantity =
        when (quantityType) {
            "MEASURED" -> {
                requireStored(originalText == null)
                val value = amount?.toBigDecimalOrNull() ?: throw InvalidStoredRecipe()
                IngredientQuantity.Measured(value, unit?.storedEnum<MeasurementUnit>() ?: throw InvalidStoredRecipe())
            }
            "ORIGINAL_TEXT" -> {
                requireStored(amount == null && unit == null)
                IngredientQuantity.OriginalText(originalText ?: throw InvalidStoredRecipe())
            }
            "UNKNOWN" -> {
                requireStored(amount == null && unit == null && originalText == null)
                IngredientQuantity.Unknown
            }
            else -> throw InvalidStoredRecipe()
        }
    return RecipeIngredient(id, catalogId, name, quantity, origin.storedEnum())
}

private fun PreparationStep.toStoredRow(
    recipeId: String,
    position: Int,
): PreparationStepEntity =
    when (this) {
        is PreparationStep.IngredientStep -> PreparationStepEntity(recipeId, position, "INGREDIENT", recipeIngredientId, action.name, null)
        is PreparationStep.MixingStep -> PreparationStepEntity(recipeId, position, "MIXING", null, null, method.name)
    }

private fun PreparationStepEntity.toDomainStep(): PreparationStep =
    when (stepType) {
        "INGREDIENT" -> {
            requireStored(mixingMethod == null)
            PreparationStep.IngredientStep(
                recipeIngredientId ?: throw InvalidStoredRecipe(),
                action?.storedEnum<IngredientAction>() ?: throw InvalidStoredRecipe(),
            )
        }
        "MIXING" -> {
            requireStored(recipeIngredientId == null && action == null)
            PreparationStep.MixingStep(mixingMethod?.storedEnum<MixingMethod>() ?: throw InvalidStoredRecipe())
        }
        else -> throw InvalidStoredRecipe()
    }

private inline fun <reified E : Enum<E>> String.storedEnum(): E =
    enumValues<E>().firstOrNull { it.name == this } ?: throw InvalidStoredRecipe()

private fun requireStored(condition: Boolean) {
    if (!condition) throw InvalidStoredRecipe()
}
