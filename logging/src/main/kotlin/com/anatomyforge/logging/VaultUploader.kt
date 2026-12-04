package com.anatomyforge.logging

import android.content.Context
import android.provider.Settings
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private class UploadHttpException(val status: Int) : Exception("HTTP $status")

/** 一张附图：压好的 JPEG 字节，加上机主在它右边输入框里写的那句话。 */
data class ShotItem(
    val bytes: ByteArray,
    val caption: String = "",
)

data class UploadOutcome(
    val ok: Boolean,
    val message: String,
    val code: String = "",
    val sessionId: String = "",
    val repoPath: String = "",
    val uploadedAt: String = "",
    val fileNames: List<String> = emptyList(),
    val captions: List<String> = emptyList(),
    val fileCount: Int = 0,
    val imageCount: Int = 0,
    val totalBytes: Long = 0,
    val remainingCount: Int = 0,
    val warn: Boolean = false,
)

/**
 * 只在用户亲手点「上传诊断日志」时工作：读本机日志 → 五步脱敏 → 附图重编码 →
 * 按 RULES v1.2 建一次会话目录 → Contents API 逐文件 PUT，最后传 _session.json
 * → 成功后覆盖 manifest、quota 自己那一行与 README 最近上传行，并给出一份完整回执。
 * 附图不设张数：一次装不下的留在列表里，再点一次接着传。
 * 没有定时器、没有后台上报、没有删除权限。
 */
class VaultUploader(context: Context) {

    private val app = context.applicationContext
    private val prefs = VaultPrefs(app)
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val contentsBase =
        "https://api.github.com/repos/${VaultConfig.REPO_OWNER}/${VaultConfig.REPO_NAME}/contents"
    private val repoUrl =
        "https://api.github.com/repos/${VaultConfig.REPO_OWNER}/${VaultConfig.REPO_NAME}"

    private data class SessionFile(
        val name: String,
        val bytes: ByteArray,
        val role: String? = null,
        val mime: String = "text/plain",
        val exifStripped: Boolean = false,
        val caption: String? = null,
    ) {
        val sha12: String get() = Sanitizer.sha12Bytes(bytes)
    }

    /** 首次填写令牌时先校验仓库可访问，通过后才加密落盘。 */
    suspend fun verify(token: String): UploadOutcome = withContext(Dispatchers.IO) {
        try {
            call(token, repoUrl, "GET", null)
            UploadOutcome(true, "校验通过")
        } catch (e: Exception) {
            mapFailure(e, prefs.isConfigured())
        }
    }

