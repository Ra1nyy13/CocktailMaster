package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.LocalOwnersProvider
import androidx.navigation.compose.composable
import kotlin.math.roundToInt

/** Связывает типобезопасный маршрут с содержимым, которое можно рисовать во время жеста возврата. */
internal class NavigationScreens {
    @PublishedApi
    internal val content = mutableMapOf<kotlin.reflect.KClass<*>, @Composable (NavBackStackEntry) -> Unit>()

    /** Регистрирует запись ComposeNavigator и экран для интерактивного перехода. */
    inline fun <reified T : Any> NavGraphBuilder.screen(noinline body: @Composable (NavBackStackEntry) -> Unit) {
        content[T::class] = body
        composable<T> { entry -> body(entry) }
    }

    /** Рисует содержимое указанной записи. */
    @Composable
    fun Render(entry: NavBackStackEntry) {
        content.entries.first { entry.destination.hasRoute(it.key) }.value(entry)
    }
}

private data class ChildExit(
    val canSwipe: Boolean,
    val request: () -> Unit,
)

private val LocalChildExits = staticCompositionLocalOf<MutableMap<String, ChildExit>> { error("No navigation host") }

/** Направляет системный Back и жест в обработчик экранной кнопки закрытия. */
@Composable
internal fun ChildRouteExit(
    entry: NavBackStackEntry,
    canSwipe: Boolean = true,
    onExit: () -> Unit,
) {
    val exits = LocalChildExits.current
    val currentExit by rememberUpdatedState(onExit)
    DisposableEffect(entry, exits, canSwipe) {
        exits[entry.id] = ChildExit(canSwipe) { currentExit() }
        onDispose { exits.remove(entry.id) }
    }
}

private const val PARENT_SHIFT = 0.16f
private const val DISMISS_THRESHOLD = 0.35f
private const val CANCEL_MS = 160

private data class Slide(
    val top: NavBackStackEntry,
    val under: NavBackStackEntry,
    val closing: Boolean,
) {
    val duration: Int
        get() = if (top.isCooking || under.isCooking) 300 else 280
}

private val NavBackStackEntry.isCooking: Boolean
    get() = destination.hasRoute<PreparationRoute>() || destination.hasRoute<ResultRoute>()

private fun slideBetween(
    settled: NavBackStackEntry,
    current: NavBackStackEntry,
    backStack: List<NavBackStackEntry>,
): Slide {
    val closing = backStack.indexOf(settled) !in 0 until backStack.lastIndex
    return if (closing) Slide(settled, current, true) else Slide(current, settled, false)
}

