package com.telchar.codex.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Hexagon
import androidx.compose.material.icons.outlined.HistoryEdu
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
import com.telchar.codex.ui.components.SystemAlerts
import com.telchar.codex.ui.components.BenchFeel
import com.telchar.codex.ui.components.FocusRoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.telchar.codex.data.Codex
import com.telchar.codex.data.CodexRepository
import com.telchar.codex.data.ProgressStore
import com.telchar.codex.ui.screens.AgesScreen
import com.telchar.codex.ui.screens.CodexScreen
import com.telchar.codex.ui.screens.DisciplineScreen
import com.telchar.codex.ui.screens.EraScreen
import com.telchar.codex.ui.screens.HallScreen
import com.telchar.codex.ui.screens.PathScreen
import com.telchar.codex.ui.screens.SearchScreen
import com.telchar.codex.ui.screens.TechniqueScreen
import com.telchar.codex.ui.theme.Forge

val LocalCodex = staticCompositionLocalOf<Codex> { error("Codex not loaded") }
val LocalProgress = staticCompositionLocalOf<ProgressStore> { error("Progress not loaded") }
val LocalJournal = staticCompositionLocalOf<com.telchar.codex.data.JournalStore> { error("Journal not loaded") }
val LocalPractice = staticCompositionLocalOf<com.telchar.codex.data.PracticeStore> { error("Practice not loaded") }
val LocalRecall = staticCompositionLocalOf<com.telchar.codex.data.RecallStore> { error("Recall not loaded") }

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("hall", "Hall", Icons.Outlined.Hexagon),
    Tab("tree", "Tree", Icons.Outlined.AccountTree),
    Tab("codex", "Codex", Icons.Outlined.AutoStories),
    Tab("ages", "Ages", Icons.Outlined.HistoryEdu),
)

/**
 * Which bottom tab a screen belongs to, so the bar still says where you are three screens deep.
 * Screens reached from several places (a technique, search) keep the tab you came from.
 */
private var lastTab = "hall"
internal fun tabFor(route: String?): String {
    val r = route ?: return lastTab
    val tab = when {
        r == "hall" || r == "comfort" || r == "practice-log" || r.startsWith("troubles") || r.startsWith("trouble/") -> "hall"
        r == "tree" || r == "achievements" || r.startsWith("level/") -> "tree"
        r == "codex" || r.startsWith("discipline/") || r == "glossary" -> "codex"
        r == "ages" || r.startsWith("era/") || r == "styles" || r.startsWith("style/") -> "ages"
        else -> null
    }
    if (tab != null) lastTab = tab
    return tab ?: lastTab
}

/** Navigation actions shared by every screen. */
class Nav(private val c: NavHostController) {
    fun back() = c.popBackStack()
    fun discipline(id: String) = c.navigate("discipline/$id")
    fun technique(id: String) = c.navigate("technique/$id")
    fun era(id: String) = c.navigate("era/$id")
    fun search() = c.navigate("search")
    fun path(id: String) = c.navigate("path/$id")
    fun bench(id: String) = c.navigate("bench/$id")
    fun level(n: Int) = c.navigate("level/$n")
    fun achievements() = c.navigate("achievements")
    fun fix() = c.navigate("fix")
    /** "due" for today's review, or a technique id to drill that guide. */
    fun practice(id: String) = c.navigate("practice/$id")
    fun practiceLog() = c.navigate("practice-log")
    fun glossary() = c.navigate("glossary")
    fun comfort() = c.navigate("comfort")
    fun styles() = c.navigate("styles")
    fun style(id: String) = c.navigate("style/$id")
    fun troubleshooter() = c.navigate("troubles")
    fun trouble(id: String) = c.navigate("trouble/$id")
    fun recall(scope: String = "due") = c.navigate("recall/$scope")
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
    val recall = remember { com.telchar.codex.data.RecallStore(context.applicationContext) }
    val practice = remember { com.telchar.codex.data.PracticeStore(context.applicationContext) }
    val controller = rememberNavController()
    val nav = remember(controller) { Nav(controller) }
    val backStack by controller.currentBackStackEntryAsState()
    val current = backStack?.destination?.route

