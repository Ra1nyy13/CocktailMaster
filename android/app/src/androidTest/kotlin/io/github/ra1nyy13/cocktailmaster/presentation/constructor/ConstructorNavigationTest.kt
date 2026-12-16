package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import android.view.Choreographer
import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.DialogNavigator
import androidx.navigation.compose.rememberNavController
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.library.LibraryFixture
import io.github.ra1nyy13.cocktailmaster.presentation.library.routeModels
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.AppNavigation
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.AppearanceActions
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.IngredientPickerRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.MAIN_PAGER_TAG
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparationGraph
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.PreparationRoute
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.currentMainSection
import io.github.ra1nyy13.cocktailmaster.presentation.testing.ConstructorTestActivity
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

@RunWith(AndroidJUnit4::class)
internal class ConstructorNavigationTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val elapsedMillis = AtomicLong()
    private val fixture = ConstructorFixture(ElapsedClock(elapsedMillis::get))
    private val libraryFixture = LibraryFixture()
    private val library = libraryFixture.routeModels(fixture.sessions, ElapsedClock(elapsedMillis::get))
    private lateinit var scenario: ActivityScenario<ConstructorTestActivity>
    private lateinit var nav: NavHostController
    private lateinit var displayedModel: ConstructorViewModel
    private var preferences by mutableStateOf(AppSettings())
    private var maxContentHeight by mutableStateOf(Dp.Infinity)

    @Volatile
    private var orientation = Configuration.ORIENTATION_UNDEFINED

    @After
    fun closeActivity() {
        if (::scenario.isInitialized) scenario.close()
        ConstructorTestActivity.testContent = null
    }

    @Test
    fun tabsAndBackKeepOneConstructorWithTheSameSelection() {
        start(testController = true)
        section(MainDestination.Constructor)
        compose.onNodeWithText("Что есть под рукой?").assertIsDisplayed()
        capture("constructor-empty-portrait")
        compose.runOnIdle { assertEquals(0, fixture.reads) }
        openPicker()
        compose.onNodeWithText("Джин").performClick()
        systemBack()
        section(MainDestination.Constructor)
        compose.onNodeWithText("Создать коктейль").assertIsNotEnabled()
        val initialModel = displayedModel
        openPicker()
        compose.onNodeWithText("Лайм").performClick()
        capture("picker-portrait")
        done(2)
        compose.onNodeWithText("Создать коктейль").assertIsEnabled()
        capture("constructor-selected-portrait")
        compose.onNodeWithText("Каталог").performClick()
        section(MainDestination.Catalog)
        val catalogEntry = compose.runOnIdle { nav.currentBackStackEntry?.id }
        compose.onAllNodes(hasText("Каталог") and hasClickAction())[0].performClick()
        section(MainDestination.Catalog)
        compose.runOnIdle { assertEquals(catalogEntry, nav.currentBackStackEntry?.id) }
        systemBack()
        section(MainDestination.Constructor)
        compose.onNodeWithText("Избранное").performClick()
        section(MainDestination.Favorites)
        compose.onNodeWithText("Конструктор").performClick()
        section(MainDestination.Constructor)
        compose.onNodeWithText("Выбрано 2 из 8").assertIsDisplayed()
        compose.runOnIdle {
            assertSame(initialModel, displayedModel)
            assertEquals(1, fixture.reads)
        }
    }

    @Test
    fun preparesAdjacentPagesWithoutLoadingAndMovesByButton() {
        start()
        compose.waitUntil(5_000) {
            compose
                .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, "tab-Favorites"), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.runOnIdle {
            assertTrue(libraryFixture.featuredCalls.isEmpty())
            assertEquals(0, libraryFixture.subscriptions)
        }
        val origin = compose.onNodeWithTag("tab-Constructor", useUnmergedTree = true)
        val initialBounds = origin.getUnclippedBoundsInRoot()
        capture("pager-button-start")
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText("Каталог").performClick()
            compose.mainClock.advanceTimeBy(112)
            val displaced = origin.getUnclippedBoundsInRoot().left
            assertTrue(displaced < initialBounds.left && displaced > initialBounds.left * 2 - initialBounds.right)
            compose.runOnIdle { assertTrue(libraryFixture.featuredCalls.isEmpty()) }
            capture("pager-button-middle")
        } finally {
            compose.mainClock.autoAdvance = true
        }
        section(MainDestination.Catalog)
        compose.onNode(hasText("Каталог") and hasClickAction()).assertIsSelected()
        compose.runOnIdle { assertEquals(1, libraryFixture.featuredCalls.size) }
        capture("pager-button-settled")
    }

    @Test
    fun tappingOriginalTabInterruptsProgrammaticScrollWithoutOpeningCatalog() {
        start()
        val origin = compose.onNodeWithTag("tab-Constructor", useUnmergedTree = true)
        val start = origin.getUnclippedBoundsInRoot().left
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText("Каталог").performClick()
            compose.mainClock.advanceTimeBy(112)
            assertTrue(origin.getUnclippedBoundsInRoot().left < start)
            compose.onNodeWithText("Конструктор").performClick()
        } finally {
            compose.mainClock.autoAdvance = true
        }
        section(MainDestination.Constructor)
        assertEquals(start, origin.getUnclippedBoundsInRoot().left)
        compose.runOnIdle { assertTrue(libraryFixture.featuredCalls.isEmpty()) }
    }

    @Test
    fun pagerTracksFingerInBothDirectionsAndStopsAtEdges() {
        start()
        val pager = compose.onNodeWithTag(MAIN_PAGER_TAG)
        val page = compose.onNodeWithTag("tab-Constructor", useUnmergedTree = true)
        val start = page.getUnclippedBoundsInRoot().left
        pager.performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.26f, 0f))
        }
        assertTrue(page.getUnclippedBoundsInRoot().left < start)
        section(MainDestination.Constructor)
        capture("pager-swipe-middle")
        pager.performTouchInput { cancel() }
        section(MainDestination.Constructor)
        assertEquals(start, page.getUnclippedBoundsInRoot().left)
        pager.performTouchInput { swipeRight() }
        section(MainDestination.Constructor)
        pager.performTouchInput { swipeLeft() }
        section(MainDestination.Catalog)
        pager.performTouchInput { swipeLeft() }
        section(MainDestination.Favorites)
        pager.performTouchInput { swipeLeft() }
        section(MainDestination.Favorites)
        pager.performTouchInput { swipeRight() }
        section(MainDestination.Catalog)
        pager.performTouchInput { swipeRight() }
        section(MainDestination.Constructor)
        compose.runOnIdle { assertEquals(1, libraryFixture.featuredCalls.size) }
    }

    @Test
    fun displaysLoadingErrorRetryAndEmptyCatalog() {
        val response = CompletableDeferred<DomainResult<List<CatalogIngredient>>>()
        fixture.load = { response.await() }
        start()
        openPicker()
        compose.onNodeWithText("Загрузка справочника…").assertIsDisplayed()
        capture("picker-loading-fake")
        response.complete(DomainResult.Failure(DomainError.NetworkUnavailable))
        compose.onNodeWithText("Нет подключения к интернету.").assertIsDisplayed()
        capture("picker-offline-fake")
        compose.runOnIdle { fixture.load = { DomainResult.Success(emptyList()) } }
        compose.onNodeWithText("Повторить").performClick()
        compose.onNodeWithText("Справочник пока пуст.").assertIsDisplayed()
        compose.onNodeWithText("Выберите ингредиенты").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(2, fixture.reads) }
    }

    @Test
    fun filterAndLocalSearchKeepSelectedIngredient() {
        start()
        openPicker()
        compose.onNodeWithText("Джин").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("лАйМ")
        compose.onNodeWithText("Лайм").assertIsDisplayed()
        compose.onNodeWithText("Зелень").performClick()
        compose.onNodeWithText("Ничего не найдено").assertIsDisplayed()
        compose.onNodeWithText("Фрукты").performClick()
        compose.onNodeWithText("Лайм").performClick()
        compose.onNode(hasSetTextAction()).performTextClearance()
        done(2)
        compose.onNodeWithContentDescription("Убрать ингредиент: Джин").assertIsDisplayed()
        compose.onNodeWithContentDescription("Убрать ингредиент: Лайм").assertIsDisplayed()
    }

    @Test
    fun pickerAndGenerationSurviveRotationThenBackCancels() {
        val response = CompletableDeferred<DomainResult<CocktailRecipe>>()
        fixture.generate = { response.await() }
        start()
        openPicker()
        compose.onNodeWithText("Джин").performClick()
        val initialModel = displayedModel
        rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
        route<IngredientPickerRoute>()
        capture("picker-landscape")
        compose.onNodeWithTag(INGREDIENT_LIST_TAG).performScrollToNode(hasText("Лайм"))
        compose.onNodeWithText("Лайм").performClick()
        done(2)
        compose.onNodeWithText("Создать коктейль").performClick()
        compose.onNodeWithText("Отменить генерацию").assertIsDisplayed()
        capture("constructor-generating-landscape-fake")
        rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)
        compose.onNodeWithText("Отменить генерацию").assertIsDisplayed()
        compose.onNodeWithText("Каталог").assertDoesNotExist()
        capture("constructor-generating-portrait-fake")
        compose.onNodeWithTag(MAIN_PAGER_TAG).performTouchInput { swipeLeft() }
        section(MainDestination.Constructor)
        compose.runOnIdle {
            assertTrue(libraryFixture.featuredCalls.isEmpty())
            assertSame(initialModel, displayedModel)
            assertEquals(1, fixture.reads)
            assertEquals(1, fixture.generations.size)
        }
        systemBack()
        section(MainDestination.Constructor)
        compose.onNodeWithText("Выбрано 2 из 8").assertIsDisplayed()
        compose.runOnIdle {
            response.complete(DomainResult.Success(recipeFixture(fixture.generations.single())))
            assertNull(fixture.sessions.find(fixtureId(100)))
        }
        section(MainDestination.Constructor)
    }

    @Test
    fun showsGenerationErrorKeepsSelectionAndRetriesOnlyOnTap() {
        fixture.generate = { DomainResult.Failure(DomainError.Timeout) }
        start()
        selectTwo()
        compose.onNodeWithText("Создать коктейль").performClick()
        compose.onNodeWithText("Ответ сервиса занял слишком много времени. Повторите попытку.").performScrollTo().assertIsDisplayed()
        section(MainDestination.Constructor)
        compose.onNodeWithText("Выбрано 2 из 8").performScrollTo().assertIsDisplayed()
        val selectedIds = ingredientList.take(2).map { it.id }
        compose.runOnIdle {
            assertEquals(listOf(selectedIds), fixture.generations)
            fixture.generate = { DomainResult.Success(recipeFixture(it)) }
        }
        compose
            .onNodeWithText("Повторить")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        route<PreparationRoute>()
        compose.runOnIdle { assertEquals(listOf(selectedIds, selectedIds), fixture.generations) }
    }

    @Test
    fun keepsRetryAfterAcrossRotationAndDoesNotGenerateWhenItExpires() {
        fixture.generate = { DomainResult.Failure(DomainError.RateLimited(30)) }
        start()
        selectTwo()
        val initialModel = displayedModel
        compose.onNodeWithText("Создать коктейль").performClick()
        compose.onNodeWithText("Повтор через 30 с").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Повторить").assertIsNotEnabled()

        elapsedMillis.set(10_000)
        waitForRetrySeconds(20)
        rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
        section(MainDestination.Constructor)
        compose.onNodeWithText("Повтор через 20 с").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Повторить").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Создать коктейль").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle {
            assertSame(initialModel, displayedModel)
            assertEquals(1, fixture.generations.size)
        }

        elapsedMillis.set(30_000)
        waitForRetrySeconds(0)
        compose.onNodeWithText("Повтор через 20 с").assertDoesNotExist()
        compose.onNodeWithText("Повторить").performScrollTo().assertIsEnabled()
        section(MainDestination.Constructor)
        compose.runOnIdle { assertEquals(1, fixture.generations.size) }
    }

    @Test
    fun showsLimitAndKeepsDoneAccessibleWithEightIngredientsInBothOrientations() =
        diagnoseFailure("eight-ingredients") {
            start()
            selectEight()
            val list = compose.onNodeWithTag(INGREDIENT_LIST_TAG)
            val limit = compose.onNodeWithText("Выбрано 8 из 8. Уберите ингредиент, чтобы добавить другой.")
            val doneButton = compose.onNodeWithText("Готово · выбрано 8")
            val ninth = ingredientList.last().name
            list.performScrollToNode(hasText(ninth))
            compose.onNodeWithText(ninth).assertIsNotEnabled()
            limit.assertIsDisplayed()
            doneButton.assertIsDisplayed().assertIsEnabled()
            list.performScrollToIndex(0)
            capture("review-picker-eight-portrait")
            done(8)
            compose.onNodeWithText("Выбрано 8 из 8").assertIsDisplayed()
            assertGenerateVisible()
            capture("review-constructor-eight-portrait")

            rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
            compose.onNodeWithText("Выбрано 8 из 8").assertIsDisplayed()
            assertGenerateVisible()
            capture("review-constructor-eight-landscape")
            val lastRemove = compose.onNodeWithContentDescription("Убрать ингредиент: Ром").performScrollTo().assertIsDisplayed()
            val removeNode = lastRemove.fetchSemanticsNode()
            val touchHeight = with(removeNode.layoutInfo.density) { removeNode.touchBoundsInRoot.height.toDp() }
            assertTrue("Remove button touch height: $touchHeight", touchHeight >= 48.dp)
            compose.onNodeWithText("Добавить ингредиенты").performScrollTo()
            openPicker()
            list.performScrollToNode(hasText(ninth))
            compose.onNodeWithText(ninth).assertIsNotEnabled()
            limit.assertIsDisplayed()
            doneButton.assertIsDisplayed().assertIsEnabled()
            capture("review-picker-eight-landscape-scrolled")
            list.performScrollToIndex(0)
            capture("review-picker-eight-landscape")
            val eighth = ingredientList[7].name
            list.performScrollToNode(hasText(eighth))
            compose.onNodeWithText(eighth).performClick()
            limit.assertDoesNotExist()
            done(7)
            compose.runOnIdle { assertTrue(fixture.generations.isEmpty()) }
        }

    @Test
    fun canScrollToGenerationWithEightIngredientsInACompactWindow() =
        diagnoseFailure("compact-eight-ingredients") {
            start()
            selectEight()
            done(8)
            compose.runOnIdle { maxContentHeight = 360.dp }

            val generate = compose.onNodeWithText("Создать коктейль")
            generate.assertIsNotDisplayed()
            generate.performScrollTo()
            assertGenerateVisible()
            capture("compact-constructor-after-scroll")
            generate.performClick()
            compose.onNodeWithText("Тестовый коктейль").assertIsDisplayed()
            compose.runOnIdle { assertEquals(listOf(ingredientList.take(8).map { it.id }), fixture.generations) }
        }

    @Test
    fun backgroundSuccessNavigatesOnceAndBackReleasesSession() {
        val response = CompletableDeferred<DomainResult<CocktailRecipe>>()
        fixture.generate = { response.await() }
        start()
        openPicker()
        compose.onNodeWithText("Джин").performClick()
        compose.onNodeWithText("Лайм").performClick()
        done(2)
        compose.onNodeWithText("Создать коктейль").performClick()
        compose.onNodeWithText("Отменить генерацию").assertIsDisplayed()
        val recipe = recipeFixture(compose.runOnIdle { fixture.generations.single() })
        scenario.moveToState(Lifecycle.State.CREATED)
        response.complete(DomainResult.Success(recipe))
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        scenario.onActivity { assertTrue(nav.currentMainSection() == MainDestination.Constructor) }
        scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText(recipe.name).assertIsDisplayed()
        route<PreparationRoute>()
        compose.onNodeWithText("30,00 мл").performScrollTo().assertIsDisplayed()
        capture("generated-preview-fake")
        scenario.recreate()
        compose.onNodeWithText(recipe.name).assertIsDisplayed()
        route<PreparationRoute>()
        systemBack()
        section(MainDestination.Constructor)
        compose.onNodeWithText("Выбрано 2 из 8").assertIsDisplayed()
        compose.runOnIdle {
            assertNull(fixture.sessions.find(recipe.id))
            assertEquals(1, fixture.generations.size)
        }
    }

    @Test
    fun missingRecipeReturnsToConstructorWithoutRegeneration() {
        start()
        compose.runOnIdle { nav.navigate(PreparationGraph(fixtureId(99))) }
        compose.onNodeWithText("Этот рецепт больше недоступен в текущей сессии.").assertIsDisplayed()
        section(MainDestination.Constructor)
        compose.runOnIdle { assertTrue(fixture.generations.isEmpty()) }
    }

    @Test
    fun appearanceIsAvailableInBothOrientationsWithOneLandscapeMenu() {
        start()
        compose.onNodeWithContentDescription("Оформление").performClick()
        compose.onNodeWithText("Тёмная тема").assertIsDisplayed().assertIsOn()
        capture("appearance-portrait")
        compose.onNodeWithText("Тёмная тема").performClick()
        compose.onNodeWithText("Тёмная тема").assertIsOff()
        compose.runOnIdle { assertEquals(false, preferences.darkTheme) }
        systemBack()
        rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
        capture("constructor-empty-landscape")
        compose.onNodeWithContentDescription("Оформление").assertDoesNotExist()
        compose.onNodeWithText("Разделы").performClick()
        compose.onNodeWithText("Конструктор").assertIsDisplayed()
        capture("sections-appearance-landscape")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val colors = compose.onNodeWithText("Динамические цвета")
            colors.performScrollTo()
            capture("sections-appearance-landscape-scrolled")
            colors.performClick()
            compose.runOnIdle { assertEquals(true, preferences.dynamicColors) }
        }
        compose.onNodeWithText("Каталог").performScrollTo().performClick()
        section(MainDestination.Catalog)
    }

    private fun start(testController: Boolean = false) {
        val models =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T = checkNotNull(modelClass.cast(fixture.newModel()))
            }
        ConstructorTestActivity.testContent = {
            val context = LocalContext.current
            val controller =
                if (testController) {
                    remember(context) {
                        TestNavHostController(context).apply {
                            navigatorProvider.addNavigator(ComposeNavigator())
                            navigatorProvider.addNavigator(DialogNavigator())
                        }
                    }
                } else {
                    rememberNavController()
                }
            val current = LocalConfiguration.current.orientation
            SideEffect {
                nav = controller
                orientation = current
            }
            CocktailMasterTheme(preferences.darkTheme, preferences.dynamicColors) {
                Box(Modifier.heightIn(max = maxContentHeight).clipToBounds()) {
                    AppNavigation(
                        fixture.sessions,
                        SettingsUiState(settings = preferences, loading = false),
                        AppearanceActions(
                            { preferences = preferences.copy(darkTheme = !preferences.darkTheme) },
                            { preferences = preferences.copy(dynamicColors = !preferences.dynamicColors) },
                            {},
                        ),
                        libraryFixture.editorNotices,
                        controller,
                        constructorModel = { entry ->
                            val model = viewModel<ConstructorViewModel>(viewModelStoreOwner = entry, factory = models)
                            SideEffect { displayedModel = model }
                            model
                        },
                        libraryModels = library,
                    )
                }
            }
        }
        scenario = ActivityScenario.launch(ConstructorTestActivity::class.java)
        rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)
    }

    private fun openPicker() {
        compose.onNodeWithText("Добавить ингредиенты").performClick()
        route<IngredientPickerRoute>()
    }

    private fun selectTwo() {
        openPicker()
        compose.onNodeWithText("Джин").performClick()
        compose.onNodeWithText("Лайм").performClick()
        done(2)
    }

    private fun selectEight() {
        openPicker()
        val list = compose.onNodeWithTag(INGREDIENT_LIST_TAG)
        ingredientList.take(8).forEach { ingredient ->
            list.performScrollToNode(hasText(ingredient.name))
            compose.onNodeWithText(ingredient.name).performClick()
        }
    }

    private fun constructorViewport() =
        compose
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .getUnclippedBoundsInRoot()

    private fun assertGenerateVisible() {
        val generate = compose.onNodeWithText("Создать коктейль").assertIsDisplayed().assertIsEnabled()
        val button = generate.getUnclippedBoundsInRoot()
        val viewport = constructorViewport()
        assertTrue("Generation button $button outside viewport $viewport", button.top >= viewport.top && button.bottom <= viewport.bottom)
    }

    private fun waitForRetrySeconds(seconds: Long) {
        compose.waitUntil(5_000) {
            (displayedModel.uiState.value.generation as? GenerationState.Failed)?.retrySeconds == seconds
        }
    }

    private fun done(count: Int) {
        compose.onNodeWithText("Готово · выбрано $count").performClick()
        section(MainDestination.Constructor)
    }

    private fun systemBack() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    private fun rotate(
        request: Int,
        expected: Int,
    ) {
        scenario.onActivity { it.requestedOrientation = request }
        compose.waitUntil(10_000) { orientation == expected }
    }

    private fun section(destination: MainDestination) {
        compose.runOnIdle { assertTrue(nav.currentMainSection() == destination) }
    }

    private inline fun <reified T : Any> route() {
        compose.runOnIdle { assertTrue("Ожидался маршрут ${T::class.simpleName}", nav.currentDestination?.hasRoute<T>() == true) }
    }

    private fun diagnoseFailure(
        name: String,
        test: () -> Unit,
    ) {
        runCatching(test).getOrElse { failure ->
            runCatching {
                val details = windowDetails()
                Log.e("ConstructorNavigation", details)
                failure.addSuppressed(AssertionError(details))
                screenshotFolder().resolve("failure-$name.txt").writeText(details)
            }.exceptionOrNull()?.let(failure::addSuppressed)
            runCatching { capture("failure-$name", force = true) }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    private fun windowDetails(): String {
        var window = "Activity unavailable"
        if (::scenario.isInitialized) {
            scenario.onActivity { activity ->
                val config = activity.resources.configuration
                val decor = activity.window.decorView
                val safeInsets =
                    ViewCompat.getRootWindowInsets(decor)?.getInsets(
                        WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
                    )
                val orientation = if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait"
                window =
                    "API=${Build.VERSION.SDK_INT} orientation=$orientation densityDpi=${config.densityDpi} " +
                    "fontScale=${config.fontScale} configuration=${config.screenWidthDp}x${config.screenHeightDp}dp " +
                    "decor=${decor.width}x${decor.height}px safeInsets=$safeInsets"
            }
        }
        val viewport = runCatching { constructorViewport() }.getOrNull()
        val button =
            runCatching {
                compose.onNodeWithText("Создать коктейль").getUnclippedBoundsInRoot()
            }.getOrNull()
        return "$window\nScroll viewport=$viewport, generation button=$button (bounds in root, dp)"
    }

    private fun screenshotFolder(): File {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val arguments = InstrumentationRegistry.getArguments()
        val output = arguments.getString("additionalTestOutputDir")?.let(::File) ?: instrumentation.targetContext.cacheDir
        return output.resolve("cm17-screenshots").apply { mkdirs() }
    }

    private fun capture(
        fileName: String,
        force: Boolean = false,
    ) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val arguments = InstrumentationRegistry.getArguments()
        if (!force && arguments.getString("cm17Capture") != "true") return
        compose.waitForIdle()
        val frameReady = CountDownLatch(1)
        instrumentation.runOnMainSync {
            val choreographer = Choreographer.getInstance()
            choreographer.postFrameCallback { choreographer.postFrameCallback { frameReady.countDown() } }
        }
        check(frameReady.await(5, TimeUnit.SECONDS))
        val screenshot = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            screenshotFolder().resolve("$fileName.png").outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            screenshot.recycle()
        }
    }
}
