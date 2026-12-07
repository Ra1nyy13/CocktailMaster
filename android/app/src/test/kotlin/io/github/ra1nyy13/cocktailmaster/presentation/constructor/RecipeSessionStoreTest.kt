package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

internal class RecipeSessionStoreTest {
    @Test
    fun retainsOriginalImportedRecipeUntilMatchingSessionIsFinished() =
        runTest {
            val fixture = ConstructorFixture()
            val store = fixture.sessions
            val ids = ingredientList.take(2).map { it.id }
            val original = assertIs<DomainResult.Success<ImportedRecipe>>(fixture.generationUseCase(ids)).data
            val id = store.save(original)
            assertEquals(original.recipe.id, id)
            assertSame(original, store.find(id.uppercase()))
            assertNull(store.find(fixtureId(99)))
            store.finish(fixtureId(99))
            assertSame(original, store.find(id))
            store.finish(id.uppercase())
            assertNull(store.find(id))
        }
}
