package com.anatomyforge.feature.atlas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anatomyforge.render.HumanAtlasWebView

/** 借用 ashemag/human-atlas 的在线查看器，装上就能转、能点、能切系统层。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen() {
    Scaffold(topBar = { TopAppBar(title = { Text("3D 人体") }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "点选结构看名称，左侧切换系统层，搜索框按 FMA 检索。模型与交互来自开源 human-atlas。",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
            HumanAtlasWebView(Modifier.fillMaxWidth().weight(1f))
        }
    }
}
