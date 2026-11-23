package uz.abdulaziz.quronsanoq

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import uz.abdulaziz.quronsanoq.ui.components.AppIcons
import uz.abdulaziz.quronsanoq.ui.home.HomeScreen
import uz.abdulaziz.quronsanoq.ui.pages.PagesScreen
import uz.abdulaziz.quronsanoq.ui.practice.PracticeScreen
import uz.abdulaziz.quronsanoq.ui.practice.PracticeSetupScreen
import uz.abdulaziz.quronsanoq.ui.settings.SettingsScreen
import uz.abdulaziz.quronsanoq.ui.stats.StatsScreen
import uz.abdulaziz.quronsanoq.ui.theme.SahifaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SahifaTheme {
                AppRoot()
            }
        }
    }
}

private object Routes {
    const val HOME = "home"
    const val PAGES = "pages"
    const val PAGES_PATTERN = "pages?focus={focus}"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val SETUP_PATTERN = "practice/setup?start={start}"
    const val RUN_PATTERN = "practice/run/{start}/{count}/{reps}"

    fun pages(focus: Int) = "pages?focus=$focus"
    fun setup(start: Int) = "practice/setup?start=$start"
    fun run(start: Int, count: Int, reps: Int) = "practice/run/$start/$count/$reps"
}

private data class TopLevel(val route: String, val pattern: String, val labelRes: Int, val icon: ImageVector)

@Composable
private fun AppRoot() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination

    val tabs = listOf(
        TopLevel(Routes.HOME, Routes.HOME, R.string.tab_home, Icons.Filled.Home),
        TopLevel(Routes.PAGES, Routes.PAGES_PATTERN, R.string.tab_pages, AppIcons.Grid),
        TopLevel(Routes.STATS, Routes.STATS, R.string.tab_stats, AppIcons.BarChart),
        TopLevel(Routes.SETTINGS, Routes.SETTINGS, R.string.tab_settings, Icons.Filled.Settings)
    )
    val showBar = tabs.any { tab -> destination?.hierarchy?.any { it.route == tab.pattern } == true }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    tabs.forEach { tab ->
                        val selected = destination?.hierarchy?.any { it.route == tab.pattern } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { nav.navigateTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(navController = nav, startDestination = Routes.HOME) {
            composable(Routes.HOME) {
                HomeScreen(
                    contentPadding = padding,
                    onStartPractice = { nav.navigate(Routes.setup(it)) },
                    onOpenPage = { nav.navigate(Routes.pages(it)) { launchSingleTop = true } },
                    onOpenSettings = { nav.navigateTab(Routes.SETTINGS) },
                    onOpenStats = { nav.navigateTab(Routes.STATS) }
                )
            }
            composable(
                Routes.PAGES_PATTERN,
                arguments = listOf(navArgument("focus") { type = NavType.IntType; defaultValue = 0 })
            ) { entry ->
                val focus = entry.arguments?.getInt("focus") ?: 0
                PagesScreen(contentPadding = padding, focusPage = focus.takeIf { it > 0 })
            }
            composable(Routes.STATS) {
                StatsScreen(contentPadding = padding, onOpenPage = { nav.navigate(Routes.pages(it)) { launchSingleTop = true } })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(contentPadding = padding)
            }
            composable(
                Routes.SETUP_PATTERN,
                arguments = listOf(navArgument("start") { type = NavType.IntType; defaultValue = 1 })
            ) { entry ->
                PracticeSetupScreen(
                    initialStart = entry.arguments?.getInt("start") ?: 1,
                    onBack = { nav.popBackStack() },
                    onStart = { start, count, reps ->
                        nav.navigate(Routes.run(start, count, reps)) {
                            popUpTo(Routes.SETUP_PATTERN) { inclusive = true }
                        }
                    }
                )
            }
            composable(
                Routes.RUN_PATTERN,
                arguments = listOf(
                    navArgument("start") { type = NavType.IntType },
                    navArgument("count") { type = NavType.IntType },
                    navArgument("reps") { type = NavType.IntType }
                )
            ) { entry ->
                val args = entry.arguments
                PracticeScreen(
                    startPage = args?.getInt("start") ?: 1,
                    pageCount = args?.getInt("count") ?: 1,
                    reps = args?.getInt("reps") ?: 1,
                    onExit = { nav.popBackStack() }
                )
            }
        }
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
