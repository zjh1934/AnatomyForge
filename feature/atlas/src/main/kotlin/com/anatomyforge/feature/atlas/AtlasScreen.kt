package com.anatomyforge.feature.atlas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.anatomyforge.domain.BodySystem
import com.anatomyforge.domain.Structure

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtlasScreen(
    onOpenSystem: (String) -> Unit,
    onOpenMeridian: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenViewer: () -> Unit,
    viewModel: AtlasViewModel = hiltViewModel(),
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("图谱 · 十二系统") },
                actions = {
                    IconButton(onClick = onOpenViewer) {
                        Icon(Icons.Default.Place, contentDescription = "打开 3D 查看器")
                    }
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Default.Search, contentDescription = "搜索结构")
                    }
                },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(viewModel.systems, key = { it.name }) { system ->
                SystemCard(system, viewModel.countOf(system.zhCn), onClick = { onOpenSystem(system.zhCn) })
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                MeridianEntryCard(viewModel.meridianCount(), onClick = onOpenMeridian)
            }
        }
    }
}

@Composable
private fun SystemCard(system: BodySystem, count: Int, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "打开", onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(system.zhCn, style = MaterialTheme.typography.titleMedium)
            Text(system.en, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$count 个结构", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MeridianEntryCard(count: Int, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "打开", onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("经络穴位", style = MaterialTheme.typography.titleMedium)
            Text("十四经 · $count 个常用穴", style = MaterialTheme.typography.bodyMedium)
            Text("按经脉分组，搜穴名、国际代码或部位都能找到", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemScreen(
    system: String,
    onOpenDetail: (String) -> Unit,
    viewModel: AtlasViewModel = hiltViewModel(),
) {
    val structures = viewModel.structuresOf(system)
    Scaffold(topBar = { TopAppBar(title = { Text(system) }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(structures, key = { it.fma }) { structure -> StructureRow(structure, onOpenDetail) }
        }
    }
}

@Composable
private fun StructureRow(structure: Structure, onOpenDetail: (String) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "打开") { onOpenDetail(structure.fma) }) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(structure.zhCn, style = MaterialTheme.typography.titleMedium)
                Text(structure.region, style = MaterialTheme.typography.labelSmall)
            }
            Text(structure.en, style = MaterialTheme.typography.bodySmall)
            Text(
                structure.function,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
            )
        }
    }
}
