package io.github.ra1nyy13.cocktailmaster.presentation.library

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.Choreographer
import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CATALOG_LIST_TAG
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorFixture
import io.github.ra1nyy13.cocktailmaster.presentation.favorites.FAVORITES_LIST_TAG
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.AppNavigation
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.AppearanceActions
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.CatalogRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.ExternalRecipeRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.FavoritesRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.LibraryModels
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparationRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.SavedRecipeRoute
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.testing.ConstructorTestActivity
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
internal class LibraryNavigationTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val fixture = LibraryFixture()
    private val constructor = ConstructorFixture()
    private var preferences by mutableStateOf(AppSettings())
    private var maxHeight by mutableStateOf(Dp.Infinity)
    private lateinit var activity: ActivityScenario<ConstructorTestActivity>
    private lateinit var nav: NavHostController
    private lateinit var detailsModel: RecipeDetailsViewModel

    @Volatile
    private var orientation = Configuration.ORIENTATION_UNDEFINED

    @After
    fun close() {
        if (::activity.isInitialized) activity.close()
        ConstructorTestActivity.testContent = null
    }

    @Test
    fun imeSearchAndDraftSurviveDetailsRotationAndSectionSwitches() {
        val cards =
            listOf(
                fixture.preview,
                CocktailPreview("11001", "Мохито", null),
                CocktailPreview("11002", "Цитрусовый вечер", null),
            )
        fixture.featured = { DomainResult.Success(cards) }
        fixture.searchByIngredient = { DomainResult.Success(cards) }
        start()
        section("Каталог")
        route<CatalogRoute>()
        gridItem(CATALOG_LIST_TAG, fixture.preview.name).assertIsDisplayed()
        capture("catalog-featured-portrait")
        compose.runOnIdle { assertTrue(fixture.externalReads.isEmpty()) }
        compose.onNodeWithTag(CATALOG_LIST_TAG).performScrollToIndex(0)
        compose.onNodeWithText("Алкогольные").assertIsNotEnabled()
        compose.onNodeWithText("По ингредиенту").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("lime")
        compose.runOnIdle { assertTrue(fixture.ingredientSearches.isEmpty()) }
        compose.onNode(hasSetTextAction()).performImeAction()
        gridItem(CATALOG_LIST_TAG, "Результаты поиска").assertIsDisplayed()
        openExternal()
        compose.onNodeWithText("1 oz").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Не указано").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Не указан").performScrollTo().assertIsDisplayed()
        back()
        route<CatalogRoute>()
        rotate(landscape = true)
        route<CatalogRoute>()
        gridItem(CATALOG_LIST_TAG, fixture.preview.name).assertIsDisplayed()
        capture("catalog-results-landscape")
        section("Избранное")
        route<FavoritesRoute>()
        section("Каталог")
        route<CatalogRoute>()
        compose.onNodeWithTag(CATALOG_LIST_TAG).performScrollToIndex(0)
        compose.onNode(hasSetTextAction() and hasText("lime")).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf("lime"), fixture.ingredientSearches)
            assertEquals(listOf(EXTERNAL_ID), fixture.externalReads)
            assertEquals(1, fixture.featuredCalls.size)
        }
    }

    @Test
    fun showsCatalogFailureAndEmptyRetryWithTheSameExplicitQuery() {
        fixture.searchByName = { DomainResult.Failure(DomainError.NetworkUnavailable) }
        start()
        section("Каталог")
        compose.onNode(hasSetTextAction()).performTextInput("missing")
        compose.onNodeWithContentDescription("Найти").performClick()
        gridItem(CATALOG_LIST_TAG, "Нет подключения к интернету.").assertIsDisplayed()
        capture("catalog-offline-portrait")
        compose.runOnIdle { fixture.searchByName = { DomainResult.Success(emptyList()) } }
        gridItem(CATALOG_LIST_TAG, "Повторить").performClick()
        gridItem(CATALOG_LIST_TAG, "Коктейли не найдены.").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf("missing", "missing"), fixture.nameSearches) }
    }

    @Test
    fun createdSnackbarShowsOnceAndPreparationReturnsToTheOriginal() {
        val gate = CompletableDeferred<Unit>()
        fixture.beforeWrite = { gate.await() }
        start()
        section("Каталог")
        openExternal()
        capture("external-recipe-portrait")
        compose
            .onNodeWithText("Сохранить")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        compose.onNodeWithText("Сохраняем рецепт…").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, fixture.writes) }
        gate.complete(Unit)
        compose.onNodeWithText("Данные сохранены").assertIsDisplayed()
        capture("external-recipe-saved-notice")
        rotate(landscape = true)
        route<ExternalRecipeRoute>()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        compose.onNodeWithText("Сохранено").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Приготовить").assertIsDisplayed().performClick()
        route<PreparationRoute>()
        compose.onNodeWithText(fixture.original.name).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(fixture.original, constructor.sessions.find(fixture.original.id)?.recipe)
            fixture.rows.value = emptyList()
        }
        back()
        route<ExternalRecipeRoute>()
        compose.onNodeWithText("Сохранить").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        compose.runOnIdle {
            assertNull(constructor.sessions.find(fixture.original.id))
            assertEquals(1, fixture.externalReads.size)
            assertEquals(1, fixture.writes)
        }
    }

    @Test
    fun backgroundSaveWaitsForVisibleScreenAndDoesNotReplayAfterRecreation() {
        val gate = CompletableDeferred<Unit>()
        fixture.beforeWrite = { gate.await() }
        start()
        section("Каталог")
        openExternal()
        compose.onNodeWithText("Сохранить").performScrollTo().performClick()
        val model = compose.runOnIdle { detailsModel }
        activity.moveToState(Lifecycle.State.CREATED)
        gate.complete(Unit)
        compose.waitUntil(5_000) { !model.uiState.value.writing }
        assertTrue(model.uiState.value.savedNotice)

        activity.moveToState(Lifecycle.State.RESUMED)
        assertNoticeDrawn(model)
        activity.recreate()
        route<ExternalRecipeRoute>()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, fixture.writes) }
    }

    @Test
    fun rotationBeforeFirstDrawKeepsSaveNoticePendingUntilItsNewFrame() {
        val gate = CompletableDeferred<Unit>()
        fixture.beforeWrite = { gate.await() }
        start()
        section("Каталог")
        openExternal()
        compose.onNodeWithText("Сохранить").performScrollTo().performClick()
        val model = compose.runOnIdle { detailsModel }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        compose.mainClock.autoAdvance = false
        try {
            instrumentation.runOnMainSync { gate.complete(Unit) }
            instrumentation.waitForIdleSync()
            assertFalse(model.uiState.value.writing)
            assertTrue(model.uiState.value.savedNotice)
            activity.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            activity.recreate()
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitUntil(10_000) { orientation == Configuration.ORIENTATION_LANDSCAPE }
        route<ExternalRecipeRoute>()
        assertNoticeDrawn(model)
        capture("notice-after-first-draw-landscape")
        rotate(landscape = false)
        route<ExternalRecipeRoute>()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, fixture.writes) }
    }

    @Test
    fun alreadyExistingEditedCopyStaysLocalWithoutSnackbar() {
        start()
        section("Каталог")
        openExternal()
        val save = compose.onNodeWithText("Сохранить").performScrollTo().assertIsEnabled()
        val edited = fixture.original.copy(name = "Мой рецепт", savedAt = 1L)
        compose.runOnIdle { fixture.rows.value = listOf(edited) }
        save.performClick()
        compose.onNodeWithText("Сохранено").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        compose.onNodeWithText("Мой рецепт").assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(edited), fixture.rows.value) }
    }

    @Test
    fun favoritesRecoversFromStorageErrorShowsLocalRecipeOfflineAndConfirmsDelete() {
        val saved = fixture.original.copy(name = "Мой рецепт", savedAt = 1L)
        fixture.rows.value = listOf(saved)
        fixture.observe = { flowOf(DomainResult.Failure(DomainError.Storage)) }
        fixture.readExternal = { DomainResult.Failure(DomainError.NetworkUnavailable) }
        start(dark = false)
        section("Избранное")
        gridItem(FAVORITES_LIST_TAG, "Не удалось прочитать локальные данные.").assertIsDisplayed()
        compose.runOnIdle { fixture.observe = { fixture.rows.map { DomainResult.Success(it) } } }
        gridItem(FAVORITES_LIST_TAG, "Повторить").performClick()
        gridItem(FAVORITES_LIST_TAG, "Создать рецепт").assertIsNotEnabled()
        gridItem(FAVORITES_LIST_TAG, saved.name).assertIsDisplayed()
        capture("favorites-light-portrait")
        rotate(landscape = true)
        gridItem(FAVORITES_LIST_TAG, saved.name).assertIsDisplayed()
        capture("favorites-light-landscape")
        gridItem(FAVORITES_LIST_TAG, saved.name).performClick()
        route<SavedRecipeRoute>()
        compose.onNodeWithText("Приготовить").assertIsDisplayed()
        capture("saved-recipe-light-landscape")
        compose.onNodeWithText("Приготовить").performClick()
        route<PreparationRoute>()
        compose.onNodeWithText(saved.name).assertIsDisplayed()
        compose.runOnIdle { assertNull(constructor.sessions.find(saved.id)) }
        back()
        route<SavedRecipeRoute>()
        compose.onNodeWithText("Редактировать").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Удалить").performScrollTo().performClick()
        compose.onNodeWithText("Удалить рецепт?").assertIsDisplayed()
        capture("delete-confirmation-landscape")
        compose.onNodeWithText("Отмена").performClick()
        compose.runOnIdle { assertEquals(0, fixture.deletes) }
        compose.onNodeWithText("Удалить").performScrollTo().performClick()
        compose.onNodeWithText("Удалить рецепт").performClick()
        route<FavoritesRoute>()
        gridItem(FAVORITES_LIST_TAG, "Здесь будут любимые рецепты.").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, fixture.deletes)
            assertEquals(2, fixture.subscriptions)
            assertEquals(listOf(saved.id, saved.id), fixture.localReads)
            assertTrue(fixture.externalReads.isEmpty())
        }
    }

    @Test
    fun compactCatalogAndDetailsKeepCardsAndPrimaryActionReachable() {
        fixture.featured = {
            DomainResult.Success(
                listOf(
                    fixture.preview,
                    CocktailPreview("11001", "Второй коктейль", null),
                ),
            )
        }
        start()
        compose.runOnIdle { maxHeight = 370.dp }
        section("Каталог")
        gridItem(CATALOG_LIST_TAG, "Второй коктейль").assertIsDisplayed()
        openExternal()
        compose.onNodeWithText("Приготовить").assertIsDisplayed().assertIsEnabled()
        compose
            .onNodeWithText("Сохранить")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        route<ExternalRecipeRoute>()
        capture("compact-recipe-actions")
    }

    @Test
    fun failedSaveIsVisibleWithoutScrollingBackThroughLongRecipe() {
        fixture.readExternal = { DomainResult.Success(longRecipe()) }
        fixture.writeError = DomainError.Storage
        start()
        compose.runOnIdle { maxHeight = 370.dp }
        section("Каталог")
        openExternal()
        compose.onNodeWithText("Сохранить").performScrollTo().performClick()

        compose.onNodeWithText("Не удалось сохранить рецепт.").assertIsDisplayed()
        compose.onNodeWithText("Приготовить").assertIsDisplayed()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        route<ExternalRecipeRoute>()
        compose.runOnIdle { assertTrue(fixture.rows.value.isEmpty()) }
        capture("save-error-compact")
    }

    @Test
    fun failedDeleteIsVisibleWithoutScrollingBackThroughLongRecipe() {
        val saved = longRecipe().copy(savedAt = 1L)
        fixture.rows.value = listOf(saved)
        fixture.writeError = DomainError.Storage
        start()
        compose.runOnIdle { maxHeight = 370.dp }
        section("Избранное")
        gridItem(FAVORITES_LIST_TAG, saved.name).performClick()
        route<SavedRecipeRoute>()
        compose.onNodeWithText("Удалить").performScrollTo().performClick()
        compose.onNodeWithText("Удалить рецепт").performClick()

        compose.onNodeWithText("Не удалось удалить рецепт.").assertIsDisplayed()
        compose.onNodeWithText("Приготовить").assertIsDisplayed()
        route<SavedRecipeRoute>()
        compose.runOnIdle { assertEquals(listOf(saved), fixture.rows.value) }
        capture("delete-error-compact")
    }

    private fun longRecipe() =
        fixture.original.copy(instructions = (1..16).joinToString("\n") { "$it. Аккуратно перемешайте ингредиенты." })

    private fun assertNoticeDrawn(model: RecipeDetailsViewModel) {
        compose.onNodeWithText("Данные сохранены").assertIsDisplayed()
        compose.waitUntil(5_000) { !model.uiState.value.savedNotice }
    }

    private fun start(dark: Boolean = true) {
        preferences = AppSettings(darkTheme = dark)
        val library = fixture.routeModels()
        ConstructorTestActivity.testContent = {
            val controller = rememberNavController()
            val current = LocalConfiguration.current.orientation
            SideEffect {
                nav = controller
                orientation = current
            }
            CocktailMasterTheme(preferences.darkTheme, preferences.dynamicColors) {
                Box(Modifier.heightIn(max = maxHeight).clipToBounds()) {
                    AppNavigation(
                        constructor.sessions,
                        SettingsUiState(settings = preferences, loading = false),
                        AppearanceActions(
                            { preferences = preferences.copy(darkTheme = !preferences.darkTheme) },
                            { preferences = preferences.copy(dynamicColors = !preferences.dynamicColors) },
                            {},
                        ),
                        controller,
                        constructorModel = { fixtureModel(it, constructor::newModel) },
                        libraryModels =
                            LibraryModels(
                                library.catalog,
                                library.favorites,
                                details = { entry ->
                                    val model = library.details(entry)
                                    SideEffect { detailsModel = model }
                                    model
                                },
                            ),
                    )
                }
            }
        }
        activity = ActivityScenario.launch(ConstructorTestActivity::class.java)
        rotate(landscape = false)
    }

    private fun rotate(landscape: Boolean) {
        val request = if (landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val expected = if (landscape) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
        activity.onActivity { it.requestedOrientation = request }
        compose.waitUntil(10_000) { orientation == expected }
    }

    private fun section(name: String) {
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) compose.onNodeWithText("Разделы").performClick()
        compose.onNode(hasText(name) and hasClickAction()).performClick()
    }

    private fun openExternal() {
        gridItem(CATALOG_LIST_TAG, fixture.preview.name).performClick()
        route<ExternalRecipeRoute>()
        compose.onNodeWithText(fixture.original.name).assertIsDisplayed()
    }

    private fun gridItem(
        tag: String,
        text: String,
    ): SemanticsNodeInteraction {
        compose.onNodeWithTag(tag).performScrollToNode(hasText(text))
        return compose.onNodeWithText(text)
    }

    private inline fun <reified T : Any> route() {
        compose.runOnIdle { assertTrue("Ожидался маршрут ${T::class.simpleName}", nav.currentDestination?.hasRoute<T>() == true) }
    }

    private fun back() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        val arguments = InstrumentationRegistry.getArguments()
        if (arguments.getString("cm18Capture") != "true") return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        compose.waitForIdle()
        val frameReady = CountDownLatch(1)
        instrumentation.runOnMainSync {
            val choreographer = Choreographer.getInstance()
            choreographer.postFrameCallback { choreographer.postFrameCallback { frameReady.countDown() } }
        }
        check(frameReady.await(5, TimeUnit.SECONDS))
        val root = arguments.getString("additionalTestOutputDir")?.let(::File) ?: instrumentation.targetContext.cacheDir
        val folder = root.resolve("cm18-screenshots").apply { mkdirs() }
        val screen = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            folder.resolve("$name.png").outputStream().use { screen.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            screen.recycle()
        }
    }
}
