package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination

/** Преобразует исключительно корневые маршруты в разделы неподвижной панели. */
internal fun NavDestination.mainSection(): MainDestination? =
    when {
        hasRoute<ConstructorRoute>() -> MainDestination.Constructor
        hasRoute<CatalogRoute>() -> MainDestination.Catalog
        hasRoute<FavoritesRoute>() -> MainDestination.Favorites
        else -> null
    }

/** Длительность и смещение перехода между двумя записями навигации. */
internal data class RouteSlide(
    val duration: Int,
    val direction: Int,
    val distance: Float,
) {
    /** Рисует вход со стороны целевого раздела или дочернего маршрута. */
    fun enter() = slideInHorizontally(tween(duration)) { (direction * distance * it).toInt() } + fadeIn(tween(duration))

    /** Рисует выход старого содержимого в противоположную сторону. */
    fun exit() = slideOutHorizontally(tween(duration)) { (-direction * distance * it).toInt() } + fadeOut(tween(duration))
}

/** Определяет направление по порядку вкладок или по операции навигации. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.routeSlide(pop: Boolean): RouteSlide {
    val from = initialState.destination
    val to = targetState.destination
    val old = from.mainSection()
    val next = to.mainSection()
    if (old != null && next != null) return RouteSlide(240, if (next.ordinal > old.ordinal) 1 else -1, 0.18f)
    val cooking =
        from.hasRoute<PreparationRoute>() || to.hasRoute<PreparationRoute>() ||
            from.hasRoute<ResultRoute>() || to.hasRoute<ResultRoute>()
    return RouteSlide(if (cooking) 300 else 280, if (pop) -1 else 1, 1f)
}
