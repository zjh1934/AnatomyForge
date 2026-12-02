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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.anatomyforge.feature.atlas.AtlasScreen
import com.anatomyforge.feature.atlas.SystemScreen
import com.anatomyforge.feature.atlas.ViewerScreen
import com.anatomyforge.feature.detail.DetailScreen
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

@Serializable object AtlasRoute
@Serializable data class SystemRoute(val system: String)
@Serializable data class DetailRoute(val fma: String)
@Serializable object ViewerRoute
@Serializable object SearchRoute
@Serializable object QuizRoute
@Serializable object NotesRoute
@Serializable object SettingsRoute

/** 装好就能用：五个页签、十二系统、3D 查看器、练习、笔记、日志设置。 */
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

            MaterialTheme {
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
    ATLAS("图谱", Icons.Default.Home),
    VIEWER("3D", Icons.Default.Place),
    QUIZ("练习", Icons.Default.Edit),
    NOTES("收藏", Icons.Default.Star),
    SETTINGS("我的", Icons.Default.Settings),
}

@Composable
private fun AppScaffold(onExportLog: () -> Unit) {
    val navController = rememberNavController()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val tabs = Tab.entries.toList()

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = {
                            selected = index
                            navController.navigateToTab(index)
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = AtlasRoute,
            modifier = Modifier.padding(padding),
        ) {
            composable<AtlasRoute> {
                AtlasScreen(
                    onOpenSystem = { navController.navigate(SystemRoute(it)) },
                    onOpenSearch = { navController.navigate(SearchRoute) },
                    onOpenViewer = { navController.navigate(ViewerRoute) },
                )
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
                    onOpenViewer = { navController.navigate(ViewerRoute) },
                )
            }
            composable<ViewerRoute> { ViewerScreen() }
            composable<SearchRoute> {
                SearchScreen(onOpenDetail = { navController.navigate(DetailRoute(it)) })
            }
            composable<QuizRoute> {
                QuizScreen(onOpenDetail = { navController.navigate(DetailRoute(it)) })
            }
            composable<NotesRoute> {
                NotesScreen(onOpenDetail = { navController.navigate(DetailRoute(it)) })
            }
            composable<SettingsRoute> { SettingsScreen(onExportLog = onExportLog) }
        }
    }
}

private fun NavController.navigateToTab(index: Int) {
    val route = when (index) {
        0 -> AtlasRoute
        1 -> ViewerRoute
        2 -> QuizRoute
        3 -> NotesRoute
        else -> SettingsRoute
    }
    navigate(route) {
        popUpTo(AtlasRoute) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
