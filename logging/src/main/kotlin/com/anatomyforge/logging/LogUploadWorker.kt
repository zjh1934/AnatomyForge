package com.anatomyforge.logging

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 有网时把最近两天的日志推到仓库；失败按 HTTP 码分级，日志里能看出原因。 */
class LogUploadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val token = TokenStore(applicationContext).read() ?: return@withContext Result.success()
        val config = LogConfig()
        val exporter = MarkdownExporter(applicationContext, config)
        val uploader = GithubLogUploader(config)
        val device = exporter.deviceTag()
        val days = exporter.days().takeLast(2)
        if (days.isEmpty()) return@withContext Result.success()

        var allGood = true
        var tokenInvalid = false
        days.forEach { day ->
            val markdown = exporter.dayMarkdown(day)
            uploader.upload(token, day, device, markdown)
                .onSuccess {
                    AppLog.i("日志已上传 $day · ${markdown.toByteArray(Charsets.UTF_8).size} 字节")
                }
                .onFailure { error ->
                    val code = (error as? UploadFailure)?.code ?: 0
                    AppLog.e(error, "上传失败 code=$code 重试=$runAttemptCount 网络=${netType()} 日期=$day")
                    if (code == 401 || code == 403) tokenInvalid = true
                    allGood = false
                }
        }
        when {
            tokenInvalid -> {
                AppLog.e(null, "令牌失效，去「我的」里换一个再开上传")
                Result.failure()
            }
            allGood -> Result.success()
            else -> Result.retry()
        }
    }

    private fun netType(): String {
        val manager = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) }
            ?: return "无网"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "移动网络"
            else -> "其它"
        }
    }
}
