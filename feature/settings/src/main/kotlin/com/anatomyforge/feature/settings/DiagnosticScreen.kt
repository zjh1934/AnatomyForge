package com.anatomyforge.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.LogExporter
import com.anatomyforge.logging.VaultConfig
import com.anatomyforge.logging.VaultPrefs
import com.anatomyforge.logging.VaultUploader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 三级页「我的 → 关于层见 → 上传诊断日志」。
 * 按 diagnostic-vault 的 RULES：独立说明页、不默认勾选、令牌加密落盘、
 * 只接收用户主动点击；没有定时器，没有后台上报，没有红点引导。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { VaultPrefs(context.applicationContext) }
    val uploader = remember { VaultUploader(context.applicationContext) }

    var acknowledged by rememberSaveable { mutableStateOf(prefs.acknowledged()) }
    var configured by rememberSaveable { mutableStateOf(prefs.isConfigured()) }
    var token by rememberSaveable { mutableStateOf(prefs.token().orEmpty()) }
    var note by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    var needToken by rememberSaveable { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf(prefs.pendingSession()) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val text = LogExporter(context.applicationContext).fullLog()
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(text.toByteArray(Charsets.UTF_8))
            }
        }
        message = "日志已导出到本机，可在电脑上放进私有仓"
        AppLog.event("LOG_EXPORT_OK", "OK", "n/a", "上传页", "")
    }

    fun doUpload() {
        if (busy) return
        val value = token.trim()
        if (value.isBlank()) {
            message = "先填令牌，或点「导出 .log 到本机」"
            return
        }
        busy = true
        message = "正在整理并上传…"
        needToken = false
        scope.launch {
            val check = uploader.verify(value)
            if (!check.ok) {
                message = check.message
                needToken = check.code == "auth"
            } else {
                // 校验通过才加密落盘；以后点上传不再填写。
                if (!configured || prefs.token() != value) {
                    prefs.saveToken(value)
                    configured = true
                }
                val result = uploader.upload(value, note.take(VaultConfig.NOTE_MAX_CHARS))
                message = if (result.ok && result.warn) {
                    result.message + "（仓库接近水位线，记得跑一次本机清理）"
                } else result.message
                needToken = result.code == "auth"
                pending = prefs.pendingSession()
                if (result.ok) note = ""
            }
            busy = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("上传诊断日志") },
                navigationIcon = { TextButton(onClick = onBack) { Text("返回") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!acknowledged) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("上传前先看一眼", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "只在你亲手点「上传」时，把最近 24 小时脱敏后的运行日志通过 HTTPS " +
                                "传到你自己的 GitHub 私有仓 diagnostic-vault。不自动采集，不后台上报，没有第三方。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "日志只记枚举、数值、档位与域名。收藏笔记、搜索词、说名字定位的输入、" +
                                "断面书签留言、用户目录路径和令牌一律不进日志，上传前再过一遍脱敏复验。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "数据传到 GitHub（境外）私有仓，30 天删除，72 小时内应要求即删。" +
                                "拒绝不影响任何功能，客户端没有删除权限。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = { prefs.markAcknowledged(); acknowledged = true },
                            Modifier.fillMaxWidth(),
                        ) { Text("我已知晓，上传") }
                    }
                }
                return@Column
            }

            // 隐私文案单列成一张卡，字面上跟 RULES 第 15 章一致。
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("诊断日志上传（可选功能）", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "脱敏后的运行日志经 HTTPS 传到 GitHub（境外）私有仓；30 天删除，" +
                            "72 小时内应要求即删。拒绝不影响任何功能。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            if (pending.isNotBlank()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("上次未传完，重试或丢弃", style = MaterialTheme.typography.titleSmall)
                        Text("会话 $pending 会接着补缺，不会新开目录", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { doUpload() }, Modifier.fillMaxWidth()) { Text("重试上传") }
                        TextButton(onClick = {
                            prefs.clearPendingSession()
                            prefs.setPendingDone("")
                            pending = ""
                            message = "已丢弃上次未传完的会话"
                        }) { Text("丢弃") }
                    }
                }
            }

            if (needToken) {
                TextButton(onClick = {
                    prefs.clearToken()
                    token = ""
                    configured = false
                    needToken = false
                    message = "本机保存的登录信息已失效，请重新填写一次"
                }) { Text("令牌已失效，点此重新输入") }
            }

            if (!configured) {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("GitHub 令牌（${VaultConfig.TOKEN_NAME}）") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "fine-grained PAT，只勾 diagnostic-vault，只给 Contents 读写，90 天轮换。" +
                        "令牌用系统 Keystore 加密后只存本机，校验通过才保存。",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text("令牌已存好，点上传不用再填", style = MaterialTheme.typography.bodySmall)
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(VaultConfig.NOTE_MAX_CHARS) },
                label = { Text("给这次上传留一句话（可选，120 字内）") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = { doUpload() },
                enabled = !busy && token.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (busy) "正在上传…" else "上传诊断日志") }

            OutlinedButton(
                onClick = {
                    val fmt = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("Asia/Shanghai")
                    }
                    exportLauncher.launch("层见-诊断日志-${fmt.format(Date())}.log")
                },
                Modifier.fillMaxWidth(),
            ) { Text("导出 .log 到本机") }

            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                "本机日志照常按天记录，只在你亲手点上传时才离开手机。" +
                    "入口在「我的 → 关于层见」，不进首页、不做红点。",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
