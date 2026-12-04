package com.anatomyforge.feature.settings

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.LogExporter
import com.anatomyforge.logging.PhotoEncoder
import com.anatomyforge.logging.ShotItem
import com.anatomyforge.logging.UploadOutcome
import com.anatomyforge.logging.VaultConfig
import com.anatomyforge.logging.VaultPrefs
import com.anatomyforge.logging.VaultUploader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/** 一排附图：压好的 JPEG 落在 cacheDir，状态只存可保存的短字段。 */
private data class PhotoRow(
    val id: String,
    val caption: String = "",
    val ready: Boolean = false,
    val error: String = "",
    val bytes: Int = 0,
)

private fun rowsToJson(rows: List<PhotoRow>): String = JSONArray().apply {
    rows.forEach { r ->
        put(JSONObject().apply {
            put("id", r.id)
            put("caption", r.caption)
            put("ready", r.ready)
            put("error", r.error)
            put("bytes", r.bytes)
        })
    }
}.toString()

private fun jsonToRows(text: String): List<PhotoRow> = runCatching {
    val arr = JSONArray(if (text.isBlank()) "[]" else text)
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        PhotoRow(
            id = o.optString("id"),
            caption = o.optString("caption"),
            ready = o.optBoolean("ready"),
            error = o.optString("error"),
            bytes = o.optInt("bytes"),
        )
    }
}.getOrDefault(emptyList())

