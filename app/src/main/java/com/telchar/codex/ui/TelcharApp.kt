package com.telchar.codex.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Hexagon
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.telchar.codex.data.Codex
import com.telchar.codex.data.CodexRepository
import com.telchar.codex.data.ProgressStore
import com.telchar.codex.ui.screens.AgesScreen
import com.telchar.codex.ui.screens.JournalScreen
import com.telchar.codex.ui.screens.QuizScreen
import com.telchar.codex.ui.screens.TimersScreen
import com.telchar.codex.ui.screens.CodexScreen
import com.telchar.codex.ui.screens.DisciplineScreen
import com.telchar.codex.ui.screens.EraScreen
import com.telchar.codex.ui.screens.HallScreen
import com.telchar.codex.ui.screens.CalcScreen
import com.telchar.codex.ui.screens.PathScreen
import com.telchar.codex.ui.screens.SearchScreen
import com.telchar.codex.ui.screens.TableScreen
import com.telchar.codex.ui.screens.TablesScreen
import com.telchar.codex.ui.screens.TechniqueScreen
import com.telchar.codex.ui.theme.Forge

val LocalCodex = staticCompositionLocalOf<Codex> { error("Codex not loaded") }
val LocalProgress = staticCompositionLocalOf<ProgressStore> { error("Progress not loaded") }
val LocalJournal = staticCompositionLocalOf<com.telchar.codex.data.JournalStore> { error("Journal not loaded") }

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("hall", "Hall", Icons.Outlined.Hexagon),
    Tab("codex", "Codex", Icons.Outlined.AutoStories),
    Tab("ages", "Ages", Icons.Outlined.HistoryEdu),
    Tab("tables", "Tables", Icons.Outlined.TableChart),
)

/** Navigation actions shared by every screen. */
class Nav(private val c: NavHostController) {
    fun back() = c.popBackStack()
    fun discipline(id: String) = c.navigate("discipline/$id")
    fun technique(id: String) = c.navigate("technique/$id")
    fun era(id: String) = c.navigate("era/$id")
    fun table(id: String) = c.navigate("table/$id")
    fun search() = c.navigate("search")
    fun path(id: String) = c.navigate("path/$id")
    fun calc(id: String) = c.navigate("calc/$id")
    fun journal(logFor: String? = null) = c.navigate(if (logFor != null) "journal?log=$logFor" else "journal")
    fun quiz() = c.navigate("quiz")
    fun glossary() = c.navigate("glossary")
    fun timers() = c.navigate("timers")
    fun flashcards() = c.navigate("flashcards")
    fun stock() = c.navigate("stock")
    fun orders() = c.navigate("orders")
    fun bench(id: String) = c.navigate("bench/$id")
    fun tab(route: String) = c.navigate(route) {
        popUpTo(c.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun TelcharApp() {
    val context = LocalContext.current
    val codex = remember { CodexRepository.load(context.applicationContext) }
    val progress = remember { ProgressStore(context.applicationContext) }
    val journal = remember { com.telchar.codex.data.JournalStore(context.applicationContext) }
    val controller = rememberNavController()
    val nav = remember(controller) { Nav(controller) }
    val backStack by controller.currentBackStackEntryAsState()
    val current = backStack?.destination?.route

    CompositionLocalProvider(LocalCodex provides codex, LocalProgress provides progress, LocalJournal provides journal) {
        Scaffold(
            containerColor = Forge.Void,
            bottomBar = {
                NavigationBar(containerColor = Forge.Deep, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = current == tab.route,
                            onClick = { nav.tab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Forge.Void,
                                selectedTextColor = Forge.Mithril,
                                indicatorColor = Forge.Mithril,
                                unselectedIconColor = Forge.Muted,
                                unselectedTextColor = Forge.Muted,
                            ),
                        )
                    }
                }
            },
        ) { padding ->
            NavHost(controller, startDestination = "hall", modifier = Modifier.padding(padding)) {
                composable("hall") { HallScreen(nav) }
                composable("codex") { CodexScreen(nav) }
                composable("ages") { AgesScreen(nav) }
                composable("tables") { TablesScreen(nav) }
                composable("search") { SearchScreen(nav) }
                composable("discipline/{id}") { DisciplineScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("technique/{id}") { TechniqueScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("era/{id}") { EraScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("table/{id}") { TableScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("path/{id}") { PathScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("calc/{id}") { CalcScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("journal?log={log}", arguments = listOf(androidx.navigation.navArgument("log") { nullable = true; defaultValue = null })) { JournalScreen(nav, it.arguments?.getString("log")) }
                composable("quiz") { QuizScreen(nav) }
                composable("glossary") { com.telchar.codex.ui.screens.GlossaryScreen(nav) }
                composable("timers") { TimersScreen(nav) }
                composable("bench/{id}") { com.telchar.codex.ui.screens.BenchModeScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("orders") { com.telchar.codex.ui.screens.OrdersScreen(nav) }
                composable("stock") { com.telchar.codex.ui.screens.StockScreen(nav) }
                composable("flashcards") { com.telchar.codex.ui.screens.FlashcardsScreen(nav) }
            }
        }
        com.telchar.codex.ui.components.UpdatePrompt()
    }
}

