package com.anatomyforge.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anatomyforge.domain.BodySystem
import com.anatomyforge.domain.StudyEvent
import com.anatomyforge.domain.StudyOverview
import com.anatomyforge.domain.Structure

/** 首页按 Now in Android ForYou 的卡片流组织，统计数字全部来自本机学习流水。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenDetail: (String) -> Unit,
    onOpenQuiz: (String, String) -> Unit,
    onOpenAtlas: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenViewer: () -> Unit,
    onOpenReport: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle(StudyOverview())
    val recent by viewModel.recentViews.collectAsStateWithLifecycle(emptyList())
    val today = viewModel.todayStructure()

    Scaffold(topBar = { TopAppBar(title = { Text("今天 · 层见") }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("一层层看清楚人体，今天从哪儿开始都行", style = MaterialTheme.typography.bodyMedium)
            }
            item { StatGrid(overview) }
            item {
                TodayStructureCard(today, onOpenDetail = { onOpenDetail(today.fma) })
            }
            item {
                QuickActions(
                    onRandom = { onOpenQuiz("RANDOM", "") },
                    onWrongs = { onOpenQuiz("WRONGS", "") },
                    onAtlas = onOpenAtlas,
                    onSearch = onOpenSearch,
                    onViewer = onOpenViewer,
                    onReport = onOpenReport,
                )
            }
            item {
                Text("按系统练", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(viewModel.systems, key = { it.name }) { system ->
                        SystemChip(system, onClick = { onOpenQuiz("SYSTEM", system.zhCn) })
                    }
                }
            }
            item {
                Text("最近看过的", style = MaterialTheme.typography.titleMedium)
            }
            if (recent.isEmpty()) {
                item {
                    Text("点开一个结构，这里就会留下记录", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                items(recent, key = { it.fma }) { event ->
                    RecentRow(event, viewModel, onOpenDetail)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun StatGrid(overview: StudyOverview) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("今天答题", "${overview.todayAnswers} 道", Modifier.weight(1f))
            StatCard("连续学习", "${overview.streakDays} 天", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("收藏", "${overview.bookmarkCount} 个", Modifier.weight(1f))
            StatCard("待复习", "${overview.wrongCount} 题", Modifier.weight(1f))
        }
        Text("一共看过 ${overview.viewedCount} 个条目", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun TodayStructureCard(structure: Structure, onOpenDetail: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClickLabel = "打开", onClick = onOpenDetail),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("今天认识一个", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Text(structure.zhCn, style = MaterialTheme.typography.headlineSmall)
            Text(structure.en, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text(structure.function, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            Text("${structure.system} · 点开看详情", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun QuickActions(
    onRandom: () -> Unit,
    onWrongs: () -> Unit,
    onAtlas: () -> Unit,
    onSearch: () -> Unit,
    onViewer: () -> Unit,
    onReport: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRandom, Modifier.weight(1f)) { Text("随堂十题") }
            OutlinedButton(onClick = onWrongs, Modifier.weight(1f)) { Text("错题重练") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onAtlas, Modifier.weight(1f)) { Text("十二系统") }
            OutlinedButton(onClick = onSearch, Modifier.weight(1f)) { Text("搜结构") }
            OutlinedButton(onClick = onViewer, Modifier.weight(1f)) { Text("3D 人体") }
        }
        OutlinedButton(onClick = onReport, Modifier.fillMaxWidth()) { Text("看学习报告 · 三十天与十二系统") }
    }
}

@Composable
private fun SystemChip(system: BodySystem, onClick: () -> Unit) {
    Card(modifier = Modifier.clickable(onClickLabel = "打开", onClick = onClick)) {
        Text(system.zhCn, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
    }
}

@Composable
private fun RecentRow(event: StudyEvent, viewModel: HomeViewModel, onOpenDetail: (String) -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "打开") { onOpenDetail(event.fma) }) {
        Column(Modifier.padding(14.dp)) {
            Text(viewModel.nameOf(event.fma), style = MaterialTheme.typography.titleMedium)
            Text("${viewModel.systemOf(event.fma)} · ${viewModel.englishOf(event.fma)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
