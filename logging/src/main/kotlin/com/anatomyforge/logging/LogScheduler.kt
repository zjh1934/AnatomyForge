package com.anatomyforge.logging

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** 填完令牌调一次，之后由系统按 15 分钟的稳定节奏持续把日志送到仓库。 */
object LogScheduler {

    private const val UNIQUE_NAME = "anatomyforge_log_upload"

    fun enable(context: Context, config: LogConfig = LogConfig()) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<LogUploadWorker>(
            config.uploadIntervalMinutes, TimeUnit.MINUTES,
        ).setConstraints(constraints).build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        AppLog.i("日志自动上传已开启，节奏 ${config.uploadIntervalMinutes} 分钟")
    }

    fun disable(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_NAME)
        AppLog.i("日志自动上传已关闭")
    }
}
