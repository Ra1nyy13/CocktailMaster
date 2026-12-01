package service

import kotlinx.serialization.json.*
import service.model.DraftStep
import service.model.RecipeDraft
import support.catalog
import support.recipeDraft
import kotlin.test.*
import kotlin.uuid.Uuid

/** Фиксирует правила проверки черновика без сети и БД. */
class RecipeValidatorTest {
    private val validator = RecipeValidator()
    private val selected = catalog()
    private val draft = recipeDraft(selected.take(2))

    /** Проверяет отказ по правилам рецепта. */
    private fun reject(input: RecipeDraft) {
        assertFailsWith<RuntimeException> { validator.validate(input, selected) }
    }

    /** Каждый метод сохраняется в проверенном результате. */
    @Test fun acceptsPreparationMethods() {
        for (method in listOf("BUILD", "STIR", "SHAKE")) {
            val result = validator.validate(recipeDraft(selected, method), selected)
            assertEquals(method, result.getValue("method").jsonPrimitive.content)
        }
    }

    /** Допускает подмножество и верхнюю границу, отклоняет размер вне диапазона. */
    @Test fun checksIngredientCount() {
        assertEquals(2, validator.validate(draft, selected).getValue("ingredients").jsonArray.size)
        val large = catalog(9)
        assertEquals(8, validator.validate(recipeDraft(large.take(8)), large).getValue("ingredients").jsonArray.size)
        reject(recipeDraft(selected.take(1)))
        assertFailsWith<RuntimeException> { validator.validate(recipeDraft(large), large) }
    }

    /** Запрещает повторяющиеся и неизвестные UUID. */
    @Test fun checksIngredientIds() {
        reject(recipeDraft(listOf(selected.first(), selected.first())))
        reject(recipeDraft(listOf(selected.first(), catalog(1).single())))
    }

    /** Количество должно быть конечным и строго положительным. */
    @Test fun checksAmounts() {
        for (amount in listOf(0.0, -0.5, Double.NaN, Double.POSITIVE_INFINITY)) {
            reject(draft.copy(ingredients = draft.ingredients.map { it.copy(amount = amount) }))
        }
    }

    /** Поддерживает только четыре единицы измерения контракта. */
    @Test fun checksUnits() {
        for (unit in listOf("ML", "L", "G", "PCS")) {
            validator.validate(draft.copy(ingredients = draft.ingredients.map { it.copy(unit = unit) }), selected)
        }
        reject(draft.copy(ingredients = draft.ingredients.map { it.copy(unit = "UNKNOWN") }))
    }

    /** Имя, инструкция и метод обязательны. */
    @Test fun checksRecipeFields() {
        reject(draft.copy(name = " "))
        reject(draft.copy(instructions = ""))
        reject(draft.copy(method = "OTHER"))
    }

    /** Проверяет разрешения, ровно один ADD и соответствие шагов выбранному составу. */
    @Test fun checksIngredientSteps() {
        reject(draft.copy(steps = draft.steps.drop(1)))
        reject(draft.copy(steps = draft.steps + draft.steps.first()))
        reject(draft.copy(steps = draft.steps + draft.steps.first().copy(action = "MUDDLE")))
        reject(draft.copy(steps = draft.steps + DraftStep("INGREDIENT", selected.last().id.toString(), "SLICE")))
    }

    /** MIXING соответствует методу, для BUILD смешивание запрещено. */
    @Test fun checksMixing() {
        val stirred = recipeDraft(selected.take(2), "STIR")
        reject(stirred.copy(steps = draft.steps))
        reject(stirred.copy(steps = draft.steps + DraftStep("MIXING", method = "SHAKE")))
        reject(draft.copy(steps = stirred.steps))
        val mixing = stirred.steps.last()
        val repeated = stirred.copy(steps = listOf(mixing) + stirred.steps)
        val output = validator.validate(repeated, selected)
        val steps = output.getValue("plan").jsonObject.getValue("steps").jsonArray
        assertEquals(listOf("MIXING", "INGREDIENT", "INGREDIENT", "MIXING"),
            steps.map { it.jsonObject.getValue("type").jsonPrimitive.content })
    }

    /** Сверяет имена каталога и UUID строк, на которые указывают шаги. */
    @Test fun linksStepsToGeneratedRows() {
        val output = validator.validate(draft, selected)
        val portions = output.getValue("ingredients").jsonArray.map { it.jsonObject }
        assertEquals(selected.take(2).map { it.name }, portions.map { it.getValue("name").jsonPrimitive.content })
        val ids = portions.map { Uuid.parse(it.getValue("id").jsonPrimitive.content) }
        assertEquals(2, ids.distinct().size)
        val steps = output.getValue("plan").jsonObject.getValue("steps").jsonArray
        assertEquals(ids, steps.map { Uuid.parse(it.jsonObject.getValue("recipeIngredientId").jsonPrimitive.content) })
    }
}
