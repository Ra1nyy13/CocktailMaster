package io.github.ra1nyy13.cocktailmaster.presentation.editor

import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorFixture
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.RecipeSessionStore
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ingredientList
import io.github.ra1nyy13.cocktailmaster.presentation.library.LibraryFixture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class GeneratedRecipeEditorTest {
    private val dispatcher = StandardTestDispatcher()
    private val fixture = LibraryFixture()
    private val store = RecipeSessionStore()
    private val model = fixture.editorModel(store)

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun firstSaveKeepsIdentityAndSubsequentSaveUpdatesWithoutDuplicate() =
        runTest(dispatcher) {
            val original = openGenerated()
            val id = original.recipe.id
            model.editName("Личный рецепт")
            model.editInstructions("Личная инструкция")
            model.save()
            runCurrent()
            val first = fixture.rows.value.single()
            assertEquals(RecipeEditorMode.EditSaved(id), model.uiState.value.mode)
            assertEquals(original.recipe.plan, first.plan)
            assertEquals(id, first.id)
            assertEquals(original.recipe.source, first.source)
            assertEquals(1, fixture.writes)

            model.editAmount(first.ingredients.first().id, "25,5")
            model.save()
            runCurrent()
            val updated = fixture.rows.value.single()
            assertEquals(1, fixture.writes)
            assertEquals(1, fixture.updates)
            assertEquals(first.savedAt, updated.savedAt)
            assertEquals(PreparationPlan.SequentialPlan, updated.plan)
            assertTrue(model.uiState.value.reviewInstructions)
            assertEquals(updated, store.current(id))
            assertSame(original, store.find(id))
            assertEquals(2, fixture.editorNotices.pending.value)
        }

    @Test
    fun changingCompositionOnFirstSaveInvalidatesPlan() =
        runTest(dispatcher) {
            val original = openGenerated()
            val ingredient = original.recipe.ingredients.first()
            model.moveIngredient(ingredient.id, 1)
            model.save()
            runCurrent()
            val saved = fixture.rows.value.single()
            assertEquals(PreparationPlan.SequentialPlan, saved.plan)
            assertTrue(model.uiState.value.reviewInstructions)
            assertEquals(saved, store.current(original.recipe.id))
        }

    @Test
    fun writeErrorAndDuplicateKeepDirtyFormAndOriginal() =
        runTest(dispatcher) {
            val original = openGenerated()
            val id = original.recipe.id
            model.editName("Правки")
            fixture.writeError = DomainError.Storage
            model.save()
            runCurrent()
            assertEquals(DomainError.Storage, model.uiState.value.writeError)
            assertEquals(
                "Правки",
                model.uiState.value.form
                    ?.name,
            )

            fixture.writeError = null
            val existing = original.recipe.copy(name = "Существующая версия", savedAt = 19L)
            fixture.rows.value = listOf(existing)
            model.save()
            runCurrent()
            assertEquals(RecipeEditorMode.EditGenerated(id), model.uiState.value.mode)
            assertEquals(DomainError.WriteConflict, model.uiState.value.writeError)
            assertEquals(
                "Правки",
                model.uiState.value.form
                    ?.name,
            )
            assertTrue(model.uiState.value.dirty)
            assertEquals(listOf(existing), fixture.rows.value)
            assertSame(original.recipe, store.current(id))
            assertEquals(0, fixture.editorNotices.pending.value)
        }

    private suspend fun openGenerated(): ImportedRecipe {
        val original =
            assertIs<DomainResult.Success<ImportedRecipe>>(
                ConstructorFixture().generationUseCase(ingredientList.take(2).map { it.id }),
            ).data
        model.open(RecipeEditorMode.EditGenerated(store.save(original)))
        return original
    }
}