    CompositionLocalProvider(LocalCodex provides codex, LocalProgress provides progress, LocalJournal provides journal, LocalRecall provides recall, LocalPractice provides practice) {
        Scaffold(
            containerColor = Forge.Void,
            bottomBar = {
                // a hairline above the bar separates it from content without a heavy shadow
                androidx.compose.foundation.layout.Column {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Forge.Line, Forge.Mithril.copy(alpha = 0.35f), Forge.Line))))
                NavigationBar(containerColor = Forge.Deep, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = tabFor(current) == tab.route,
                            onClick = { nav.tab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            // a soft tinted pill instead of a solid bright one: clear where you are, without glare
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Forge.Mithril,
                                selectedTextColor = Forge.Mithril,
                                indicatorColor = Forge.Mithril.copy(alpha = 0.16f),
                                unselectedIconColor = Forge.Muted,
                                unselectedTextColor = Forge.Muted,
                            ),
                        )
                    }
                }
                }
            },
        ) { padding ->
            // while the forge timer or a break offer floats above the tabs, the page ends above it,
            // so it never covers the last line of a list or bench mode's Done button
            val timer = com.telchar.codex.ui.components.ForgeTimer
            val floating = when {
                timer.running -> 76.dp
                timer.offerBreak > 0 -> 112.dp
                else -> 0.dp
            }
            // the padding already holds the status bar, so mark it used: screens that ask for the status bar
            // inset again would otherwise leave a second empty band above every header
            NavHost(controller, startDestination = "hall", modifier = Modifier.padding(padding).consumeWindowInsets(padding).padding(bottom = floating), enterTransition = { com.telchar.codex.ui.theme.Motion.enter }, exitTransition = { com.telchar.codex.ui.theme.Motion.exit }) {
                composable("hall") { HallScreen(nav) }
                composable("tree") { com.telchar.codex.ui.screens.SkillTreeScreen(nav) }
                composable("achievements") { com.telchar.codex.ui.screens.AchievementsScreen(nav) }
                composable("codex") { CodexScreen(nav) }
                composable("ages") { AgesScreen(nav) }
                composable("search") { SearchScreen(nav) }
                composable("fix") { com.telchar.codex.ui.screens.FixScreen(nav) }
                composable("discipline/{id}") { DisciplineScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("technique/{id}") { TechniqueScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("era/{id}") { EraScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("path/{id}") { PathScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("level/{n}") { com.telchar.codex.ui.screens.LevelScreen(nav, it.arguments?.getString("n")?.toIntOrNull() ?: 1) }
                composable("practice/{id}") { com.telchar.codex.ui.screens.PracticeScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("practice-log") { com.telchar.codex.ui.screens.PracticeLogScreen(nav) }
                composable("comfort") { com.telchar.codex.ui.screens.ComfortScreen(nav) }
                composable("glossary") { com.telchar.codex.ui.screens.GlossaryScreen(nav) }
                composable("styles") { com.telchar.codex.ui.screens.StylesScreen(nav) }
                composable("style/{id}") { com.telchar.codex.ui.screens.StyleScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("troubles") { com.telchar.codex.ui.screens.TroubleshooterScreen(nav) }
                composable("trouble/{id}") { com.telchar.codex.ui.screens.TroubleScreen(nav, it.arguments?.getString("id").orEmpty()) }
                composable("recall/{scope}") { com.telchar.codex.ui.screens.RecallScreen(nav, it.arguments?.getString("scope") ?: "due") }
                composable("bench/{id}") { com.telchar.codex.ui.screens.BenchModeScreen(nav, it.arguments?.getString("id").orEmpty()) }
            }
        }
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) { SystemAlerts(); BenchFeel(); FocusRoom() }
        com.telchar.codex.ui.components.UpdatePrompt()
    }
}

