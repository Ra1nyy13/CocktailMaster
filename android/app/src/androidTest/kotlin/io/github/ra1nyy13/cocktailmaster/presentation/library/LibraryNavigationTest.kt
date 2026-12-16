package io.github.ra1nyy13.cocktailmaster.presentation.library

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Region
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import android.view.Choreographer
import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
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
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationFailure
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholType
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.IngredientCategory
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.catalog.CATALOG_LIST_TAG
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorCallbacks
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorFixture
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ConstructorUiState
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ElapsedClock
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientCatalogState
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.IngredientPickerScreen
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.PickerCallbacks
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.fixtureId
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ingredientList
import io.github.ra1nyy13.cocktailmaster.presentation.editor.EDITOR_FORM_TAG
import io.github.ra1nyy13.cocktailmaster.presentation.editor.RecipeEditorViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.favorites.FAVORITES_LIST_TAG
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.AppNavigation
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.AppearanceActions
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.CreateRecipeRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.EditGeneratedRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.EditPreparedSavedRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.EditRecipeRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.EditorIngredientRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.ExternalRecipeRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.LibraryModels
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparationGraph
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparationRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparedDetailsRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.ResultRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.SavedRecipeRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.currentMainSection
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.LoadState
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RECIPE_DETAILS_TAG
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeDetailsViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.testing.ConstructorTestActivity
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ServerWait
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.math.BigDecimal
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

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
    private lateinit var editorModel: RecipeEditorViewModel

    @Volatile
    private var orientation = Configuration.ORIENTATION_UNDEFINED

    @After
    fun close() {
        if (::activity.isInitialized) activity.close()
        ConstructorTestActivity.testContent = null
    }

    @Test
    fun keepsBrandInPlaceAndFiltersNameResultsWithoutRefetching() {
        fixture.searchByName = {
            DomainResult.Success(
                listOf(
                    CocktailPreview("11", "Игристый коктейль", null, AlcoholType.ALCOHOLIC),
                    CocktailPreview("12", "Ягодный лимонад", null, AlcoholType.NON_ALCOHOLIC),
                    CocktailPreview("13", "Смешанный вариант", null, AlcoholType.OPTIONAL),
                ),
            )
        }
        start()
        val brand = compose.onNodeWithContentDescription("CocktailMaster")
        val initial = brand.fetchSemanticsNode().boundsInRoot
        capture("brand-dark")
        section("Каталог")
        assertEquals(initial.topLeft, brand.fetchSemanticsNode().boundsInRoot.topLeft)
        compose.runOnIdle { preferences = preferences.copy(darkTheme = false) }
        capture("brand-light")
        compose.onNode(hasSetTextAction()).performTextInput("berry")
        compose.onNodeWithContentDescription("Найти").performClick()
        compose.onNodeWithTag(CATALOG_LIST_TAG).performScrollToIndex(0)
        compose.onNodeWithText("Безалкогольные").performClick().assertIsSelected()
        capture("catalog-alcohol-filter")
        gridItem(CATALOG_LIST_TAG, "Ягодный лимонад").assertIsDisplayed()
        compose.onNodeWithText("Игристый коктейль").assertDoesNotExist()
        compose.onNodeWithText("Смешанный вариант").assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf("berry"), fixture.nameSearches) }
    }

    @Test
    fun changingDraftModeKeepsIngredientResultsAndDisablesSpecializedFilters() {
        fixture.searchByIngredient = { DomainResult.Success(listOf(CocktailPreview("15346", "155 Belmont", null))) }
        start()
        section("Каталог")
        compose.onNodeWithText("По ингредиенту").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Vodka")
        compose.onNode(hasSetTextAction()).performImeAction()
        gridItem(CATALOG_LIST_TAG, "155 Belmont").assertIsDisplayed()
        compose.onNodeWithTag(CATALOG_LIST_TAG).performScrollToIndex(0)

        compose.onNodeWithText("По названию").performClick().assertIsSelected()
        compose.onNodeWithText("Безалкогольные").assertIsNotEnabled()
        compose.onNodeWithText("Алкогольные").assertIsNotEnabled()
        compose.onNodeWithText("Все").assertIsSelected()
        gridItem(CATALOG_LIST_TAG, "155 Belmont").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf("Vodka"), fixture.ingredientSearches)
            assertTrue(fixture.nameSearches.isEmpty())
        }
    }

    @Test
    fun rendersCancellableNormalAndProlongedCatalogWait() {
        var phase by mutableStateOf(ServerWait.Initial)
        var cancelled by mutableStateOf(false)
        ConstructorTestActivity.testContent = {
            val current = LocalConfiguration.current.orientation
            SideEffect { orientation = current }
            CocktailMasterTheme(darkTheme = false, dynamicColor = false) {
                val catalog = if (cancelled) IngredientCatalogState.Cancelled else IngredientCatalogState.Loading
                IngredientPickerScreen(
                    ConstructorUiState(catalog = catalog, catalogWait = phase),
                    PickerCallbacks(cancel = { cancelled = true }),
                )
            }
        }
        activity = ActivityScenario.launch(ConstructorTestActivity::class.java)
        rotate(landscape = false)
        compose.onNodeWithText("Отменить").assertIsEnabled()
        capture("catalog-wait-initial")
        compose.runOnIdle { phase = ServerWait.Waiting }
        capture("catalog-wait-5s")
        compose.runOnIdle { phase = ServerWait.Prolonged }
        compose.onNodeWithText("Сервер отвечает дольше обычного.", substring = true).assertIsDisplayed()
        capture("catalog-wait-30s")
        compose.onNodeWithText("Отменить").performClick()
        compose.onNodeWithText("Запрос отменён.").assertIsDisplayed()
    }

    @Test
    fun constructorKeepsSelectedIceAndSodasOnTheCounter() {
        val category = IngredientCategory("BASE", "Основа")
        val selected =
            listOf("ice" to "Лёд", "cola" to "Кола", "sprite" to "Sprite").mapIndexed { index, (key, name) ->
                CatalogIngredient(fixtureId(200 + index), name, category, setOf(IngredientAction.ADD), key)
            }
        ConstructorTestActivity.testContent = {
            val current = LocalConfiguration.current.orientation
            SideEffect { orientation = current }
            CocktailMasterTheme(darkTheme = false, dynamicColor = false) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    ConstructorScreen(ConstructorUiState(selected = selected), ConstructorCallbacks())
                }
            }
        }
        activity = ActivityScenario.launch(ConstructorTestActivity::class.java)
        rotate(landscape = false)
        compose.onNodeWithTag("constructor-workbench").assertIsDisplayed()
        for (name in selected.map { it.name }) compose.onNodeWithText(name).assertIsDisplayed()
        capture("constructor-empty-glass")
    }

    @Test
    fun launcherExposesAdaptiveAndThemedLayers() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val icon = context.packageManager.getApplicationIcon(context.applicationInfo)
        assertTrue(icon is AdaptiveIconDrawable)
        check(icon is AdaptiveIconDrawable)
        assertTrue(icon.foreground.intrinsicWidth > 0)
        assertTrue(icon.background.intrinsicWidth > 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) assertTrue(icon.monochrome != null)
        val circle = Path().apply { addCircle(54f, 54f, 36f, Path.Direction.CW) }
        val roundedSquare =
            Path().apply { addRoundRect(RectF(18f, 18f, 90f, 90f), 18f, 18f, Path.Direction.CW) }
        val masks = listOf(circle, roundedSquare).map { Region().apply { setPath(it, Region(0, 0, 108, 108)) } }
        val foreground = Bitmap.createBitmap(108, 108, Bitmap.Config.ARGB_8888)
        try {
            icon.foreground.setBounds(0, 0, 108, 108)
            icon.foreground.draw(Canvas(foreground))
            var painted = 0
            for (y in 0 until 108) {
                for (x in 0 until 108) {
                    if (Color.alpha(foreground.getPixel(x, y)) <= 24) continue
                    assertTrue("Foreground at ($x, $y) is clipped by a test mask", masks.all { it.contains(x, y) })
                    painted++
                }
            }
            assertTrue("Foreground should contain the jigger", painted > 1_000)
        } finally {
            foreground.recycle()
        }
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
        section(MainDestination.Catalog)
        gridItem(CATALOG_LIST_TAG, fixture.preview.name).assertIsDisplayed()
        capture("catalog-featured-portrait")
        compose.runOnIdle { assertTrue(fixture.externalReads.isEmpty()) }
        compose.onNodeWithTag(CATALOG_LIST_TAG).performScrollToIndex(0)
        compose.onNodeWithText("Алкогольные").assertIsEnabled()
        compose.onNodeWithText("По ингредиенту").performClick()
        compose.onNodeWithText("Алкогольные").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("lime")
        compose.runOnIdle { assertTrue(fixture.ingredientSearches.isEmpty()) }
        compose.onNode(hasSetTextAction()).performImeAction()
        gridItem(CATALOG_LIST_TAG, "Результаты поиска").assertIsDisplayed()
        openExternal()
        compose.onNodeWithText("1 oz").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Не указано").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Не указан").performScrollTo().assertIsDisplayed()
        back()
        section(MainDestination.Catalog)
        rotate(landscape = true)
        section(MainDestination.Catalog)
        gridItem(CATALOG_LIST_TAG, fixture.preview.name).assertIsDisplayed()
        capture("catalog-results-landscape")
        section("Избранное")
        section(MainDestination.Favorites)
        section("Каталог")
        section(MainDestination.Catalog)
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
        start(preparationClock = ElapsedClock { 0 })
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
        start(dark = false, preparationClock = ElapsedClock { 0 })
        section("Избранное")
        gridItem(FAVORITES_LIST_TAG, "Не удалось прочитать локальные данные.").assertIsDisplayed()
        compose.runOnIdle { fixture.observe = { fixture.rows.map { DomainResult.Success(it) } } }
        gridItem(FAVORITES_LIST_TAG, "Повторить").performClick()
        gridItem(FAVORITES_LIST_TAG, "Создать рецепт").assertIsEnabled()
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
        compose.runOnIdle {
            assertNull(constructor.sessions.find(saved.id))
            assertEquals(listOf(saved.id, saved.id), fixture.localReads)
        }
        back()
        route<SavedRecipeRoute>()
        compose.onNodeWithText("Редактировать").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Удалить").performScrollTo().performClick()
        compose.onNodeWithText("Удалить рецепт?").assertIsDisplayed()
        capture("delete-confirmation-landscape")
        compose.onNodeWithText("Отмена").performClick()
        compose.runOnIdle { assertEquals(0, fixture.deletes) }
        compose.onNodeWithText("Удалить").performScrollTo().performClick()
        compose.onNodeWithText("Удалить рецепт").performClick()
        section(MainDestination.Favorites)
        gridItem(FAVORITES_LIST_TAG, "Здесь будут любимые рецепты.").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, fixture.deletes)
            assertEquals(2, fixture.subscriptions)
            assertEquals(listOf(saved.id, saved.id, saved.id), fixture.localReads)
            assertTrue(fixture.externalReads.isEmpty())
        }
    }

    @Test
    fun detailSlidesAfterLayoutAndSwipeCanCancelOrClose() {
        start()
        section("Каталог")
        val item = gridItem(CATALOG_LIST_TAG, fixture.preview.name)
        capture("detail-slide-source")
        val detail = compose.onNodeWithTag("route-ExternalRecipeRoute", useUnmergedTree = true)
        val root = compose.onNodeWithTag("route-MainRoute", useUnmergedTree = true)
        compose.mainClock.autoAdvance = false
        try {
            item.performClick()
            compose.mainClock.advanceTimeBy(128)
            val bounds = detail.getUnclippedBoundsInRoot()
            assertTrue("Child should be visible mid-slide: $bounds", bounds.left > 0.dp && bounds.left < bounds.right - bounds.left)
            assertTrue(root.getUnclippedBoundsInRoot().left < 0.dp)
            compose.runOnIdle { assertTrue(fixture.externalReads.isEmpty()) }
            capture("detail-slide-middle")
        } finally {
            compose.mainClock.autoAdvance = true
        }
        route<ExternalRecipeRoute>()
        val left = detail.getUnclippedBoundsInRoot().left
        capture("detail-slide-settled")

        detail.performTouchInput {
            down(Offset(width * 0.19f, height * 0.55f))
            moveBy(Offset(width * 0.24f, 0f))
        }
        assertTrue(detail.getUnclippedBoundsInRoot().left > left)
        capture("detail-swipe-partial")
        detail.performTouchInput { up() }
        route<ExternalRecipeRoute>()
        assertEquals(left, detail.getUnclippedBoundsInRoot().left)
        capture("detail-swipe-return")
        dismissBySwipe(detail)
        section(MainDestination.Catalog)
        compose.runOnIdle {
            assertEquals(listOf(EXTERNAL_ID), fixture.externalReads)
            assertEquals(1, fixture.featuredCalls.size)
        }
        capture("detail-swipe-closed")
    }

    @Test
    fun swipeClosesOnlyIngredientPickerThenHonorsDirtyEditorConfirmation() {
        val ingredientResponse = CompletableDeferred<DomainResult<List<CatalogIngredient>>>()
        fixture.loadIngredients = { ingredientResponse.await() }
        start()
        openCreate()
        compose.runOnIdle { editorModel.editName("Жест и черновик") }
        editorItem("+ Добавить ингредиент").performClick()
        route<EditorIngredientRoute>()
        val picker = compose.onNodeWithTag("route-EditorIngredientRoute", useUnmergedTree = true)
        dismissBySwipe(picker)
        route<CreateRecipeRoute>()
        compose.runOnIdle {
            assertEquals(
                "Жест и черновик",
                editorModel.uiState.value.form
                    ?.name,
            )
        }

        val editor = compose.onNodeWithTag("route-CreateRecipeRoute", useUnmergedTree = true)
        val left = editor.getUnclippedBoundsInRoot().left
        dismissBySwipe(editor)
        compose.onNodeWithText("Выйти без сохранения?").assertIsDisplayed()
        capture("editor-swipe-confirmation")
        compose.onNodeWithText("Отмена").performClick()
        route<CreateRecipeRoute>()
        assertEquals(left, editor.getUnclippedBoundsInRoot().left)
        compose.runOnIdle {
            assertEquals(
                "Жест и черновик",
                editorModel.uiState.value.form
                    ?.name,
            )
        }
        dismissBySwipe(editor)
        compose.onNodeWithText("Не сохранять").performClick()
        section(MainDestination.Favorites)
        compose.runOnIdle { assertEquals(0, fixture.writes) }
    }

    private fun dismissBySwipe(node: SemanticsNodeInteraction) {
        node.performTouchInput {
            down(Offset(width * 0.19f, height * 0.55f))
            moveBy(Offset(width * 0.58f, 0f))
            up()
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

    @Test
    fun createsValidRecipeFromBothIngredientInputsThenRefreshesEditedDetails() {
        val catalogId = fixtureId(201)
        fixture.ingredients =
            DomainResult.Success(listOf(CatalogIngredient(catalogId, "Лайм", IngredientCategory("fruit", "Фрукты"), emptySet(), null)))
        start()
        openCreate()
        capture("editor-create-dark")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Проверьте выделенные поля.").assertIsDisplayed()
        editorItem("Добавьте минимум два ингредиента.").assertIsDisplayed()
        capture("editor-validation-dark")

        editorField("Название").performTextReplacement("Цитрус")
        addManualIngredient("Джин")
        val first =
            compose.runOnIdle {
                editorModel.uiState.value.form!!
                    .ingredients
                    .single()
                    .id
            }
        editorAmount(first).performTextReplacement("40,5")
        editorItem("+ Добавить ингредиент").performClick()
        compose.onNodeWithText("Справочник").performClick()
        compose.onNodeWithText("Лайм").performClick()
        val second =
            compose.runOnIdle {
                editorModel.uiState.value.form!!
                    .ingredients
                    .last()
                    .id
            }
        editorAmount(second).performTextReplacement("20")
        editorItem("Выберите метод").performClick()
        capture("editor-method-dark")
        compose.onNodeWithText("Встряхивание").performClick()
        editorField("Инструкция").performTextReplacement("Добавьте ингредиенты и встряхните.")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Сохранено").assertIsNotEnabled()
        assertEditorNotice()
        route<CreateRecipeRoute>()
        compose.runOnIdle {
            assertEquals(1, fixture.writes)
            val rows =
                fixture.rows.value
                    .single()
                    .ingredients
            assertEquals(IngredientQuantity.Measured(BigDecimal("40.5"), MeasurementUnit.ML), rows.first().quantity)
            assertEquals(catalogId, rows.last().catalogId)
        }
        compose.onNodeWithText("Назад").performClick()
        openSavedEditor("Цитрус")
        editorField("Название").performTextReplacement("Мой цитрус")
        compose.onNodeWithText("Сохранить").performClick()
        assertEditorNotice()
        capture("editor-saved-dark")
        compose.onNodeWithText("Назад").performClick()
        route<SavedRecipeRoute>()
        compose.waitUntil(5_000) {
            (detailsModel.uiState.value.load as? LoadState.Content)?.value?.recipe?.name == "Мой цитрус"
        }
        compose
            .onNode(hasText("Мой цитрус") and hasAnyAncestor(hasTestTag(RECIPE_DETAILS_TAG)))
            .performScrollTo()
            .assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, fixture.updates) }
    }

    @Test
    fun preservesImportedMeasuresAndKeepsWriteErrorsVisibleInCompactWindow() {
        val saved = fixture.original.copy(savedAt = 19L)
        fixture.rows.value = listOf(saved)
        start(dark = false)
        openSavedEditor(saved.name)
        editorItem("1 oz").assertIsDisplayed()
        editorItem("Не указано").assertIsDisplayed()
        capture("editor-imported-light")
        compose.runOnIdle {
            maxHeight = 370.dp
            editorModel.editName("Сохранённая копия")
            fixture.writeError = DomainError.Storage
        }
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Не удалось сохранить рецепт.").assertIsDisplayed()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        capture("editor-write-error-compact")
        compose.runOnIdle { fixture.writeError = null }
        editorField("Название").assertIsDisplayed()
        compose.runOnIdle { fixture.rows.value = listOf(saved.copy(name = "Чужая правка")) }
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Рецепт уже изменился. Ваши правки остались в форме.").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(
                "Сохранённая копия",
                editorModel.uiState.value.form
                    ?.name,
            )
            assertEquals(
                "Чужая правка",
                fixture.rows.value
                    .single()
                    .name,
            )
            fixture.rows.value = emptyList()
        }
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Рецепт удалён. Ваши правки остались в форме.").assertIsDisplayed()
        capture("editor-missing-compact")
    }

    @Test
    fun dirtyFormSurvivesAppearanceAndRotationAndGuardsAllExitActions() {
        start()
        openCreate()
        editorField("Название").performTextReplacement("Черновик")
        activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Выйти без сохранения?").assertIsDisplayed()
        capture("editor-discard-dark")
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Назад").performClick()
        compose.onNodeWithText("Выйти без сохранения?").assertIsDisplayed()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithContentDescription("Оформление").performClick()
        compose.onNodeWithText("Тёмная тема").performClick()
        back()
        assertTrue(compose.runOnIdle { !preferences.darkTheme })
        rotate(landscape = true)
        route<CreateRecipeRoute>()
        editorField("Название").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(
                "Черновик",
                editorModel.uiState.value.form
                    ?.name,
            )
        }
        capture("editor-create-light-landscape")
        section("Каталог")
        compose.onNodeWithText("Выйти без сохранения?").assertIsDisplayed()
        compose.onNodeWithText("Не сохранять").performClick()
        section(MainDestination.Catalog)
        rotate(landscape = false)
        openCreate()
        compose.runOnIdle {
            assertEquals(
                "",
                editorModel.uiState.value.form
                    ?.name,
            )
            assertTrue(fixture.rows.value.isEmpty())
        }
    }

    @Test
    fun repeatedSavesDeliverEachNoticeAfterOneVisibleFrame() {
        val gate = CompletableDeferred<Unit>()
        fixture.beforeWrite = { gate.await() }
        start()
        openCreate()
        val model = fillNewEditor("Рецепт для поворота")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Сохраняем рецепт…").assertIsNotEnabled()
        activity.moveToState(Lifecycle.State.CREATED)
        gate.complete(Unit)
        compose.waitUntil(5_000) { !model.uiState.value.writing }
        assertEquals(1, fixture.editorNotices.pending.value)
        activity.moveToState(Lifecycle.State.RESUMED)
        assertEditorNotice()
        compose.runOnIdle {
            model.editName("Рецепт после поворота")
            model.save()
        }
        compose.waitUntil(5_000) { !model.uiState.value.writing }
        rotate(landscape = true)
        route<CreateRecipeRoute>()
        assertEditorNotice()
        activity.recreate()
        route<CreateRecipeRoute>()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        compose.onNodeWithText("Сохранено").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, fixture.writes)
            assertEquals(1, fixture.updates)
            assertEquals(
                "Рецепт после поворота",
                fixture.rows.value
                    .single()
                    .name,
            )
        }
        capture("editor-saved-landscape")
    }

    @Test
    fun queuedNoticesEachDrawOnceAfterFastSavesAndBack() {
        start()
        openCreate()
        val model = fillNewEditor("Быстрые сохранения")
        compose.onNodeWithText("Сохранить").performClick()
        assertEditorNotice()

        activity.onActivity {
            repeat(2) { index ->
                model.editName("Обновление ${index + 1}")
                model.save()
            }
            assertEquals(2, fixture.editorNotices.pending.value)
            it.onBackPressedDispatcher.onBackPressed()
            assertTrue(nav.currentMainSection() == MainDestination.Favorites)
            assertEquals(2, fixture.editorNotices.pending.value)
        }

        section(MainDestination.Favorites)
        compose.waitUntil(8_000) { fixture.editorNotices.pending.value == 1 }
        compose.onNodeWithText("Данные сохранены").assertIsDisplayed()
        compose.waitUntil(8_000) { fixture.editorNotices.pending.value == 0 }
        compose.onNodeWithText("Данные сохранены").assertIsDisplayed()
        capture("editor-queued-notice-after-back")
        activity.recreate()
        section(MainDestination.Favorites)
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, fixture.writes)
            assertEquals(2, fixture.updates)
        }
    }

    @Test
    fun editorWarnsAfterReorderingExternalIngredients() {
        val saved = fixture.original.copy(savedAt = 19L)
        fixture.rows.value = listOf(saved)
        start()
        openSavedEditor(saved.name)
        val move = hasContentDescription("Переместить «Мята» вверх")
        compose.onNodeWithTag(EDITOR_FORM_TAG).performScrollToNode(move)
        compose.onNode(move).performClick()
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Проверьте инструкцию после изменения рецепта.").assertIsDisplayed()
        assertEditorNotice()
        compose.runOnIdle {
            assertEquals(
                saved.instructions,
                fixture.rows.value
                    .single()
                    .instructions,
            )
            assertEquals(
                saved.ingredients.reversed(),
                fixture.rows.value
                    .single()
                    .ingredients,
            )
        }
    }

    @Test
    fun editorRetriesLocalReadAndWarnsWhenGeminiPlanIsReset() {
        val ingredients =
            fixture.original.ingredients.map {
                it.copy(catalogId = it.id, quantity = IngredientQuantity.Measured(BigDecimal.TEN, MeasurementUnit.ML))
            }
        val saved =
            CocktailRecipe(
                id = fixture.original.id,
                name = fixture.original.name,
                source = RecipeSource.GEMINI,
                sourceRecipeId = null,
                instructions = fixture.original.instructions,
                method = PreparationMethod.BUILD,
                ingredients = ingredients,
                plan = PreparationPlan.StructuredPlan(ingredients.map { PreparationStep.IngredientStep(it.id, IngredientAction.ADD) }),
                savedAt = 19L,
                imageUrl = null,
            )
        fixture.rows.value = listOf(saved)
        start(dark = false)
        section("Избранное")
        gridItem(FAVORITES_LIST_TAG, saved.name).performClick()
        val edit = compose.onNodeWithText("Редактировать").performScrollTo()
        compose.runOnIdle { fixture.readError = DomainError.Storage }
        edit.performClick()
        route<EditRecipeRoute>()
        compose.onNodeWithText("Не удалось прочитать локальные данные.").assertIsDisplayed()
        capture("editor-read-error-light")
        compose.runOnIdle { fixture.readError = null }
        compose.onNodeWithText("Повторить").performClick()
        val first = hasTestTag("editor-ingredient-${ingredients.first().id}")
        compose.onNodeWithTag(EDITOR_FORM_TAG).performScrollToNode(first)
        compose.onNode(hasText("мл") and hasAnyAncestor(first)).performClick()
        compose.onNodeWithText("г — граммы").assertIsDisplayed()
        capture("editor-unit-light")
        compose.onNodeWithText("г — граммы").performClick()
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Проверьте инструкцию после изменения рецепта.").assertIsDisplayed()
        assertEditorNotice()
        compose.runOnIdle {
            val current = fixture.rows.value.single()
            assertEquals(PreparationPlan.SequentialPlan, current.plan)
            assertEquals(saved.instructions, current.instructions)
        }
    }

    @Test
    fun mainPlaybackWaitsByDefaultAndPlanSelectionReturnsFromAutoToManual() {
        val time = AtomicLong()
        val clockReads = AtomicInteger()
        start(
            preparationClock =
                ElapsedClock {
                    clockReads.incrementAndGet()
                    time.get()
                },
        )
        openSavedPreparation()
        compose.onNodeWithTag("workbench").assertIsDisplayed()
        compose.onNodeWithText("Пошагово").performScrollTo().assertIsSelected()
        compose.waitUntil(5_000) { clockReads.get() > 0 }

        time.set(4_000)
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Пауза") and isNotEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Шаг 1 из 3").performScrollTo().assertIsDisplayed()
        capture("main-preparation-manual")
        compose.onNodeWithText("Автоматически").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Шаг 2 из 3")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Автоматически").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Полный план").performScrollTo().performClick()
        compose.onNodeWithTag("preparation-plan").assertIsDisplayed()
        capture("main-preparation-plan")
        compose.onNodeWithTag("preparation-step-0").performScrollTo().performClick()
        compose.onNodeWithText("Пошагово").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Шаг 1 из 3").performScrollTo().assertIsDisplayed()
        back()
        route<SavedRecipeRoute>()
    }

    @Test
    fun sensorFollowsResumedShakeStageAndKeepsProgressAcrossRotation() {
        start()
        compose.runOnIdle { assertEquals(0, fixture.shakes.registrations) }
        openSavedPreparation()
        awaitShake()
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 1 }
        capture("shake-ready-dark")
        compose.runOnIdle { repeat(2) { fixture.shakes.emit() } }
        compose.onNodeWithText("2 из 6").performScrollTo().assertIsDisplayed()
        capture("shake-partial-dark")

        activity.moveToState(Lifecycle.State.CREATED)
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 0 }
        fixture.shakes.emit()
        activity.moveToState(Lifecycle.State.RESUMED)
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 1 }
        rotate(landscape = true)
        route<PreparationRoute>()
        compose.onNodeWithText("2 из 6").performScrollTo().assertIsDisplayed()
        compose.waitUntil(5_000) { fixture.shakes.registrations >= 3 && fixture.shakes.activeListeners == 1 }
        capture("shake-partial-landscape")
        compose.runOnIdle { repeat(4) { fixture.shakes.emit(5f) } }
        finishManualMixing()
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 0 }
        compose.runOnIdle { assertEquals(1, fixture.shakes.peakListeners) }
        capture("shake-complete-landscape")
        back()
        route<SavedRecipeRoute>()
    }

    @Test
    fun missingSensorLeavesScreenMixingAvailableAcrossRecreation() {
        fixture.shakes.failure = ShakeObservationFailure.SensorUnavailable
        start(dark = false)
        openSavedPreparation()
        awaitShake()
        compose.onNodeWithText("Датчик движения недоступен. Используйте экранную кнопку.").performScrollTo().assertIsDisplayed()
        capture("shake-unavailable-light")

        compose.onNodeWithText("Встряхнуть на экране").performScrollTo().performClick()
        compose.onNodeWithText("Встряхиваем…").performScrollTo().assertIsNotEnabled()
        capture("shake-screen-light")
        activity.recreate()
        finishManualMixing()
        compose.runOnIdle { assertEquals(1, fixture.shakes.registrations) }
        capture("shake-complete-light")
    }

    @Test
    fun skippingAndLeavingActiveMixingBothReleaseTheSensor() {
        start()
        openSavedPreparation()
        compose.runOnIdle { maxHeight = 340.dp }
        awaitShake()
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 1 }
        compose.onNodeWithText("Пропустить приготовление").assertIsDisplayed().performClick()
        compose.onNodeWithText("Перейти к результату?").assertIsDisplayed()
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 0 }
        fixture.shakes.emit()
        compose.onNodeWithText("Продолжить приготовление").performClick()
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 1 }
        compose.onNodeWithText("0 из 6").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText("Пропустить встряхивание")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        finishManualMixing()
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 0 }
        capture("shake-compact")
        compose.onNodeWithText("Назад").performClick()
        route<SavedRecipeRoute>()

        compose.onNodeWithText("Приготовить").performClick()
        awaitShake()
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 1 }
        back()
        route<SavedRecipeRoute>()
        compose.waitUntil(5_000) { fixture.shakes.activeListeners == 0 }
    }

    @Test
    fun externalResultRetriesSaveAndRepeatsCachedOriginal() {
        start(dark = false, preparationClock = ElapsedClock { 0 })
        section("Каталог")
        openExternal()
        compose.onNodeWithText("Приготовить").performClick()
        route<PreparationRoute>()
        compose.onNodeWithText("1 oz").performScrollTo().assertIsDisplayed()
        capture("preparation-add-light")
        compose.onNodeWithText("Пропустить приготовление").performClick()
        compose.onNodeWithText("Перейти к результату?").assertIsDisplayed()
        capture("preparation-confirm-light")
        compose.onNodeWithText("Продолжить приготовление").performClick()
        route<PreparationRoute>()
        skipPreparation()
        compose.onNode(hasText("Каталог") and hasClickAction()).assertIsSelected()
        compose.onNodeWithText("Подробнее").assertIsDisplayed()
        capture("preparation-result-light")
        compose.runOnIdle { fixture.writeError = DomainError.Storage }
        compose.onNodeWithText("Сохранить рецепт").performScrollTo().performClick()
        compose.onNodeWithText("Не удалось сохранить рецепт.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        capture("preparation-result-error")
        compose.runOnIdle { fixture.writeError = null }
        compose.onNodeWithText("Повторить сохранение").performScrollTo().performClick()
        compose.onNodeWithText("Сохранено").performScrollTo().assertIsNotEnabled()
        assertEditorNotice()
        compose.runOnIdle {
            fixture.rows.value =
                listOf(
                    fixture.rows.value
                        .single()
                        .copy(name = "Локальные правки"),
                )
        }
        compose.onNodeWithText("Подробнее").performScrollTo().performClick()
        route<PreparedDetailsRoute>()
        compose.onNodeWithText(fixture.original.name).performScrollTo().assertIsDisplayed()
        back()
        route<ResultRoute>()
        compose.onNodeWithText("Повторить приготовление").performScrollTo().performClick()
        route<PreparationRoute>()
        compose.onNodeWithText(fixture.original.name).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(EXTERNAL_ID), fixture.externalReads) }
        back()
        route<ExternalRecipeRoute>()
        compose.runOnIdle { assertNull(constructor.sessions.find(fixture.original.id)) }
    }

    @Test
    fun resultSaveWaitsForVisibleFrameAndDoesNotReplayOnNextRoute() {
        val gate = CompletableDeferred<Unit>()
        fixture.beforeWrite = { gate.await() }
        start(preparationClock = ElapsedClock { 0 })
        section("Каталог")
        openExternal()
        compose.onNodeWithText("Приготовить").performClick()
        skipPreparation()
        compose.onNodeWithText("Сохранить рецепт").performScrollTo().performClick()
        activity.moveToState(Lifecycle.State.CREATED)
        gate.complete(Unit)
        compose.waitUntil(5_000) { fixture.editorNotices.pending.value == 1 }
        activity.moveToState(Lifecycle.State.RESUMED)
        assertEditorNotice()
        compose.onNodeWithText("Подробнее").performScrollTo().performClick()
        rotate(landscape = true)
        route<PreparedDetailsRoute>()
        compose.onNodeWithText("Данные сохранены").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, fixture.writes) }
    }

    @Test
    fun savedResultRepeatsLatestRoomVersionAfterEditingDetails() {
        start(preparationClock = ElapsedClock { 0 })
        openSavedPreparation()
        skipPreparation()
        compose.onNodeWithText("Сохранено").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Подробнее").performScrollTo().performClick()
        compose.onNodeWithText("Редактировать").performScrollTo().performClick()
        route<EditPreparedSavedRoute>()
        editorField("Название").performTextReplacement("Новый локальный рецепт")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Сохранено").assertIsNotEnabled()
        compose.onNodeWithText("Назад").performClick()
        route<PreparedDetailsRoute>()
        compose.onNodeWithText("Новый локальный рецепт").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Приготовить").performClick()
        route<PreparationRoute>()
        compose.onNodeWithText("Новый локальный рецепт").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, fixture.updates)
            assertTrue(fixture.externalReads.isEmpty())
        }
    }

    @Test
    fun generatedEditorKeepsOriginalUntilFirstSaveAndRepeatsUpdatedRoomVersion() {
        start(preparationClock = ElapsedClock { 0 })
        val recipe =
            runBlocking {
                val result = constructor.generationUseCase(ingredientList.take(2).map { it.id })
                (result as DomainResult.Success<ImportedRecipe>).data
            }
        compose.runOnIdle { nav.navigate(PreparationGraph(constructor.sessions.save(recipe))) }
        route<PreparationRoute>()
        skipPreparation()
        compose.onNodeWithText("Подробнее").performScrollTo().performClick()
        route<PreparedDetailsRoute>()
        compose.onNodeWithText("Редактировать").performScrollTo().performClick()
        route<EditGeneratedRoute>()
        editorField("Название").performTextReplacement("Мой рецепт Gemini")
        activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Выйти без сохранения?").assertIsDisplayed()
        compose.onNodeWithText("Отмена").performClick()
        rotate(landscape = true)
        route<EditGeneratedRoute>()
        capture("preparation-gemini-editor-landscape")
        compose.runOnIdle {
            assertEquals(
                "Мой рецепт Gemini",
                editorModel.uiState.value.form
                    ?.name,
            )
            assertEquals(recipe.recipe, constructor.sessions.current(recipe.recipe.id))
        }
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Сохранено").assertIsNotEnabled()
        assertEditorNotice()
        route<EditGeneratedRoute>()
        compose.onNodeWithContentDescription("Назад").performClick()
        route<PreparedDetailsRoute>()
        compose.onNodeWithText("Мой рецепт Gemini").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Приготовить").performClick()
        route<PreparationRoute>()
        compose.onNodeWithText("Мой рецепт Gemini").assertIsDisplayed()
        skipPreparation()
        compose.onNodeWithText("Сохранено").performScrollTo().assertIsNotEnabled()
        capture("preparation-gemini-result-landscape")
        compose.runOnIdle {
            assertEquals(1, constructor.generations.size)
            assertEquals(1, fixture.writes)
            assertEquals(
                recipe.recipe.id,
                fixture.rows.value
                    .single()
                    .id,
            )
        }
    }

    private fun skipPreparation() {
        compose.onNodeWithText("Пропустить приготовление").performClick()
        compose.onNodeWithText("К результату").performClick()
        awaitResult()
    }

    private fun awaitShake() {
        compose.onNodeWithText("Полный план").performScrollTo().performClick()
        compose.onNodeWithTag("preparation-step-2").performScrollTo().performClick()
        compose.waitUntil(8_000) { compose.onAllNodes(hasText("Пропустить встряхивание")).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun finishManualMixing() {
        compose.waitUntil(8_000) { compose.onAllNodes(hasText("К результату")).fetchSemanticsNodes().isNotEmpty() }
        route<PreparationRoute>()
        compose.onNodeWithText("К результату").performScrollTo().performClick()
        awaitResult()
    }

    private fun awaitResult() {
        compose.waitUntil(8_000) { compose.onAllNodes(hasText("Коктейль готов")).fetchSemanticsNodes().isNotEmpty() }
        route<ResultRoute>()
    }

    private fun openSavedPreparation() {
        val recipe = fixture.original.copy(savedAt = 19L, method = PreparationMethod.SHAKE)
        compose.runOnIdle { fixture.rows.value = listOf(recipe) }
        section("Избранное")
        gridItem(FAVORITES_LIST_TAG, recipe.name).performClick()
        route<SavedRecipeRoute>()
        compose.onNodeWithText("Приготовить").performClick()
        route<PreparationRoute>()
    }

    private fun fillNewEditor(name: String): RecipeEditorViewModel =
        compose.runOnIdle {
            editorModel.apply {
                editName(name)
                editInstructions("Смешайте.")
                selectMethod(PreparationMethod.BUILD)
                listOf("Джин", "Лайм").forEach { product ->
                    chooseIngredient(null, product, null)
                    editAmount(
                        uiState.value.form!!
                            .ingredients
                            .last()
                            .id,
                        "25",
                    )
                }
            }
        }

    private fun openCreate() {
        section("Избранное")
        gridItem(FAVORITES_LIST_TAG, "Создать рецепт").performClick()
        route<CreateRecipeRoute>()
    }

    private fun openSavedEditor(name: String) {
        section("Избранное")
        gridItem(FAVORITES_LIST_TAG, name).performClick()
        compose.onNodeWithText("Редактировать").performScrollTo().performClick()
        route<EditRecipeRoute>()
    }

    private fun editorItem(text: String): SemanticsNodeInteraction {
        compose.onNodeWithTag(EDITOR_FORM_TAG).performScrollToNode(hasText(text))
        return compose.onNodeWithText(text)
    }

    private fun editorField(label: String): SemanticsNodeInteraction {
        val field = hasSetTextAction() and hasContentDescription(label)
        compose.onNodeWithTag(EDITOR_FORM_TAG).performScrollToNode(field)
        return compose.onNode(field)
    }

    private fun editorAmount(id: String): SemanticsNodeInteraction {
        val row = hasTestTag("editor-ingredient-$id")
        compose.onNodeWithTag(EDITOR_FORM_TAG).performScrollToNode(row)
        val field = hasSetTextAction() and hasAnyAncestor(row)
        return compose.onNode(field)
    }

    private fun addManualIngredient(name: String) {
        editorItem("+ Добавить ингредиент").performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription("Название ингредиента")).performTextReplacement(name)
        compose.onNodeWithText("Выбрать").performClick()
    }

    private fun assertEditorNotice() {
        compose.onNodeWithText("Данные сохранены").assertIsDisplayed()
        compose.waitUntil(5_000) { fixture.editorNotices.pending.value == 0 }
    }

    private fun longRecipe() =
        fixture.original.copy(instructions = (1..16).joinToString("\n") { "$it. Аккуратно перемешайте ингредиенты." })

    private fun assertNoticeDrawn(model: RecipeDetailsViewModel) {
        compose.onNodeWithText("Данные сохранены").assertIsDisplayed()
        compose.waitUntil(5_000) { !model.uiState.value.savedNotice }
    }

    private fun start(
        dark: Boolean = true,
        preparationClock: ElapsedClock? = null,
    ) {
        preferences = AppSettings(darkTheme = dark)
        val library = fixture.routeModels(constructor.sessions, preparationClock)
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
                        fixture.editorNotices,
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
                                editor = { entry ->
                                    val model = library.editor(entry)
                                    SideEffect { editorModel = model }
                                    model
                                },
                                preparation = library.preparation,
                                session = library.session,
                                result = library.result,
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

    private fun section(destination: MainDestination) {
        compose.runOnIdle { assertTrue(nav.currentMainSection() == destination) }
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
