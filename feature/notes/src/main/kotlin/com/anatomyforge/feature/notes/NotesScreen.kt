package com.anatomyforge.feature.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anatomyforge.domain.Bookmark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    onOpenDetail: (String) -> Unit,
    onOpenAtlas: () -> Unit,
    viewModel: NotesViewModel = hiltViewModel(),
) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle(emptyList())

    Scaffold(topBar = { TopAppBar(title = { Text("收藏与笔记") }) }) { padding ->
        if (bookmarks.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("还没有收藏", style = MaterialTheme.typography.titleMedium)
                Text("去图谱里点开一个结构，右上角点星星就收进来了")
                Button(onClick = onOpenAtlas, modifier = Modifier.padding(top = 16.dp)) {
                    Text("逛逛图谱")
                }
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(bookmarks, key = { it.fma }) { item ->
                BookmarkRow(item, viewModel, onOpenDetail)
            }
        }
    }
}

@Composable
private fun BookmarkRow(
    item: Bookmark,
    viewModel: NotesViewModel,
    onOpenDetail: (String) -> Unit,
) {
    Card(Modifier.fillMaxWidth().clickable { onOpenDetail(item.fma) }) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(viewModel.title(item.fma), style = MaterialTheme.typography.titleMedium)
                    Text(viewModel.english(item.fma), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { viewModel.remove(item.fma) }) { Text("取消") }
            }
            if (item.note.isNotBlank()) {
                Text(item.note, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
