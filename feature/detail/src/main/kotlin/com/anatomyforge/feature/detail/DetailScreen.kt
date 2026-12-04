package com.anatomyforge.feature.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anatomyforge.domain.Structure
import androidx.compose.foundation.layout.heightIn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    fma: String,
    onBack: () -> Unit,
    onOpenViewer: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val structure = viewModel.structure(fma)
    val starred by viewModel.bookmarked(fma).collectAsStateWithLifecycle(false)
    val savedNote by viewModel.note(fma).collectAsStateWithLifecycle("")
    var draft by remember { mutableStateOf("") }

    LaunchedEffect(savedNote) { draft = savedNote }
    LaunchedEffect(fma) { viewModel.markViewed(fma) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(structure?.zhCn ?: "结构详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggle(fma) }) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = "收藏",
                            tint = if (starred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        )
                    }
                },
            )
        },
    ) { padding ->
        if (structure == null) {
            Text("没找到这个结构", modifier = Modifier.padding(padding).padding(20.dp))
            return@Scaffold
        }
        DetailBody(
            structure = structure,
            draft = draft,
            onDraftChange = { draft = it },
            onSaveNote = { viewModel.saveNote(fma, draft) },
            onOpenViewer = onOpenViewer,
            modifier = Modifier.fillMaxSize().padding(padding),
        )
    }
}

@Composable
private fun DetailBody(
    structure: Structure,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSaveNote: () -> Unit,
    onOpenViewer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val meridian = structure.system == "经络穴位"
        Text(structure.en, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabelChip(structure.system)
            LabelChip(structure.region)
            LabelChip(structure.fma)
        }
        InfoCard(if (meridian) "定位" else "功能", structure.function)
        InfoCard(if (meridian) "教学说明" else "临床联系", structure.clinical)
        Text(
            "内容用于医学教育，不构成诊疗建议",
            style = MaterialTheme.typography.bodySmall,
        )

        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            label = { Text("我的笔记") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
            maxLines = 5,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = onSaveNote) { Text("保存笔记") }
            if (meridian) {
                Text("按归经在图谱里查看", style = MaterialTheme.typography.bodySmall)
            } else {
                Button(onClick = onOpenViewer) { Text("在 3D 中看") }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun LabelChip(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Text(text, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