    suspend fun upload(
        token: String,
        note: String = "",
        shots: List<ShotItem> = emptyList(),
        attachmentConsent: Boolean = false,
    ): UploadOutcome = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!prefs.canUpload(now)) {
            return@withContext UploadOutcome(false, "上传太频繁，稍等几分钟再试", "rate")
        }

        val verified = verify(token)
        if (!verified.ok) return@withContext verified

        val quota = readQuota(token)
        val used = quota.first
        val repoBytes = quota.second
        prefs.setUsedBytes(used)
        prefs.setRepoBytes(repoBytes)
        if (used >= VaultConfig.APP_QUOTA_BYTES) {
            return@withContext UploadOutcome(false, "这个软件的日志配额用满了，先跑一次本机清理", "quota_over")
        }
        if (repoBytes >= VaultConfig.REPO_FREEZE_BYTES) {
            return@withContext UploadOutcome(false, "仓库已冻结写入，先跑一次本机清理", "freeze")
        }
        val warn = repoBytes >= VaultConfig.REPO_WARN_BYTES ||
            used >= (VaultConfig.APP_QUOTA_BYTES * 0.9).toLong()

        val main = Sanitizer.run(LogExporter(app).fullLog())
        if (!main.ok) {
            AppLog.event("LOG_UPLOAD_FAIL", "sanitize", "n/a", "上传页", "lines=${main.droppedLines}")
            return@withContext UploadOutcome(false, "日志仍疑似含敏感信息，已阻止上传", "sanitize")
        }
        val device = Sanitizer.run(deviceJson())
        if (!device.ok) {
            return@withContext UploadOutcome(false, "日志仍疑似含敏感信息，已阻止上传", "sanitize")
        }

        val (sessionId, date) = session(token)
        val hash = deviceHash()
        val dirPath = "${VaultConfig.APP_ID}/v${AppLog.versionTag}/$date/$sessionId"
        check(dirPath.startsWith(VaultConfig.APP_ID + "/"))
        val prefix = "${sessionId}_${VaultConfig.APP_ID}_v${AppLog.versionTag}_$hash"

        val textBytes = main.text.toByteArray(Charsets.UTF_8).size +
            device.text.toByteArray(Charsets.UTF_8).size
        var room = VaultConfig.SESSION_MAX_BYTES - textBytes
        val thisRound = mutableListOf<ShotItem>()
        var remaining = 0
        for (shot in shots) {
            if (room - shot.bytes.size >= 0) {
                thisRound += shot
                room -= shot.bytes.size
            } else {
                remaining++
            }
        }

        val rootFiles = listOf(
            SessionFile("${prefix}_main.log", main.text.toByteArray(Charsets.UTF_8), "main", "text/plain"),
            SessionFile("${prefix}_device.json", device.text.toByteArray(Charsets.UTF_8), "device", "application/json"),
        )
        // 第 17 章 R422：图片进 attachments/，名 img_{nn}_{sha8}.jpg，注释进 _session.json。
        val attachments = thisRound.mapIndexed { index, shot ->
            val sha8 = Sanitizer.sha12Bytes(shot.bytes).take(8)
            SessionFile(
                "img_%02d_%s.jpg".format(index + 1, sha8),
                shot.bytes, null, "image/jpeg",
                exifStripped = true,
                caption = Sanitizer.note(shot.caption.take(VaultConfig.SHOT_CAPTION_MAX_CHARS))
                    .text.take(VaultConfig.SHOT_CAPTION_MAX_CHARS),
            )
        }
        val files = rootFiles + attachments
        val total = files.sumOf { it.bytes.size.toLong() }
        if (files.size + 1 > VaultConfig.SESSION_MAX_FILES || total > VaultConfig.SESSION_MAX_BYTES) {
            return@withContext UploadOutcome(false, "这次日志超过单次上限，已取消上传", "size_over")
        }
        val actionId = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
        val noteSafe = if (note.isBlank()) "" else {
            val checked = Sanitizer.note(note.take(VaultConfig.NOTE_MAX_CHARS))
            if (checked.ok) checked.text else ""
        }
        if (thisRound.isNotEmpty()) {
            AppLog.event(
                "LOG_UPLOAD_SHOT", "OK", "n/a", "上传页",
                "count=${thisRound.size} bytes=${thisRound.sumOf { it.bytes.size }} rest=$remaining",
            )
        }

        // 图片与注释全部本地准备完才发第一个 PUT；任一失败即停，重试是一次新的用户点击。
        prefs.clearPendingSession()
        prefs.setPendingDone("")
        for (file in rootFiles) {
            val outcome = putFile(token, "$dirPath/${file.name}", file.bytes, "diag: $sessionId ${file.name}")
            if (!outcome.ok) {
                prefs.setPendingSession(sessionId)
                return@withContext outcome
            }
        }
        for (file in attachments) {
            val outcome = putFile(
                token, "$dirPath/attachments/${file.name}", file.bytes,
                "diag: $sessionId attachments/${file.name}",
            )
            if (!outcome.ok) {
                prefs.setPendingSession(sessionId)
                return@withContext outcome
            }
        }
        val sessionText = sessionJson(
            sessionId, actionId, attachmentConsent, rootFiles, attachments,
            noteSafe, main.rule, hash,
        )
        val last = putFile(
            token, "$dirPath/_session.json",
            sessionText.toByteArray(Charsets.UTF_8), "diag: $sessionId session",
        )
        if (!last.ok) {
            prefs.setPendingSession(sessionId)
            return@withContext last
        }

        val quotaUpdated = updateQuotaAndManifest(
            token, sessionId, dirPath, files, attachments, total, used, thisRound.size,
        )
        prefs.noteUpload(now)
        prefs.clearPendingSession()
        prefs.setPendingDone("")
        if (quotaUpdated) prefs.setUsedBytes(used + total)
        val uploadedAt = isoNow()
        AppLog.event(
            "LOG_UPLOAD_OK", "OK", "n/a", "上传页",
            "session=$sessionId action=$actionId files=${files.size} images=${thisRound.size} bytes=$total",
        )
        AppLog.event("LOG_UPLOAD_DONE", "OK", "n/a", "上传页", "session=$sessionId files=${files.size}")
        UploadOutcome(
            ok = true,
            message = if (remaining > 0) {
                "上传完成 · $sessionId · 本次 ${thisRound.size} 张 · 还剩 $remaining 张留在列表里，再点一次接着传"
            } else {
                "上传完成 · $sessionId · ${files.size + 1} 个文件 · ${total / 1024} KB"
            },
            sessionId = sessionId,
            repoPath = dirPath,
            uploadedAt = uploadedAt,
            fileNames = rootFiles.map { it.name } +
                attachments.map { "attachments/" + it.name } + "_session.json",
            captions = rootFiles.map { "" } +
                attachments.map { it.caption.orEmpty() } + "",
            fileCount = files.size + 1,
            imageCount = thisRound.size,
            totalBytes = total,
            remainingCount = remaining,
            warn = warn,
        )
    }

    private fun call(token: String, url: String, method: String, body: String?): JSONObject {
        val builder = Request.Builder().url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
        if (body != null) builder.put(body.toRequestBody(jsonType)) else builder.get()
        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw UploadHttpException(response.code)
            return JSONObject(if (text.isBlank()) "{}" else text)
        }
    }

    private fun putFile(token: String, path: String, bytes: ByteArray, message: String): UploadOutcome {
        val url = "$contentsBase/$path"
        return try {
            var sha = getSha(token, url)
            try {
                writeOnce(token, url, bytes, message, sha)
            } catch (e: UploadHttpException) {
                if (e.status != 409) throw e
                sha = getSha(token, url)
                writeOnce(token, url, bytes, message, sha)
            }
            UploadOutcome(true, "")
        } catch (e: Exception) {
            mapFailure(e, prefs.isConfigured())
        }
    }

    private fun writeOnce(
        token: String, url: String, bytes: ByteArray, message: String, sha: String?,
    ) {
        val payload = JSONObject().apply {
            put("message", message)
            put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
            put("branch", VaultConfig.BRANCH)
            if (!sha.isNullOrBlank()) put("sha", sha)
        }.toString()
        call(token, url, "PUT", payload)
    }

    private fun getSha(token: String, url: String): String? = try {
        call(token, "$url?ref=${VaultConfig.BRANCH}", "GET", null)
            .optString("sha").takeIf { it.isNotBlank() }
    } catch (e: UploadHttpException) {
        if (e.status == 404) null else throw e
    }

    private fun readQuota(token: String): Pair<Long, Long> = try {
        val obj = call(token, "$contentsBase/_meta/quota.json?ref=${VaultConfig.BRANCH}", "GET", null)
        val json = JSONObject(decodeContent(obj))
        val mine = json.optJSONObject("apps")?.optJSONObject(VaultConfig.APP_ID)
        Pair(
            mine?.optLong("used_bytes", prefs.usedBytes()) ?: prefs.usedBytes(),
            json.optLong("repo_bytes", prefs.repoBytes()),
        )
    } catch (e: Exception) {
        Pair(prefs.usedBytes(), prefs.repoBytes())
    }

    /** 只改 quota.json 里自己那一行；409 重试 2 次后放弃累加，绝不覆盖别的项目字段。 */
    private fun updateQuotaAndManifest(
        token: String, sessionId: String, dirPath: String,
        files: List<SessionFile>, attachments: List<SessionFile>,
        total: Long, usedBefore: Long, imageCount: Int,
    ): Boolean {
        var quotaOk = false
        for (attempt in 0..2) {
            try {
                val url = "$contentsBase/_meta/quota.json"
                val obj = call(token, "$url?ref=${VaultConfig.BRANCH}", "GET", null)
                val json = JSONObject(decodeContent(obj))
                val apps = json.optJSONObject("apps") ?: JSONObject()
                val mine = apps.optJSONObject(VaultConfig.APP_ID) ?: JSONObject()
                mine.put("used_bytes", usedBefore + total)
                mine.put("sessions", mine.optInt("sessions", 0) + 1)
                mine.put("last_session_id", sessionId)
                mine.put("last_uploaded_at", isoNow())
                apps.put(VaultConfig.APP_ID, mine)
                json.put("apps", apps)
                writeOnce(
                    token, url, json.toString(2).toByteArray(Charsets.UTF_8), "quota: $sessionId",
                    obj.optString("sha").takeIf { it.isNotBlank() },
                )
                quotaOk = true
                break
            } catch (e: UploadHttpException) {
                if (e.status != 409) break
            } catch (e: Exception) {
                break
            }
        }

        // manifest 只有上传成功才覆盖写，失败的上传不写（RULES 第 7 章）。
        try {
            val names = JSONArray()
            files.forEach { file ->
                names.put(fileEntry(file))
            }
            val manifest = JSONObject().apply {
                put("app_id", VaultConfig.APP_ID)
                put("last_session_id", sessionId)
                put("uploaded_at", isoNow())
                put("version_name", AppLog.versionTag)
                put("repo_path", dirPath)
                put("files", names)
                put("totals_bytes", total)
                put("image_count", imageCount)
                put("images_bytes", attachments.sumOf { it.bytes.size })
                put("attachment_count", attachments.size)
                put("app_quota_bytes_used", usedBefore + total)
                put("result", "ok")
                put("fail_reason", "")
                put("notes", "仅用户主动上传成功后覆盖写")
            }
            val url = "$contentsBase/${VaultConfig.APP_ID}/manifest.json"
            writeOnce(
                token, url, manifest.toString(2).toByteArray(Charsets.UTF_8),
                "manifest: $sessionId", getSha(token, url),
            )
        } catch (e: Exception) {
            AppLog.event("LOG_UPLOAD_FAIL", "manifest", "n/a", "上传页", "")
        }

        // 各软件 README 的「最近上传」行是唯一允许覆盖的文件之一。
        try {
            val url = "$contentsBase/${VaultConfig.APP_ID}/README.md"
            val obj = call(token, "$url?ref=${VaultConfig.BRANCH}", "GET", null)
            val updated = decodeContent(obj).lines().joinToString("\n") { line ->
                if (line.startsWith("最近上传：")) {
                    "最近上传：v${AppLog.versionTag} / ${isoNow()} / ${files.size + 1} 文件（含 $imageCount 张附图）/ $total 字节 / $sessionId"
                } else line
            }
            writeOnce(
                token, url, updated.toByteArray(Charsets.UTF_8),
                "readme: $sessionId", obj.optString("sha").takeIf { it.isNotBlank() },
            )
        } catch (e: Exception) {
            AppLog.event("LOG_UPLOAD_FAIL", "readme", "n/a", "上传页", "")
        }
        return quotaOk
    }

    private fun fileEntry(file: SessionFile): JSONObject = JSONObject().apply {
        put("name", file.name)
        put("bytes", file.bytes.size)
        put("sha256", file.sha12)
        if (file.role != null) put("role", file.role)
        put("mime", file.mime)
        if (file.exifStripped) put("exif_stripped", true)
        if (file.caption != null && file.caption.isNotBlank()) put("caption", file.caption)
    }

    private fun decodeContent(obj: JSONObject): String = String(
        Base64.decode(obj.optString("content").replace("\n", ""), Base64.DEFAULT),
        Charsets.UTF_8,
    )

    private fun sessionJson(
        sessionId: String, actionId: String, consent: Boolean,
        rootFiles: List<SessionFile>, attachments: List<SessionFile>,
        note: String, rule: String, hash: String,
    ): String {
        val filesArr = JSONArray()
        rootFiles.forEach { filesArr.put(fileEntry(it)) }
        val attArr = JSONArray()
        attachments.forEach { f ->
            attArr.put(JSONObject().apply {
                put("file", "attachments/${f.name}")
                put("bytes", f.bytes.size)
                put("sha8", f.sha12.take(8))
                put("caption", f.caption.orEmpty())
                put("exif_stripped", true)
            })
        }
        return JSONObject().apply {
            put("schema_version", VaultConfig.SCHEMA_VERSION)
            put("app_id", VaultConfig.APP_ID)
            put("package", VaultConfig.PACKAGE_NAME)
            put("version_name", AppLog.versionTag)
            put("version_code", AppLog.versionCode)
            put("session_id", sessionId)
            put("action_id", actionId)
            put("device_hash", hash)
            put("uploaded_at", isoNow())
            put("os", VaultConfig.osLabel())
            put("device_model", VaultConfig.deviceModel())
            put("locale", Locale.getDefault().toString())
            put("files", filesArr)
            put("attachments", attArr)
            put("totals_bytes", (rootFiles + attachments).sumOf { it.bytes.size })
            put("image_count", attachments.size)
            put("images_bytes", attachments.sumOf { it.bytes.size })
            put("attachment_consent", consent)
            put("ocr_skipped", true)
            put("trigger", "user_manual")
            put("sanitize_pass", rule)
            put("note", note.take(VaultConfig.NOTE_MAX_CHARS))
        }.toString(2)
    }

    private fun deviceJson(): String = JSONObject().apply {
        put("schema_version", VaultConfig.SCHEMA_VERSION)
        put("app_id", VaultConfig.APP_ID)
        put("device_hash", deviceHash())
        put("brand", android.os.Build.MANUFACTURER)
        put("model", android.os.Build.MODEL)
        put("os", VaultConfig.osLabel())
        put("locale", Locale.getDefault().toString())
        put("version_name", AppLog.versionTag)
        put("version_code", AppLog.versionCode)
    }.toString(2)

    /** session_id = yyyyMMddHHmm + 2 位同分钟序号；每次用户点击都是全新会话。 */
    private fun session(token: String): Pair<String, String> {
        val stampFmt = SimpleDateFormat("yyyyMMddHHmm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        }
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        }
        val now = Date()
        val base = stampFmt.format(now)
        var seq = prefs.sessionSeq() % 99 + 1
        try {
            val obj = call(
                token, "$contentsBase/${VaultConfig.APP_ID}/manifest.json?ref=${VaultConfig.BRANCH}",
                "GET", null,
            )
            val last = JSONObject(decodeContent(obj)).optString("last_session_id")
            if (last.length == 12 && last.substring(0, 10) == base) {
                seq = maxOf(seq, (last.substring(10).toIntOrNull() ?: 0) + 1)
            }
        } catch (e: Exception) {
            // 空壳或读不到就按本地序号继续
        }
        val id = base + "%02d".format(seq)
        prefs.setSessionSeq(seq)
        return id to dayFmt.format(now)
    }

    private fun deviceHash(): String = runCatching {
        val id = Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        MessageDigest.getInstance("SHA-256")
            .digest((id + VaultConfig.PACKAGE_NAME + VaultConfig.DEVICE_SALT).toByteArray(Charsets.UTF_8))
            .take(4).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }.getOrDefault("00000000")

    private fun isoNow(): String = SimpleDateFormat(
        "yyyy-MM-dd'T'HH:mm:ss'+08:00'", Locale.US,
    ).apply { timeZone = TimeZone.getTimeZone("Asia/Shanghai") }.format(Date())

    /** 附录 B 的固定中文模板；服务端原文一律不拼进 UI。 */
    private fun mapFailure(e: Throwable, configured: Boolean): UploadOutcome {
        val status = (e as? UploadHttpException)?.status ?: 0
        val (message, code) = when {
            status == 401 && configured -> "令牌已过期或被撤销，请重新填入新令牌" to "auth"
            status == 401 -> "令牌无效或复制不完整（ghp_ / github_pat_ 开头）" to "auth"
            status == 403 -> "令牌没有该仓库的写入权限，请勾选 Contents 读写" to "auth"
            status == 429 -> "请求太频繁，约 10 分钟后可继续" to "rate"
            status == 404 -> "找不到这个仓库：检查令牌是否授权该仓库" to "network"
            status == 409 -> "文件已被更新，正在核对后重试" to "conflict"
            status == 422 -> "请求被仓库拒绝，可去掉附图再试，或改用「导出日志」" to "rejected"
            else -> "日志已存好，联网后可点重试" to "network"
        }
        AppLog.event("LOG_UPLOAD_FAIL", code, "n/a", "上传页", "http=$status")
        return UploadOutcome(false, message, code)
    }
}
