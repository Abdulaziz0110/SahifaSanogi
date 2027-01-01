package uz.abdulaziz.quronsanoq

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import uz.abdulaziz.quronsanoq.ui.components.appContainer
import uz.abdulaziz.quronsanoq.ui.duas.DuaCategoryScreen
import uz.abdulaziz.quronsanoq.ui.duas.DuaDetailScreen
import uz.abdulaziz.quronsanoq.ui.duas.DuasScreen
import uz.abdulaziz.quronsanoq.ui.hifz.HifzMapScreen
import uz.abdulaziz.quronsanoq.ui.hifz.HifzScreen
import uz.abdulaziz.quronsanoq.ui.hifz.QuizScreen
import uz.abdulaziz.quronsanoq.ui.home.HomeScreen
import uz.abdulaziz.quronsanoq.ui.kit.NavItem
import uz.abdulaziz.quronsanoq.ui.kit.SahifaBottomNav
import uz.abdulaziz.quronsanoq.ui.kit.SahifaDialog
import uz.abdulaziz.quronsanoq.ui.kit.SnackHost
import uz.abdulaziz.quronsanoq.ui.pages.PagesScreen
import uz.abdulaziz.quronsanoq.ui.practice.PracticeScreen
import uz.abdulaziz.quronsanoq.ui.practice.PracticeSetupScreen
import uz.abdulaziz.quronsanoq.ui.quran.QuranIndexScreen
import uz.abdulaziz.quronsanoq.ui.reader.ReaderScreen
import uz.abdulaziz.quronsanoq.ui.search.SearchScreen
import uz.abdulaziz.quronsanoq.ui.settings.SettingsScreen
import uz.abdulaziz.quronsanoq.ui.stats.StatsScreen
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa
import uz.abdulaziz.quronsanoq.ui.theme.SahifaTheme

/** Butun ilova uchun bitta xabar joyi (Saqlandi / Qaytarish). */
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as QuronApp).container
        setContent {
            val settings by container.settings.state.collectAsStateWithLifecycle()
            SahifaTheme(mode = settings.themeMode) {
                val p = Sahifa.colors
                LaunchedEffect(p.isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = if (p.isDark) {
                            SystemBarStyle.dark(p.cover.toArgb())
                        } else {
                            SystemBarStyle.light(p.paper.toArgb(), p.cover.toArgb())
                        }
                    )
                }
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as QuronApp).container.updater.checkIfDue()
    }
}

object Routes {
    const val HOME = "bugun"
    const val QURAN = "quran"
    const val HIFZ = "hifz"
    const val DUAS = "duolar"
    const val READER = "reader?page={page}&ayah={ayah}&hide={hide}"
    const val SEARCH = "search"
    const val HIFZ_MAP = "hifz/map"
    const val QUIZ = "hifz/quiz"
    const val DUA_CAT = "duolar/cat/{id}"
    const val DUA = "duolar/dua?cat={cat}&index={index}&id={id}"
    const val SANOQ = "sanoq?focus={focus}"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val SETUP = "practice/setup?start={start}"
    const val RUN = "practice/run/{start}/{count}/{reps}"

    fun reader(page: Int, ayah: Int = 0, hide: Boolean = false) = "reader?page=$page&ayah=$ayah&hide=$hide"
    fun duaCat(id: String) = "duolar/cat/$id"
    fun dua(cat: String, index: Int) = "duolar/dua?cat=$cat&index=$index&id="
    fun duaById(id: String) = "duolar/dua?cat=&index=0&id=$id"
    fun sanoq(focus: Int = 0) = "sanoq?focus=$focus"
    fun setup(start: Int) = "practice/setup?start=$start"
    fun run(start: Int, count: Int, reps: Int) = "practice/run/$start/$count/$reps"
}