/** Рисует до двух записей ComposeNavigator, сохраняя владельцев состояния и время переходов. */
@Composable
internal fun InteractiveNavHost(
    nav: NavHostController,
    graph: NavGraph,
    screens: NavigationScreens,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    nav.setViewModelStore(checkNotNull(LocalViewModelStoreOwner.current).viewModelStore)
    nav.graph = graph
    val navigator = nav.navigatorProvider.getNavigator<ComposeNavigator>(ComposeNavigator::class.java)
    DisposableEffect(nav, lifecycleOwner) {
        nav.setLifecycleOwner(lifecycleOwner)
        onDispose { nav.visibleEntries.value.forEach(navigator::onTransitionComplete) }
    }

    val backStack by navigator.backStack.collectAsState()
    val current = backStack.lastOrNull() ?: return
    val previous = backStack.getOrNull(backStack.lastIndex - 1)
    val holder = rememberSaveableStateHolder()
    val exits = remember { mutableStateMapOf<String, ChildExit>() }
    var settled by remember { mutableStateOf(current) }
    var motion by remember { mutableStateOf<Slide?>(null) }
    var fraction by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var releases by remember { mutableIntStateOf(0) }
    val pending = if (motion == null && current != settled) slideBetween(settled, current, backStack) else null
    val transition = motion ?: pending

    BackHandler(backStack.size > 1) {
        if (!dragging && motion == null && current.lifecycle.currentState == Lifecycle.State.RESUMED) {
            exits[current.id]?.request?.invoke() ?: nav.popBackStack()
        }
    }

    LaunchedEffect(current, releases) {
        if (dragging || nav.currentBackStackEntry != current) return@LaunchedEffect
        if (settled != current) {
            val gesture = motion?.takeIf { it.closing && it.top == settled && it.under == current }
            if (gesture == null) {
                motion = slideBetween(settled, current, backStack)
                fraction = 0f
                if (coroutineContext[MotionDurationScale]?.scaleFactor != 0f) {
                    // Разрешаем экрану создать первый layout до начала отсчёта анимации.
                    withFrameNanos { }
                    withFrameNanos { }
                }
            }
            val duration = checkNotNull(motion).duration
            animate(fraction, 1f, animationSpec = tween(((1f - fraction) * duration).roundToInt())) { value, _ -> fraction = value }
        } else if (motion != null) {
            animate(fraction, 0f, animationSpec = tween(CANCEL_MS)) { value, _ -> fraction = value }
        }
        if (nav.currentBackStackEntry == current) {
            settled = current
            motion = null
            fraction = 0f
            nav.visibleEntries.value.forEach(navigator::onTransitionComplete)
        }
    }

    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val left = maxOf(WindowInsets.systemGestures.getLeft(density, direction), with(density) { 24.dp.roundToPx() })
    val right = maxOf(WindowInsets.systemGestures.getRight(density, direction), with(density) { 24.dp.roundToPx() })
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val swipeEnabled = !imeVisible && exits[current.id]?.canSwipe == true
    val topEntry by rememberUpdatedState(current)
    val previousEntry by rememberUpdatedState(previous)
    val canSwipe by rememberUpdatedState(swipeEnabled)

    CompositionLocalProvider(LocalChildExits provides exits) {
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(left, right) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!canSwipe || down.position.x < left || down.position.x > size.width - right) return@awaitEachGesture
                        var distance = 0f
                        val first =
                            awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                val top = topEntry
                                val parent = previousEntry
                                if (over > 0f && parent != null && motion == null && settled == top && canSwipe &&
                                    top.lifecycle.currentState == Lifecycle.State.RESUMED
                                ) {
                                    motion = Slide(top, parent, true)
                                    dragging = true
                                    distance = over
                                    fraction = (distance / size.width).coerceIn(0f, 1f)
                                    change.consume()
                                }
                            } ?: return@awaitEachGesture
                        val started = motion ?: return@awaitEachGesture
                        try {
                            val completed =
                                horizontalDrag(first.id) {
                                    distance = (distance + it.position.x - it.previousPosition.x).coerceIn(0f, size.width.toFloat())
                                    fraction = distance / size.width
                                    it.consume()
                                }
                            if (completed && fraction >= DISMISS_THRESHOLD && nav.currentBackStackEntry == started.top) {
                                exits[started.top.id]?.request?.invoke()
                            }
                        } finally {
                            dragging = false
                            releases++
                        }
                    }
                },
        ) {
            val top = transition?.top ?: current
            val under = transition?.under ?: previous?.takeIf { exits[current.id]?.canSwipe == true }
            listOfNotNull(under, top).forEach { entry ->
                key(entry.id) {
                    val isTop = entry == top
                    val routeName =
                        entry.destination.route
                            .orEmpty()
                            .substringBefore('/')
                            .substringBefore('?')
                            .substringAfterLast('.')
                    val semantics = if (entry == current) Modifier else Modifier.clearAndSetSemantics { hideFromAccessibility() }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val progress = if (pending == null) fraction else 0f
                                val closing = transition?.closing ?: false
                                translationX =
                                    when {
                                        transition == null -> 0f
                                        isTop -> size.width * if (closing) progress else 1f - progress
                                        else -> -size.width * PARENT_SHIFT * if (closing) 1f - progress else progress
                                    }
                            }.testTag("route-$routeName")
                            .then(semantics),
                    ) {
                        entry.LocalOwnersProvider(holder) { screens.Render(entry) }
                    }
                }
            }
        }
    }
}
