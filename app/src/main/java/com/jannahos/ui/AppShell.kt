package com.jannahos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jannahos.ui.screens.AlertsPage
import com.jannahos.ui.screens.AppsPage
import com.jannahos.ui.screens.CityPage
import com.jannahos.ui.screens.DuringPage
import com.jannahos.ui.screens.HealthPage
import com.jannahos.ui.screens.HomeScreen
import com.jannahos.ui.screens.MasjidPage
import com.jannahos.ui.screens.MethodPage
import com.jannahos.ui.screens.PlanPage
import com.jannahos.ui.screens.SettingsPage
import com.jannahos.ui.screens.TimesPage
import com.jannahos.ui.theme.JannahColors

/** Every place in the app. */
enum class Route { HOME, SETTINGS, TIMES, CITY, METHOD, MASJID, ALERTS, DURING, APPS, PLAN, HEALTH }

/** The back stack: one activity, so moving between pages is one continuous animation. */
class Nav(start: List<Route> = listOf(Route.HOME)) {
    var stack by mutableStateOf(start)
        private set

    fun go(r: Route) { if (stack.last() != r) stack = stack + r }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) }

    companion object {
        val Saver = listSaver<Nav, String>(save = { n -> n.stack.map { it.name } }, restore = { Nav(it.map(Route::valueOf)) })
    }
}

@Composable
fun rememberNav(): Nav = rememberSaveable(saver = Nav.Saver) { Nav() }

private val Smooth = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@Composable
fun AppShell(nav: Nav) {
    BackHandler(enabled = nav.stack.size > 1) { nav.back() }
    // Each page keeps its scroll position while another is on top of it.
    val holder = rememberSaveableStateHolder()
    AnimatedContent(
        targetState = nav.stack,
        contentKey = { it.last() },
        label = "pages",
        transitionSpec = {
            // The deeper page slides over the one below; "Start" follows the reading direction.
            val deeper = targetState.size >= initialState.size
            val spec = tween<androidx.compose.ui.unit.IntOffset>(340, easing = Smooth)
            val t = if (deeper) slideIntoContainer(SlideDirection.Start, spec) togetherWith
                (slideOutOfContainer(SlideDirection.Start, spec) { it / 4 } + fadeOut(tween(340), targetAlpha = 0.4f))
            else (slideIntoContainer(SlideDirection.End, spec) { it / 4 } + fadeIn(tween(340), initialAlpha = 0.4f)) togetherWith
                slideOutOfContainer(SlideDirection.End, spec)
            t.apply { targetContentZIndex = targetState.size.toFloat() }
        }
    ) { stack ->
        val page = stack.last()
        holder.SaveableStateProvider(page.name) {
            Box(Modifier.fillMaxSize().background(JannahColors.Cream)) {
                when (page) {
                    Route.HOME -> HomeScreen(nav::go)
                    Route.SETTINGS -> SettingsPage(nav)
                    Route.TIMES -> TimesPage(nav)
                    Route.CITY -> CityPage(nav::back)
                    Route.METHOD -> MethodPage(nav)
                    Route.MASJID -> MasjidPage(nav)
                    Route.ALERTS -> AlertsPage(nav)
                    Route.DURING -> DuringPage(nav)
                    Route.APPS -> AppsPage(nav)
                    Route.PLAN -> PlanPage(nav)
                    Route.HEALTH -> HealthPage(nav)
                }
            }
        }
    }
}
