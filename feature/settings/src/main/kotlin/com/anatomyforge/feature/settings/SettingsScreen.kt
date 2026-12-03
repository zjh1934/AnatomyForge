package com.anatomyforge.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.LogScheduler
import com.anatomyforge.logging.TokenStore
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 文件选择器按 Android Developers 的 CreateDocument / OpenDocument 写法，Uri 一律走 contentResolver 流。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onExportLog: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { TokenStore(context.applicationContext) }
    var enabled by rememberSaveable { mutableStateOf(store.isEnabled()) }
    var token by rememberSaveable { mutableStateOf(store.read().orEmpty()) }
    var message by rememberSaveable { mutableStateOf("") }
    var backupMessage by rememberSaveable { mutableStateOf("") }
    // 官方 PackageInfo.versionName：版本跟安装包走，界面不再手抄一个数字。
    val versionLine = remember {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName.orEmpty()} · ${context.packageName}"
    }

    val exportBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val text = viewModel.exportText()
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            backupMessage = "备份存好了，换机时选这个文件就能恢复"
            AppLog.i("用户数据备份已导出")
        }
    }

    val importBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val text = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val count = viewModel.importText(text)
            backupMessage = if (count >= 0) {
                "带回来 $count 条记录，收藏、笔记、错题和学习记录都在"
            } else {
                "这个文件读不出来，换一份层见备份再试"
            }
            AppLog.i("用户数据备份导入结果 $count")
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("我的 · 设置") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("换机备份", style = MaterialTheme.typography.titleMedium)
            Text(
                "收藏、笔记、错题和学习记录打成一个文件，存到手机里或发给自己的新手机",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                    exportBackup.launch("层见-备份-$stamp.json")
                },
                Modifier.fillMaxWidth(),
            ) { Text("导出备份") }
            OutlinedButton(
                onClick = { importBackup.launch(arrayOf("application/json", "text/plain")) },
                Modifier.fillMaxWidth(),
            ) { Text("从备份恢复") }
            if (backupMessage.isNotBlank()) {
                Text(backupMessage, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(8.dp))
            Text("日志自动上传", style = MaterialTheme.typography.titleMedium)
            Text(
                if (enabled) "已开启：每 15 分钟把当天日志送进仓库 logs/app/，页面轨迹、上传失败原因与崩溃都记下来"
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
                    Text(versionLine, style = MaterialTheme.typography.bodySmall)
                    Text("96 个结构、124 个常用穴、十二系统、三档 3D、练习、笔记、学习报告与换机备份", style = MaterialTheme.typography.bodySmall)
                    Text("离线全量把 2234 个结构、十五系统、搜索与爆炸图装进安装包，界面已翻成中文；离线穴位把十四经连线与 124 穴贴在人体表面", style = MaterialTheme.typography.bodySmall)
                    Text("全量几何 BodyParts3D 4.0 © DBCLS，CC BY 4.0；查看器 human-atlas MIT；人体网格 CC0，穴位数据来自 acupoints3D", style = MaterialTheme.typography.bodySmall)
                    Text("0.9.0 起同一张证书，新版直接覆盖装；0.8.0 升级先卸一次，导出备份再恢复。完整署名随包放在 ATTRIBUTION.md", style = MaterialTheme.typography.bodySmall)
                    Text("本产品用于医学教育，不构成诊疗建议", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
