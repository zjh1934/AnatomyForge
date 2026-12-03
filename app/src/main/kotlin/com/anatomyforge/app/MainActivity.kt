package com.anatomyforge.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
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
import com.anatomyforge.feature.settings.SettingsScreen
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.LogScheduler
import com.anatomyforge.logging.MarkdownExporter
import com.anatomyforge.logging.TokenStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

/** 装好就能用：今天、图谱、3D、练习、收藏、我的，六个页签都是真页面；经络穴位从图谱进。 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = TokenStore(applicationContext)

        setContent {
            var showSetup by rememberSaveable { mutableStateOf(!store.isDecided()) }
            val exporter = MarkdownExporter(applicationContext)
            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/markdown"),
            ) { uri ->
                uri?.let {
                    contentResolver.openOutputStream(it)?.use { out ->
                        out.write(exporter.fullMarkdown().toByteArray(Charsets.UTF_8))
                    }
                    AppLog.i("完整日志已导出")
                }
            }
            val exportLog = {
                val day = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                exportLauncher.launch("层见-日志-$day.md")
            }

            AnatomyForgeTheme {
                if (showSetup) {
                    FirstRunScreen(
                        currentToken = store.read().orEmpty(),
                        onSave = { token ->
                            if (token.isNullOrBlank()) {
                                store.clear()
                                LogScheduler.disable(applicationContext)
                            } else {
                                store.save(token)
                                LogScheduler.enable(applicationContext)
                            }
                            showSetup = false
                        },
                        onSkip = {
                            store.markDecided()
                            showSetup = false
                        },
                    )
                } else {
                    AppScaffold(onExportLog = exportLog)
                }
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
    val goTab: (Int) -> Unit = { index ->
        selected = index
        navController.navigateToTab(index)
    }

    Scaffold(
        bottomBar = {
            // 3D 页模型转到低位时，页签与画布之间做软过渡，不留一条硬描边。
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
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
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.padding(padding),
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
            composable<SettingsRoute> { SettingsScreen(onExportLog = onExportLog) }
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
