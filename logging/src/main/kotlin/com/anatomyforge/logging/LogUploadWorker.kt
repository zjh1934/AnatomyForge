package com.anatomyforge.logging

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 有网时把最近两天的日志推到仓库；网络波动留到下一轮自动重试。 */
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
        days.forEach { day ->
            uploader.upload(token, day, device, exporter.dayMarkdown(day))
                .onSuccess { AppLog.i("日志已上传 $day") }
                .onFailure {
                    AppLog.e(it, "日志上传留待下一轮 $day")
                    allGood = false
                }
        }
        if (allGood) Result.success() else Result.retry()
    }
}
