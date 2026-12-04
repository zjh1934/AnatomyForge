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
    onOpenSection: (String) -> Unit,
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
                if (item.fma.startsWith("SEC:")) {
                    SectionBookmarkRow(item, onOpenSection, viewModel)
                } else if (item.fma.startsWith("FAV:")) {
                    FavoriteRow(item, viewModel)
                } else {
                    BookmarkRow(item, viewModel, onOpenDetail)
                }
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
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "打开") { onOpenDetail(item.fma) }) {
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

/** 剖面书签存的是那一层的轴、层位与相机，点一下原样送回 3D 页。 */
@Composable
private fun SectionBookmarkRow(
    item: Bookmark,
    onOpenSection: (String) -> Unit,
    viewModel: NotesViewModel,
) {
    val bits = item.note.split("|")
    val title = bits.getOrNull(1).orEmpty().ifEmpty { "断面" }
    val layer = bits.getOrNull(2).orEmpty()
    val t = bits.getOrNull(4).orEmpty()
    val words = bits.getOrNull(0).orEmpty()
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "打开") { onOpenSection(item.note) }) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("$title · $layer", style = MaterialTheme.typography.titleMedium)
                    Text("层位 $t · 点一下回到这一层", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { viewModel.remove(item.fma) }) { Text("取消") }
            }
            Text(words, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** 3D 五档存下来的收藏：标题就是当时写下的那句人话，能看、能删。 */
@Composable
private fun FavoriteRow(item: Bookmark, viewModel: NotesViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(item.note, style = MaterialTheme.typography.titleMedium)
            Text("3D 里存的", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { viewModel.remove(item.fma) }) { Text("取消收藏") }
        }
    }
}
