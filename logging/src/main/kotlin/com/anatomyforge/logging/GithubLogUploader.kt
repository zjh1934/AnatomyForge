package com.anatomyforge.logging

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** 上传失败带上 HTTP 码，日志里就能分清令牌失效与网络波动。 */
class UploadFailure(val code: Int, detail: String) : IllegalStateException("GitHub $code: $detail")

/**
 * 用 GitHub Contents API 把一份 Markdown 日志写进仓库。
 * 写法来自官方「创建或更新文件内容」端点：PUT + message + base64 content + branch；
 * 文件已存在时先 GET 取回 sha 再带上，更新才会成功。
 */
class GithubLogUploader(private val config: LogConfig = LogConfig()) {

    private val client = OkHttpClient()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    fun upload(token: String, day: String, device: String, markdown: String): Result<String> =
        runCatching {
            val path = "${config.remoteLogsPath}/$day/$device.md"
            val url = "https://api.github.com/repos/${config.githubOwner}/${config.githubRepo}/contents/$path"
            val existingSha = readSha(token, url)
            val payload = JSONObject().apply {
                put("message", "log: $day $device")
                put("content", Base64.encodeToString(markdown.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
                put("branch", config.githubBranch)
                existingSha?.let { put("sha", it) }
            }.toString()

            val request = Request.Builder()
                .url(url)
                .put(payload.toRequestBody(jsonType))
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw UploadFailure(response.code, sanitize(body))
                JSONObject(body).optJSONObject("content")?.optString("sha").orEmpty()
            }
        }

    /** 报错正文里可能带回令牌或请求头，写进日志前先抹掉。 */
    private fun sanitize(body: String): String = body
        .replace(Regex("ghp_[A-Za-z0-9]+"), "[令牌]")
        .replace(Regex("github_pat_[A-Za-z0-9_]+"), "[令牌]")
        .replace(Regex("(?i)authorization\\S*"), "[请求头]")
        .replace("|", "\\|")
        .replace("\n", " ")
        .take(200)

    private fun readSha(token: String, url: String): String? {
        val request = Request.Builder()
            .url("$url?ref=${config.githubBranch}")
            .get()
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .build()
        return client.newCall(request).execute().use { response ->
            if (response.code == 404) return null
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw UploadFailure(response.code, sanitize(body))
            JSONObject(body).optString("sha").takeIf { it.isNotBlank() }
        }
    }
}
