package com.anatomyforge.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.anatomyforge.feature.atlas.AtlasScreen
import com.anatomyforge.feature.atlas.MeridianScreen
import com.anatomyforge.feature.atlas.SystemScreen
import com.anatomyforge.feature.atlas.ViewerScreen
import com.anatomyforge.feature.detail.DetailScreen
import com.anatomyforge.feature.home.HomeScreen
import com.anatomyforge.feature.home.ReportScreen
import com.anatomyforge.feature.notes.NotesScreen
import com.anatomyforge.feature.quiz.QuizScreen
import com.anatomyforge.feature.search.SearchScreen
import com.anatomyforge.feature.settings.DiagnosticScreen
import com.anatomyforge.feature.settings.SettingsScreen
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.LogExporter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Serializable object HomeRoute
@Serializable object ReportRoute
@Serializable object AtlasRoute
@Serializable object MeridianRoute
@Serializable data class SystemRoute(val system: String)
@Serializable data class DetailRoute(val fma: String)
@Serializable data class ViewerRoute(val sectionBookmark: String = "")
@Serializable object SearchRoute
@Serializable data class QuizRoute(val mode: String, val system: String)
@Serializable object NotesRoute
@Serializable object SettingsRoute
@Serializable object DiagnosticRoute

/** 装好就能用：今天、图谱、3D、练习、收藏、我的，六个页签都是真页面；经络穴位从图谱进。 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val exporter = LogExporter(applicationContext)
            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/plain"),
            ) { uri ->
                uri ?: return@rememberLauncherForActivityResult
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(exporter.fullLog().toByteArray(Charsets.UTF_8))
                }
                AppLog.event("LOG_EXPORT_OK", "OK", "n/a", "我的", "")
            }
            val exportLog = {
                val fmt = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Shanghai")
                }
                exportLauncher.launch("层见-诊断日志-${fmt.format(Date())}.log")
            }

            AnatomyForgeTheme {
                AppScaffold(onExportLog = exportLog)
            }
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("今天", Icons.Default.Home),
    ATLAS("图谱", Icons.Default.Search),
    VIEWER("3D", Icons.Default.Place),
    QUIZ("练习", Icons.Default.Edit),
    NOTES("收藏", Icons.Default.Star),
    SETTINGS("我的", Icons.Default.Settings),
}

@Composable
private fun AppScaffold(onExportLog: () -> Unit) {
    val navController = rememberNavController()

    // 官方 NavController 的集中监听：一处记下全部页面的进入轨迹，日志只写路由名。
    DisposableEffect(navController) {
        var previous = "启动"
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            val name = destination.route
                ?.substringAfterLast('.')
                ?.substringBefore('?')
                ?.substringBefore('/')
                ?: "未知页面"
            AppLog.i("进入页面 · $name · 来自 $previous")
            AppLog.lastPage = name
            previous = name
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    var selected by rememberSaveable { mutableIntStateOf(0) }
    val tabs = Tab.entries.toList()
    // 3D 页是画布优先；路由命中 ViewerRoute 时让 WebView 一直铺到状态栏与底栏背后。
    val backEntry by navController.currentBackStackEntryAsState()
    val fullBleed = backEntry?.destination?.route
        ?.substringAfterLast('.')
        ?.substringBefore('?')
        ?.substringBefore('/') == "ViewerRoute"
    val goTab: (Int) -> Unit = { index ->
        selected = index
        navController.navigateToTab(index)
    }

    // 同一套六页签：普通页面走 Scaffold 的平台栏，3D 页把栏浮在画布上。
    val navBar: @Composable () -> Unit = {
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            tabs.forEachIndexed { index, tab ->
                NavigationBarItem(
                    selected = selected == index,
                    onClick = { goTab(index) },
                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                    label = { Text(tab.label) },
                )
            }
        }
    }

    Scaffold(
        contentWindowInsets = if (fullBleed) WindowInsets(0, 0, 0, 0)
        else WindowInsets.safeDrawing,
        bottomBar = { if (!fullBleed) navBar() },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = if (fullBleed) Modifier else Modifier.padding(padding),
            ) {
            composable<HomeRoute> {
                HomeScreen(
                    onOpenDetail = { navController.navigate(DetailRoute(it)) },
                    onOpenQuiz = { mode, system ->
                        selected = 3
                        navController.navigate(QuizRoute(mode, system)) {
                            popUpTo(HomeRoute) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenAtlas = { goTab(1) },
                    onOpenSearch = { navController.navigate(SearchRoute) },
                    onOpenViewer = { goTab(2) },
                    onOpenReport = { navController.navigate(ReportRoute) },
                )
            }
            composable<ReportRoute> {
                ReportScreen(onBack = { navController.popBackStack() })
            }
            composable<AtlasRoute> {
                AtlasScreen(
                    onOpenSystem = { navController.navigate(SystemRoute(it)) },
                    onOpenMeridian = { navController.navigate(MeridianRoute) },
                    onOpenSearch = { navController.navigate(SearchRoute) },
                    onOpenViewer = { navController.navigate(ViewerRoute()) },
                )
            }
            composable<MeridianRoute> {
                MeridianScreen(onOpenDetail = { navController.navigate(DetailRoute(it)) })
            }
            composable<SystemRoute> { entry ->
                SystemScreen(
                    system = entry.toRoute<SystemRoute>().system,
                    onOpenDetail = { navController.navigate(DetailRoute(it)) },
                )
            }
            composable<DetailRoute> { entry ->
                DetailScreen(
                    fma = entry.toRoute<DetailRoute>().fma,
                    onBack = { navController.popBackStack() },
                    onOpenViewer = { navController.navigate(ViewerRoute()) },
                )
            }
            composable<ViewerRoute> { entry ->
                ViewerScreen(sectionBookmark = entry.toRoute<ViewerRoute>().sectionBookmark)
            }
            composable<SearchRoute> {
                SearchScreen(onOpenDetail = { navController.navigate(DetailRoute(it)) })
            }
            composable<QuizRoute> { entry ->
                val route = entry.toRoute<QuizRoute>()
                var mode by rememberSaveable { mutableStateOf(route.mode) }
                var system by rememberSaveable { mutableStateOf(route.system) }
                QuizScreen(
                    initialMode = mode,
                    initialSystem = system,
                    onModeChange = { m, s -> mode = m; system = s },
                    onOpenDetail = { navController.navigate(DetailRoute(it)) },
                )
            }
            composable<NotesRoute> {
                NotesScreen(
                    onOpenDetail = { navController.navigate(DetailRoute(it)) },
                    onOpenAtlas = { goTab(1) },
                    onOpenSection = { payload ->
                        selected = 2
                        navController.navigate(ViewerRoute(sectionBookmark = payload))
                    },
                )
            }
            composable<SettingsRoute> {
                SettingsScreen(
                    onExportLog = onExportLog,
                    onOpenDiagnostic = { navController.navigate(DiagnosticRoute) },
                )
            }
            composable<DiagnosticRoute> {
                DiagnosticScreen(onBack = { navController.popBackStack() })
            }
            }
            if (fullBleed) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    navBar()
                }
            }
        }
    }
}

private fun NavController.navigateToTab(index: Int) {
    when (index) {
        0 -> navigate(HomeRoute) {
            popUpTo(HomeRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        1 -> navigate(AtlasRoute) {
            popUpTo(HomeRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        2 -> navigate(ViewerRoute()) {
            popUpTo(HomeRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        3 -> navigate(QuizRoute("RANDOM", "")) {
            popUpTo(HomeRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        4 -> navigate(NotesRoute) {
            popUpTo(HomeRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        else -> navigate(SettingsRoute) {
            popUpTo(HomeRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}