private val TABS = listOf(
    NavItem(Routes.HOME, R.string.tab_home, R.drawable.ic_home, R.drawable.ic_home_on),
    NavItem(Routes.QURAN, R.string.tab_quran, R.drawable.ic_quran, R.drawable.ic_quran_on),
    NavItem(Routes.HIFZ, R.string.tab_hifz, R.drawable.ic_hifz, R.drawable.ic_hifz_on),
    NavItem(Routes.DUAS, R.string.tab_duas, R.drawable.ic_dua, R.drawable.ic_dua_on)
)

@Composable
private fun AppRoot() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tab = TABS.firstOrNull { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    // Klaviatura ochilganda pastki menyu yashiriladi (qidiruvda ko'proq qator ko'rinsin).
    val imeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0

    CompositionLocalProvider(LocalSnackbar provides snackbar) {
        Scaffold(
            containerColor = Sahifa.colors.paper,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackHost(snackbar) },
            bottomBar = {
                SahifaBottomNav(TABS, route, onSelect = { nav.navigateTab(it.route) }, visible = tab != null && !imeVisible)
            }
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize().background(Sahifa.colors.paper)
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        contentPadding = padding,
                        openReader = { page, ayah -> nav.navigate(Routes.reader(page, ayah)) },
                        openTab = { nav.navigateTab(it) },
                        openDuaCategory = { nav.navigate(Routes.duaCat(it)) },
                        openPractice = { nav.navigate(Routes.setup(it)) },
                        openSanoq = { nav.navigate(Routes.sanoq()) },
                        openStats = { nav.navigate(Routes.STATS) },
                        openSettings = { nav.navigate(Routes.SETTINGS) }
                    )
                }
                composable(Routes.QURAN) {
                    QuranIndexScreen(
                        contentPadding = padding,
                        openReader = { page, ayah -> nav.navigate(Routes.reader(page, ayah)) },
                        openSearch = { nav.navigate(Routes.SEARCH) }
                    )
                }
                composable(Routes.HIFZ) {
                    HifzScreen(
                        contentPadding = padding,
                        openReader = { page, hide -> nav.navigate(Routes.reader(page, 0, hide)) },
                        openMap = { nav.navigate(Routes.HIFZ_MAP) },
                        openQuiz = { nav.navigate(Routes.QUIZ) }
                    )
                }
                composable(Routes.DUAS) {
                    DuasScreen(
                        contentPadding = padding,
                        openCategory = { nav.navigate(Routes.duaCat(it)) },
                        openDua = { nav.navigate(Routes.duaById(it)) },
                        openReader = { page, ayah -> nav.navigate(Routes.reader(page, ayah)) }
                    )
                }
                composable(
                    Routes.READER,
                    arguments = listOf(
                        navArgument("page") { type = NavType.IntType; defaultValue = 0 },
                        navArgument("ayah") { type = NavType.IntType; defaultValue = 0 },
                        navArgument("hide") { type = NavType.BoolType; defaultValue = false }
                    )
                ) { e ->
                    ReaderScreen(
                        initialPage = e.intArg("page"),
                        initialAyah = e.intArg("ayah"),
                        startHidden = e.arguments?.getBoolean("hide") ?: false,
                        onBack = { nav.popBackStack() }
                    )
                }
                composable(Routes.SEARCH) {
                    SearchScreen(
                        onBack = { nav.popBackStack() },
                        openReader = { page, ayah -> nav.navigate(Routes.reader(page, ayah)) }
                    )
                }
                composable(Routes.HIFZ_MAP) {
                    HifzMapScreen(onBack = { nav.popBackStack() }, openReader = { nav.navigate(Routes.reader(it)) })
                }
                composable(Routes.QUIZ) {
                    QuizScreen(onBack = { nav.popBackStack() }, openMap = { nav.navigate(Routes.HIFZ_MAP) }, openReader = { p, a -> nav.navigate(Routes.reader(p, a)) })
                }
                composable(Routes.DUA_CAT, arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                    DuaCategoryScreen(
                        categoryId = e.arguments?.getString("id") ?: "",
                        onBack = { nav.popBackStack() },
                        openDua = { cat, index -> nav.navigate(Routes.dua(cat, index)) }
                    )
                }
                composable(
                    Routes.DUA,
                    arguments = listOf(
                        navArgument("cat") { type = NavType.StringType; defaultValue = "" },
                        navArgument("index") { type = NavType.IntType; defaultValue = 0 },
                        navArgument("id") { type = NavType.StringType; defaultValue = "" }
                    )
                ) { e ->
                    DuaDetailScreen(
                        categoryId = e.arguments?.getString("cat") ?: "",
                        startIndex = e.intArg("index"),
                        duaId = e.arguments?.getString("id") ?: "",
                        onBack = { nav.popBackStack() },
                        openReader = { page, ayah -> nav.navigate(Routes.reader(page, ayah)) }
                    )
                }
                composable(Routes.SANOQ, arguments = listOf(navArgument("focus") { type = NavType.IntType; defaultValue = 0 })) { e ->
                    PagesScreen(
                        focusPage = e.intArg("focus").takeIf { it > 0 },
                        onBack = { nav.popBackStack() },
                        openReader = { nav.navigate(Routes.reader(it)) }
                    )
                }
                composable(Routes.STATS) {
                    StatsScreen(onBack = { nav.popBackStack() }, openSanoq = { nav.navigate(Routes.sanoq(it)) })
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(onBack = { nav.popBackStack() })
                }
                composable(Routes.SETUP, arguments = listOf(navArgument("start") { type = NavType.IntType; defaultValue = 1 })) { e ->
                    PracticeSetupScreen(
                        initialStart = e.intArg("start").coerceAtLeast(1),
                        onBack = { nav.popBackStack() },
                        onStart = { start, count, reps ->
                            nav.navigate(Routes.run(start, count, reps)) { popUpTo(Routes.SETUP) { inclusive = true } }
                        }
                    )
                }
                composable(
                    Routes.RUN,
                    arguments = listOf(
                        navArgument("start") { type = NavType.IntType },
                        navArgument("count") { type = NavType.IntType },
                        navArgument("reps") { type = NavType.IntType }
                    )
                ) { e ->
                    PracticeScreen(
                        startPage = e.intArg("start").coerceAtLeast(1),
                        pageCount = e.intArg("count").coerceAtLeast(1),
                        reps = e.intArg("reps").coerceAtLeast(1),
                        onExit = { nav.popBackStack() }
                    )
                }
            }
        }
        WhatsNewDialog()
    }
}

