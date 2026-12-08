package com.jannahos.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jannahos.ui.screens.*
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType

private data class Tab(val route: String, val label: String, val icon: Int)
private val TABS = listOf(
    Tab("today", "Today", com.jannahos.R.drawable.ic_tab_today),
    Tab("quran", "Quran", com.jannahos.R.drawable.ic_tab_quran),
    Tab("notes", "Notes", com.jannahos.R.drawable.ic_tab_notes),
    Tab("siraj", "SIRAJ", com.jannahos.R.drawable.ic_tab_siraj),
    Tab("you", "You", com.jannahos.R.drawable.ic_tab_you)
)
private val TAB_ROUTES: Set<String> = TABS.map { it.route }.toSet()

private fun NavBackStackEntry.isTab(): Boolean {
    val r = destination.route ?: return false
    return r in TAB_ROUTES
}

@Composable
fun JannahApp(startDestination: String = "today") {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "today"
    val showBottomBar = currentRoute in TAB_ROUTES

    val goTo: (String) -> Unit = { route ->
        nav.navigate(route) {
            popUpTo(nav.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = JannahColors.Cream,
        bottomBar = {
            // Slide the bar instead of removing it instantly, so pages don't jump by its height.
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(150))
            ) {
                NavigationBar(containerColor = JannahColors.Surface, tonalElevation = 0.dp) {
                    TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val tint by animateColorAsState(
                            targetValue = if (selected) JannahColors.Orange else JannahColors.Muted,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "tabTint"
                        )
                        NavigationBarItem(
                            selected = selected,
                            onClick = { if (!selected) goTo(tab.route) },
                            icon = { Icon(androidx.compose.ui.res.painterResource(tab.icon), contentDescription = tab.label, tint = tint, modifier = Modifier.size(22.dp)) },
                            label = { Text(tab.label, style = JannahType.micro, color = tint) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = JannahColors.OrangeSoft,
                                selectedIconColor = JannahColors.Orange,
                                selectedTextColor = JannahColors.Orange,
                                unselectedIconColor = JannahColors.Muted,
                                unselectedTextColor = JannahColors.Muted
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = startDestination,
            modifier = Modifier.fillMaxSize().padding(padding),
            // Tabs cross-fade; deeper pages slide in from the right and back out on return.
            enterTransition = {
                if (initialState.isTab() && targetState.isTab()) fadeIn(tween(200))
                else slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(220))
            },
            exitTransition = {
                if (initialState.isTab() && targetState.isTab()) fadeOut(tween(160))
                else slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it / 10 } + fadeOut(tween(200))
            },
            popEnterTransition = {
                if (initialState.isTab() && targetState.isTab()) fadeIn(tween(200))
                else slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it / 10 } + fadeIn(tween(220))
            },
            popExitTransition = {
                if (initialState.isTab() && targetState.isTab()) fadeOut(tween(160))
                else slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(180))
            }
        ) {
            composable("siraj") { SirajScreen(onNavigate = goTo) }
            composable("today") {
                HomeScreen(onNavigate = { route ->
                    if (route in TAB_ROUTES) goTo(route) else nav.navigate(route)
                })
            }
            composable("siraj_ai") { SirajAiSettingsScreen(onBack = { nav.popBackStack() }) }
            composable("pray") { PrayScreen(onBack = { nav.popBackStack() }) }
            composable("quran") {
                QuranTabScreen(
                    onOpenSurah = { surah, ayah -> nav.navigate("read/$surah/$ayah") },
                    onNavigateToSearch = { nav.navigate("search") },
                    onNavigateToPlan = { nav.navigate("plan") },
                    onOpenMushaf = { nav.navigate("mushaf/${lastMushafPage(nav.context)}/604") }
                )
            }
            composable("read/{surah}/{ayah}") { entry ->
                val surah = entry.arguments?.getString("surah")?.toIntOrNull() ?: 1
                val ayah = entry.arguments?.getString("ayah")?.toIntOrNull() ?: 1
                ErrorBoundary("Quran") {
                    com.jannahos.ui.quran.QuranReaderScreen(
                        surahNumber = surah,
                        startAyah = ayah,
                        onBack = { nav.popBackStack() },
                        onOpenMushaf = { page -> nav.navigate("mushaf/$page/604") }
                    )
                }
            }
            composable("search") {
                QuranSearchScreen(onBack = { nav.popBackStack() }, onNavigateToPage = { page -> nav.navigate("mushaf/$page/604") })
            }
            composable("plan") {
                KhatmScreen(onBack = { nav.popBackStack() }, onOpenRange = { start, end -> nav.navigate("mushaf/$start/$end") })
            }
            composable("mushaf/{startPage}/{endPage}") { entry ->
                val startPage = entry.arguments?.getString("startPage")?.toIntOrNull() ?: 1
                val endPage = entry.arguments?.getString("endPage")?.toIntOrNull() ?: 604
                MushafPageScreen(
                    startPage = startPage,
                    portionEnd = endPage.takeIf { it in startPage until 604 },
                    onBack = { nav.popBackStack() }
                )
            }
            composable("you") { YouScreen(onNavigate = { route -> nav.navigate(route) }) }
            composable("notes") { ErrorBoundary("Notes") { NotesScreen(onBack = null) } }
            composable("diary") { ErrorBoundary("Diary") { DiaryScreen(onBack = { nav.popBackStack() }) } }
            composable("backup") { BackupScreen(onBack = { nav.popBackStack() }) }
            composable("letters") { LettersScreen(onBack = { nav.popBackStack() }) }
            composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
            composable("layer") { ErrorBoundary("Layer") { LayerScreen(onBack = { nav.popBackStack() }) } }
            composable("ramadan") { RamadanScreen(onBack = { nav.popBackStack() }) }
            composable("sanctuary") { SanctuaryScreen(onExit = { nav.popBackStack() }) }
            composable("adhkar") { AdhkarScreen(onBack = { nav.popBackStack() }) }
            composable("sound_profile") { SoundProfileScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
