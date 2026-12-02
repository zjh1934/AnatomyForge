package com.anatomyforge.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.LogScheduler
import com.anatomyforge.logging.TokenStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onExportLog: () -> Unit) {
    val context = LocalContext.current
    val store = remember { TokenStore(context.applicationContext) }
    var enabled by rememberSaveable { mutableStateOf(store.isEnabled()) }
    var token by rememberSaveable { mutableStateOf(store.read().orEmpty()) }
    var message by rememberSaveable { mutableStateOf("") }

    Scaffold(topBar = { TopAppBar(title = { Text("我的 · 设置") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("日志自动上传", style = MaterialTheme.typography.titleMedium)
            Text(
                if (enabled) "已开启：每 15 分钟把当天日志送进仓库 logs/，随时能翻看查问题"
                else "本机照常记日志，填令牌后开始自动上传",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("GitHub 令牌") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (token.isBlank()) {
                        store.clear()
                        LogScheduler.disable(context.applicationContext)
                        enabled = false
                        message = "自动上传已关闭，日志继续记在本机"
                    } else {
                        store.save(token)
                        LogScheduler.enable(context.applicationContext)
                        enabled = true
                        message = "已开启，下一轮开始上传"
                    }
                    AppLog.i(message)
                },
                Modifier.fillMaxWidth(),
            ) { Text(if (token.isBlank()) "关闭上传" else "保存并开启上传") }

            if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)

            OutlinedButton(onClick = onExportLog, Modifier.fillMaxWidth()) {
                Text("导出完整日志（Markdown）")
            }
            TextButton(onClick = {
                store.clear()
                LogScheduler.disable(context.applicationContext)
                token = ""
                enabled = false
                message = "已清除本机令牌"
            }) { Text("清除已保存的令牌") }

            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("关于层见", style = MaterialTheme.typography.titleSmall)
                    Text("0.2.0 · com.anatomyforge.app", style = MaterialTheme.typography.bodySmall)
                    Text("96 个结构的中英词表、十二系统、3D 查看器、练习与笔记", style = MaterialTheme.typography.bodySmall)
                    Text("3D 查看器来自开源 human-atlas，模型数据 BodyParts3D 4.0，署名见仓库 ATTRIBUTION.md", style = MaterialTheme.typography.bodySmall)
                    Text("本产品用于医学教育，不构成诊疗建议", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