@Composable
private fun PhotoThumb(id: String, ready: Boolean, error: String, index: Int, fileOf: (String) -> File) {
    val preview: ImageBitmap? = remember(id, ready) {
        if (!ready) null else {
            runCatching {
                BitmapFactory.decodeFile(fileOf(id).absolutePath)?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(Modifier.size(64.dp)) {
        if (preview != null) {
            Image(
                bitmap = preview,
                contentDescription = "第 ${index + 1} 张附图",
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Card(Modifier.size(64.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (error.isBlank()) "…" else "!",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
        Text(
            "${index + 1}",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.TopStart).padding(3.dp),
        )
    }
}

/**
 * 三级页「我的 → 关于层见 → 上传诊断日志」。
 *
 * 选图用系统 Photo Picker，不传张数上限；相册一关，列表里先同帧长出 N 个占位灰块，
 * 每张编完原地换成缩略图，失败的那排原地留红字，不悄悄丢图。
 * 一排一张图：左边缩略图带序号，右边输入框写这张图要说的话，右下角小 × 去掉；
 * 加一张就往下续一排。注释随各自的图进 _session.json。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val prefs = remember { VaultPrefs(context.applicationContext) }
    val uploader = remember { VaultUploader(context.applicationContext) }
    val shotDir = remember { File(context.applicationContext.cacheDir, "diag_shots").apply { mkdirs() } }

    var acknowledged by rememberSaveable { mutableStateOf(prefs.acknowledged()) }
    var configured by rememberSaveable { mutableStateOf(prefs.isConfigured()) }
    var token by rememberSaveable { mutableStateOf(prefs.token().orEmpty()) }
    var note by rememberSaveable { mutableStateOf("") }
    var rowsJson by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    var processing by rememberSaveable { mutableStateOf("") }
    var needToken by rememberSaveable { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf(prefs.pendingSession()) }
    var consent by rememberSaveable { mutableStateOf(false) }
    var receipt by remember { mutableStateOf<UploadOutcome?>(null) }

    val rows = jsonToRows(rowsJson)
    fun setRows(next: List<PhotoRow>) { rowsJson = rowsToJson(next) }
    fun patchRow(id: String, change: (PhotoRow) -> PhotoRow) {
        setRows(jsonToRows(rowsJson).map { if (it.id == id) change(it) else it })
    }
    fun shotFile(id: String) = File(shotDir, "$id.jpg")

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

    // App 不拦张数：用官方默认构造，maxItems 由 getMaxItems() 取系统上限
    // MediaStore.getPickImagesMaxLimit()；自己塞一个超大数会触发 createIntent 里的
    // require(maxItems <= getPickImagesMaxLimit()) 直接抛 IllegalArgumentException 闪退。
    // 旧机型回退 ACTION_OPEN_DOCUMENT 时本来就不限制张数。机主选哪张才读哪张，不申请全量相册权限。
    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isEmpty()) {
            message = "相册已取消，列表里的图都还在"
            return@rememberLauncherForActivityResult
        }
        val fresh = uris.map { PhotoRow(id = UUID.randomUUID().toString().replace("-", "")) }
        setRows(jsonToRows(rowsJson) + fresh)
        processing = "正在处理 0/${fresh.size} 张…"
        message = "已选 ${fresh.size} 张，正在一张张放进列表"
        scope.launch {
            fresh.forEachIndexed { index, row ->
                val result = withContext(Dispatchers.IO) {
                    PhotoEncoder.encode(context.applicationContext, uris[index]).map { photo ->
                        shotFile(row.id).writeBytes(photo.bytes)
                        photo.bytes.size
                    }
                }
                result.fold(
                    onSuccess = { size ->
                        patchRow(row.id) { it.copy(ready = true, error = "", bytes = size) }
                    },
                    onFailure = { e ->
                        patchRow(row.id) {
                            it.copy(error = e.message?.take(30).orEmpty().ifBlank { "这张读不出来" })
                        }
                    },
                )
                processing = "正在处理 ${index + 1}/${fresh.size} 张…"
            }
            processing = ""
            val done = jsonToRows(rowsJson).count { it.ready }
            message = "放好了 $done 张，每张右边都能写一句话"
        }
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
        receipt = null
        val ready = jsonToRows(rowsJson).filter { it.ready }
        val consentSnapshot = consent
        scope.launch {
            val check = uploader.verify(value)
            if (!check.ok) {
                message = check.message
                needToken = check.code == "auth"
            } else {
                if (!configured || prefs.token() != value) {
                    prefs.saveToken(value)
                    configured = true
                }
                val items = withContext(Dispatchers.IO) {
                    ready.mapNotNull { row ->
                        runCatching { ShotItem(shotFile(row.id).readBytes(), row.caption) }.getOrNull()
                    }
                }
                val result = uploader.upload(
                    value, note.take(VaultConfig.NOTE_MAX_CHARS), items, consentSnapshot,
                )
                message = if (result.ok && result.warn) {
                    result.message + "（仓库接近水位线，记得跑一次本机清理）"
                } else result.message
                needToken = result.code == "auth"
                pending = prefs.pendingSession()
                if (result.ok) {
                    receipt = result
                    note = ""
                    val keep = if (result.remainingCount > 0) {
                        ready.takeLast(result.remainingCount)
                    } else emptyList()
                    val keepIds = keep.map { it.id }.toSet()
                    jsonToRows(rowsJson).forEach { row ->
                        if (row.id !in keepIds) shotFile(row.id).delete()
                    }
                    setRows(keep)
                }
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
                            "只在你亲手点「上传」时，把最近 24 小时脱敏后的运行日志、你写的一句话，" +
                                "以及你从相册选中的附图，一起通过 HTTPS 传到你自己的 GitHub 私有仓 diagnostic-vault。" +
                                "不自动采集，不后台上报，没有第三方。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "日志只记枚举、数值、档位与域名。收藏笔记、搜索词、说名字定位的输入、" +
                                "断面书签留言、用户目录路径和令牌一律不进日志，上传前再过一遍脱敏复验。" +
                                "附图在手机端重编码，EXIF/GPS 与设备信息随编码丢掉；画面内容由你在选图时自己把关。" +
                                "每张图右边都能写一句要说的话。",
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

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("诊断日志上传（可选功能）", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "脱敏后的运行日志与主动选中的附图（手机端重编码丢弃 EXIF/GPS）经 HTTPS 传到 " +
                            "GitHub（境外）私有仓；30 天删除，72 小时内应要求即删。拒绝不影响任何功能。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // 反馈卡紧贴列表上方，选完图第一眼就能看见。
            if (message.isNotBlank() || processing.isNotBlank()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        if (processing.isNotBlank()) {
                            Text(processing, style = MaterialTheme.typography.titleSmall)
                        }
                        if (message.isNotBlank()) {
                            Text(message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            receipt?.let { r ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("上传完成", style = MaterialTheme.typography.titleMedium)
                        Text("会话 ${r.sessionId} · ${r.uploadedAt}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${r.fileCount} 个文件 · 含 ${r.imageCount} 张附图 · ${r.totalBytes / 1024} KB",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text("仓内目录", style = MaterialTheme.typography.titleSmall)
                        Text(r.repoPath, style = MaterialTheme.typography.bodySmall)
                        r.fileNames.forEachIndexed { i, name ->
                            Text("· $name", style = MaterialTheme.typography.bodySmall)
                            val caption = r.captions.getOrNull(i).orEmpty()
                            if (caption.isNotBlank()) {
                                Text("   这张要说：$caption", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(r.repoPath)) }) {
                                Text("复制目录")
                            }
                            TextButton(onClick = { receipt = null }) { Text("收起回执") }
                        }
                    }
                }
            }

            if (pending.isNotBlank()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("上次没传完", style = MaterialTheme.typography.titleSmall)
                        Text("会话 $pending 没走完，再点一次是全新的手动上传", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { doUpload() }, Modifier.fillMaxWidth()) { Text("再传一次") }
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

            // 一排一张图：左缩略图，右注释输入框，加一张续下一排。
            Text("附图", style = MaterialTheme.typography.titleSmall)
            val readyCount = rows.count { it.ready }
            val totalKb = rows.sumOf { it.bytes } / 1024
            Text(
                "已加 ${rows.size} 张 · 放好 $readyCount 张 · 合计 $totalKb KB" +
                    if (rows.size > readyCount) " · 还有 ${rows.size - readyCount} 张在处理" else "",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "从相册选，选哪张才读哪张；手机端重编码成长边 1080 的 JPEG，EXIF/GPS 全丢掉。" +
                    "不限制张数，一次装不下的留在列表里，再点一次接着传。不选图照样能传文字日志。",
                style = MaterialTheme.typography.bodySmall,
            )

            rows.forEachIndexed { index, row ->
                key(row.id) {
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        PhotoThumb(row.id, row.ready, row.error, index) { id -> shotFile(id) }
                        Column(Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = row.caption,
                                onValueChange = { v ->
                                    patchRow(row.id) {
                                        it.copy(caption = v.take(VaultConfig.SHOT_CAPTION_MAX_CHARS))
                                    }
                                },
                                label = { Text("这张图想说什么（可不写）") },
                                placeholder = { Text("比如：这一层剖面看不清") },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (row.error.isNotBlank()) {
                                Text(
                                    "这张读不出来：${row.error}，可去掉换一张，文字日志照传",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else if (row.ready) {
                                Text("已放好 · ${row.bytes / 1024} KB", style = MaterialTheme.typography.bodySmall)
                            } else {
                                Text("正在放进列表…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        TextButton(onClick = {
                            shotFile(row.id).delete()
                            setRows(jsonToRows(rowsJson).filter { it.id != row.id })
                            message = "去掉了第 ${index + 1} 张"
                        }) { Text("×") }
                    }
                }
                }
            }

            if (rows.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = consent, onCheckedChange = { consent = it })
                    Text(
                        "我确认这些图里没有密钥、手机号、内网路径（不勾也照传，仓里如实记）",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    // 系统选择器万一拉不起来，也不让整页崩掉，给一句人话。
                    val opened = runCatching {
                        pickLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }.isSuccess
                    message = if (opened) "正在打开相册…" else "这台手机没打开相册，可点「导出 .log 到本机」自己传"
                    AppLog.event("LOG_PICK_OPEN", if (opened) "OK" else "FAIL", "n/a", "上传页", "")
                },
                Modifier.fillMaxWidth(),
            ) { Text("＋ 从相册选附图") }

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

            Text(
                "本机日志照常按天记录，只在你亲手点上传时才离开手机。" +
                    "入口在「我的 → 关于层见」，不进首页、不做红点。",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