private fun NavBackStackEntry.intArg(name: String): Int = arguments?.getInt(name) ?: 0

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Yangilanishdan keyin bir marta: "Nima yangi" (2-3 qator). */
@Composable
private fun WhatsNewDialog() {
    val container = appContainer()
    val current = BuildConfig.VERSION_CODE
    var show by rememberSaveable { mutableStateOf(false) }
    var notes by rememberSaveable { mutableStateOf("") }
    val defaults = stringArrayResource(R.array.whats_new_default)
    LaunchedEffect(Unit) {
        val seen = container.settings.lastSeenVersion
        if (seen == current) return@LaunchedEffect
        val hadData = seen > 0 || container.settings.current.lastBackupAt > 0L || container.repository.allSessions().isNotEmpty()
        container.settings.lastSeenVersion = current
        if (!hadData) return@LaunchedEffect
        notes = container.settings.pendingNotes.ifBlank { defaults.joinToString("\n") }
        container.settings.pendingNotes = ""
        show = true
    }
    if (show) {
        SahifaDialog(
            title = stringResource(R.string.whats_new_title, BuildConfig.VERSION_NAME),
            confirm = stringResource(R.string.action_ok),
            onConfirm = { show = false },
            onDismiss = { show = false }
        ) {
            Column {
                for (line in notes.lines().filter { it.isNotBlank() }) {
                    Text("•  $line", style = Sahifa.type.body, color = Sahifa.colors.ink, modifier = Modifier.padding(vertical = 3.dp))
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
