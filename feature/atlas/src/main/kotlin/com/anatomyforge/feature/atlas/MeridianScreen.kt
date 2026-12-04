package com.anatomyforge.feature.atlas

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.anatomyforge.domain.Structure

/** 分组列表按 Android Developers 的 stickyHeader 写法，经脉名滚到顶上会停住。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MeridianScreen(
    onOpenDetail: (String) -> Unit,
    viewModel: MeridianViewModel = hiltViewModel(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    val groups = viewModel.groups(query)

    Scaffold(topBar = { TopAppBar(title = { Text("经络穴位 · 十四经") }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("搜穴名、国际代码或经脉名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            Text(
                "${viewModel.total} 个常用穴，按 WHO 标准十四经分组；点开看归经与定位，也能收藏写笔记",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (groups.isEmpty()) {
                Text(
                    if (query.isBlank()) "词表正在加载" else "换个穴名或代码再找找",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    groups.forEach { (meridian, points) ->
                        stickyHeader(key = "head:$meridian") {
                            Text(
                                "$meridian · ${points.size} 穴",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background)
                                    .padding(vertical = 8.dp),
                            )
                        }
                        items(points, key = { it.fma }) { point ->
                            PointRow(point, onOpenDetail)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PointRow(point: Structure, onOpenDetail: (String) -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "打开穴位") { onOpenDetail(point.fma) }) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(point.zhCn, style = MaterialTheme.typography.titleMedium)
                Text(point.en.substringBefore(" "), style = MaterialTheme.typography.labelMedium)
            }
            Text(point.en, style = MaterialTheme.typography.bodySmall)
            Text(point.function, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}
