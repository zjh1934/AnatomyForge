package com.anatomyforge.feature.home

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anatomyforge.domain.DayCount
import com.anatomyforge.domain.StudyReport
import com.anatomyforge.domain.SystemCount
import androidx.compose.foundation.layout.heightIn

/** 热力格子按 GitHub 贡献图的思路自己用 Canvas 画，统计数字全部来自本机学习流水。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    onBack: () -> Unit,
    viewModel: ReportViewModel = hiltViewModel(),
) {
    val report by viewModel.report.collectAsStateWithLifecycle(StudyReport())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("学习报告") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { TotalCards(report) }
            item {
                Text("最近 30 天", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                HeatGrid(report.days, viewModel)
                Spacer(Modifier.height(6.dp))
                Text(
                    "颜色越深，那天看的结构和答的题越多",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            item { Text("十二系统看了多少", style = MaterialTheme.typography.titleMedium) }
            items(report.bySystem.size) { index ->
                SystemRow(report.bySystem[index])
            }
            item {
                Text(
                    when {
                        report.streakDays >= 7 -> "连着学了 ${report.streakDays} 天，这个节奏挺稳的"
                        report.streakDays >= 1 -> "已经连着学了 ${report.streakDays} 天，今天再来一次就接上了"
                        else -> "答满十题、点开几个结构，报告就热起来了"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun TotalCards(report: StudyReport) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TotalCard("看过结构", "${report.totalViews} 个", Modifier.weight(1f))
        TotalCard("累计答题", "${report.totalAnswers} 道", Modifier.weight(1f))
        TotalCard("连续学习", "${report.streakDays} 天", Modifier.weight(1f))
    }
}

@Composable
private fun TotalCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun HeatGrid(days: List<DayCount>, viewModel: ReportViewModel) {
    val primary = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val corner = 4.dp
    val gap = 6.dp

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Canvas(modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp)) {
                val cols = 10
                val gapPx = gap.toPx()
                val cell = (size.width - gapPx * (cols - 1)) / cols
                val radius = CornerRadius(corner.toPx())
                days.forEachIndexed { index, day ->
                    val col = index % cols
                    val row = index / cols
                    val count = day.views + day.answers
                    val color = when {
                        count == 0 -> empty
                        count <= 2 -> primary.copy(alpha = 0.35f)
                        count <= 5 -> primary.copy(alpha = 0.65f)
                        else -> primary
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(col * (cell + gapPx), row * (cell + gapPx)),
                        size = Size(cell, cell),
                        cornerRadius = radius,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(days.firstOrNull()?.let { viewModel.label(it.day) }.orEmpty(), style = MaterialTheme.typography.labelSmall)
                Text("今天", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SystemRow(item: SystemCount) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(item.system, style = MaterialTheme.typography.bodyMedium)
                Text("${item.viewed} / ${item.total}", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { if (item.total == 0) 0f else item.viewed.toFloat() / item.total },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
