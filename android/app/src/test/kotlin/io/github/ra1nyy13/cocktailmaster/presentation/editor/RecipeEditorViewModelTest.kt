package io.github.ra1nyy13.cocktailmaster.presentation.editor

import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.fixtureId
import io.github.ra1nyy13.cocktailmaster.presentation.library.LibraryFixture
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.math.BigDecimal
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class RecipeEditorViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val fixture = LibraryFixture()
    private lateinit var model: RecipeEditorViewModel
    private val state get() = model.uiState.value
    private val rows get() = checkNotNull(state.form).ingredients

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(dispatcher)
        model = fixture.editorModel()
    }

    @AfterTest
    fun resetMain() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun firstSaveCreatesOnceAndFurtherSavesUseUpdatedSnapshot() =
        runTest(dispatcher) {
            openNew()
            repeat(9) { index -> add("Продукт ${index + 1}", if (index == 0) "1,25" else "0.5") }
            model.loadCatalog()
            val release = CompletableDeferred<Unit>()
            fixture.beforeWrite = { release.await() }
            model.save()
            model.save()
            model.editName("Слишком поздно")
            runCurrent()
            assertTrue(state.writing)
            assertEquals(1, fixture.writes)
            assertEquals(LoadState.Error(DomainError.NetworkUnavailable), state.catalog)
            release.complete(Unit)
            runCurrent()
            val created = fixture.rows.value.single()
            assertEquals(RecipeEditorMode.EditSaved(created.id), state.mode)
            assertEquals(IngredientQuantity.Measured(BigDecimal("1.25"), MeasurementUnit.ML), created.ingredients.first().quantity)
            assertEquals(9, created.ingredients.size)
            assertTrue(state.saved)
            assertFalse(state.dirty)
            assertEquals(1, fixture.editorNotices.pending.value)

            model.editName("Новое название")
            model.save()
            runCurrent()
            model.editInstructions("Новая инструкция")
            model.save()
            runCurrent()
            model.save()
            runCurrent()
            assertEquals(1, fixture.writes)
            assertEquals(2, fixture.updates)
            assertEquals(
                created.id,
                fixture.rows.value
                    .single()
                    .id,
            )
            assertEquals(
                created.savedAt,
                fixture.rows.value
                    .single()
                    .savedAt,
            )
            assertEquals(3, fixture.editorNotices.pending.value)
            repeat(4) { fixture.editorNotices.acknowledgeDrawn() }
            assertEquals(0, fixture.editorNotices.pending.value)
        }

    @Test
    fun validationKeepsRowErrorsAttachedByIdWhenReordered() =
        runTest(dispatcher) {
            model.open(RecipeEditorMode.Create)
            val bad = add("Лайм", "1,2.3")
            model.save()
            runCurrent()
            assertTrue(state.errors.name)
            assertTrue(state.errors.instructions)
            assertTrue(state.errors.method)
            assertTrue(state.errors.ingredients)
            assertTrue(
                state.errors.rows
                    .getValue(bad)
                    .quantity,
            )
            val good = add("Мята", "2")
            model.moveIngredient(bad, 1)
            assertEquals(listOf(good, bad), rows.map { it.id })
            assertTrue(
                state.errors.rows
                    .getValue(bad)
                    .quantity,
            )
            model.editAmount(bad, "0")
            model.save()
            runCurrent()
            assertTrue(
                state.errors.rows
                    .getValue(bad)
                    .quantity,
            )
            assertEquals(0, fixture.writes)
        }

    @Test
    fun externalEditRetainsOriginalMeasuresAndMetadataUntilExplicitlyReplaced() =
        runTest(dispatcher) {
            val original = fixture.original.copy(savedAt = 101L, imageUrl = "https://example.test/recipe.jpg")
            fixture.rows.value = listOf(original)
            model.open(RecipeEditorMode.EditSaved(original.id))
            runCurrent()
            model.editName("Локальная версия")
            model.moveIngredient(rows.last().id, -1)
            model.save()
            runCurrent()
            val reordered = fixture.rows.value.single()
            assertEquals(original.ingredients.reversed(), reordered.ingredients)
            assertEquals(original.copy(name = reordered.name, ingredients = reordered.ingredients), reordered)

            val measuredId = rows.first().id
            val replacedId = rows.last().id
            model.useMeasuredQuantity(measuredId)
            model.editAmount(measuredId, "3,5")
            model.selectUnit(measuredId, MeasurementUnit.G)
            model.chooseIngredient(replacedId, "Апельсин", fixtureId(88))
            val replacement = rows.last()
            assertNotEquals(replacedId, replacement.id)
            assertEquals(IngredientOrigin.USER_ADDED, replacement.origin)
            model.editAmount(replacement.id, "1")
            model.save()
            runCurrent()
            val updated = fixture.rows.value.single()
            assertEquals(measuredId, updated.ingredients.first().id)
            assertEquals(IngredientQuantity.Measured(BigDecimal("3.5"), MeasurementUnit.G), updated.ingredients.first().quantity)
            assertEquals(replacement.id, updated.ingredients.last().id)
            assertEquals(fixtureId(88), updated.ingredients.last().catalogId)
            assertEquals(original.sourceRecipeId, updated.sourceRecipeId)
            assertEquals(original.savedAt, updated.savedAt)
            assertEquals(original.imageUrl, updated.imageUrl)
        }

    @Test
    fun meaningfulGeminiChangeResetsPlanAndLeavesInstructionIntact() =
        runTest(dispatcher) {
            val rows =
                fixture.original.ingredients.map {
                    it.copy(catalogId = it.id, quantity = IngredientQuantity.Measured(BigDecimal.TEN, MeasurementUnit.ML))
                }
            val plan = PreparationPlan.StructuredPlan(rows.map { PreparationStep.IngredientStep(it.id, IngredientAction.ADD) })
            val original =
                CocktailRecipe(
                    id = fixture.original.id,
                    name = fixture.original.name,
                    instructions = fixture.original.instructions,
                    source = RecipeSource.GEMINI,
                    sourceRecipeId = null,
                    ingredients = rows,
                    method = PreparationMethod.BUILD,
                    plan = plan,
                    savedAt = 1L,
                    imageUrl = null,
                )
            fixture.rows.value = listOf(original)
            model.open(RecipeEditorMode.EditSaved(original.id))
            runCurrent()
            model.editName("Другое название")
            model.save()
            runCurrent()
            assertEquals(
                plan,
                fixture.rows.value
                    .single()
                    .plan,
            )
            assertFalse(state.reviewInstructions)
            model.selectMethod(PreparationMethod.STIR)
            model.save()
            runCurrent()
            val updated = fixture.rows.value.single()
            assertEquals(PreparationPlan.SequentialPlan, updated.plan)
            assertEquals(original.instructions, updated.instructions)
            assertTrue(state.reviewInstructions)
        }

    @Test
    fun conflictNotFoundAndStorageFailureKeepTheDraftWithoutNotices() =
        runTest(dispatcher) {
            val initial = fixture.original.copy(savedAt = 7L)
            fixture.rows.value = listOf(initial)
            model.open(RecipeEditorMode.EditSaved(initial.id))
            runCurrent()
            model.editName("Мои правки")
            val draft = state.form
            fixture.writeError = DomainError.Storage
            model.save()
            runCurrent()
            assertEquals(DomainError.Storage, state.writeError)
            fixture.writeError = null
            fixture.rows.value = listOf(initial.copy(name = "Другая запись"))
            model.save()
            runCurrent()
            assertEquals(DomainError.WriteConflict, state.writeError)
            fixture.rows.value = emptyList()
            model.save()
            runCurrent()
            assertEquals(DomainError.NotFound, state.writeError)
            model.retryRead()
            model.open(RecipeEditorMode.EditSaved(initial.id))
            assertEquals(draft, state.form)
            assertEquals(0, fixture.editorNotices.pending.value)
            assertTrue(state.dirty)
        }

    @Test
    fun duplicateCreationRetainsInputWithoutSuccessNotice() =
        runTest(dispatcher) {
            var nextId = 700
            model = fixture.editorModel { fixtureId(nextId++) }
            openNew()
            add("Джин", "40")
            add("Лайм", "20")
            val existing =
                CocktailRecipe(
                    id = fixtureId(700),
                    name = "Существующий рецепт",
                    source = RecipeSource.MANUAL,
                    sourceRecipeId = null,
                    instructions = fixture.original.instructions,
                    method = PreparationMethod.BUILD,
                    ingredients = emptyList(),
                    plan = PreparationPlan.SequentialPlan,
                    savedAt = 1L,
                    imageUrl = null,
                )
            fixture.rows.value = listOf(existing)
            model.save()
            runCurrent()
            assertEquals(RecipeEditorMode.Create, state.mode)
            assertEquals(DomainError.WriteConflict, state.writeError)
            assertEquals(listOf(existing), fixture.rows.value)
            assertEquals(0, fixture.editorNotices.pending.value)
            assertTrue(state.dirty)
        }

    @Test
    fun manualCompositionChangePromptsInstructionReview() =
        runTest(dispatcher) {
            openNew()
            val gin = add("Джин", "40")
            add("Лайм", "20")
            model.save()
            runCurrent()
            assertFalse(state.reviewInstructions)
            val original = fixture.rows.value.single()

            model.editAmount(gin, "50")
            model.save()
            runCurrent()
            val updated = fixture.rows.value.single()
            assertTrue(state.reviewInstructions)
            assertEquals(RecipeSource.MANUAL, updated.source)
            assertEquals(original.instructions, updated.instructions)
            assertEquals(PreparationPlan.SequentialPlan, updated.plan)
        }

    @Test
    fun externalCompositionChangePromptsInstructionReview() =
        runTest(dispatcher) {
            val original = fixture.original.copy(savedAt = 18L)
            fixture.rows.value = listOf(original)
            model.open(RecipeEditorMode.EditSaved(original.id))
            runCurrent()
            model.editName("Локальная версия")
            model.save()
            runCurrent()
            assertFalse(state.reviewInstructions)

            model.moveIngredient(original.ingredients.last().id, -1)
            model.save()
            runCurrent()
            val updated = fixture.rows.value.single()
            assertTrue(state.reviewInstructions)
            assertEquals(RecipeSource.THECOCKTAILDB, updated.source)
            assertEquals(original.instructions, updated.instructions)
            assertEquals(original.ingredients.reversed(), updated.ingredients)
        }

    @Test
    fun undrawnNoticesRemainQueuedAfterEditorIsClosed() =
        runTest(dispatcher) {
            openNew()
            add("Джин", "40")
            add("Лайм", "20")
            model.save()
            runCurrent()
            fixture.editorNotices.acknowledgeDrawn()
            repeat(2) {
                model.editName("Коктейль ${it + 1}")
                model.save()
                runCurrent()
            }
            model.viewModelScope.cancel()
            model = fixture.editorModel()
            model.open(
                RecipeEditorMode.EditSaved(
                    fixture.rows.value
                        .single()
                        .id,
                ),
            )
            runCurrent()
            assertEquals(2, fixture.editorNotices.pending.value)
            fixture.editorNotices.acknowledgeDrawn()
            assertEquals(1, fixture.editorNotices.pending.value)
            fixture.editorNotices.acknowledgeDrawn()
            assertEquals(0, fixture.editorNotices.pending.value)
            assertEquals(1, fixture.writes)
            assertEquals(2, fixture.updates)
        }

    private fun openNew() {
        model.open(RecipeEditorMode.Create)
        model.editName("Вечерний цитрус")
        model.editInstructions("Смешайте ингредиенты.")
        model.selectMethod(PreparationMethod.BUILD)
    }

    private fun add(
        name: String,
        amount: String,
    ): String {
        model.chooseIngredient(null, name, null)
        return rows.last().id.also { model.editAmount(it, amount) }
    }
}
