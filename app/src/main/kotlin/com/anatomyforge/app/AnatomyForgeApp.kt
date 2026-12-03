package com.anatomyforge.app

import android.app.Application
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.LogConfig
import com.anatomyforge.logging.LogScheduler
import com.anatomyforge.logging.TokenStore
import dagger.hilt.android.HiltAndroidApp

/** 一进来就把日志装好，之前填过令牌就接着按节奏上传，崩溃也留下一行。 */
@HiltAndroidApp
class AnatomyForgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.install(this)
        AppLog.versionTag = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        }.getOrDefault("")

        // 上一轮进程为什么退的，开机先读回日志；真机排障不用连电脑。
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            runCatching {
                getSystemService(android.app.ActivityManager::class.java)
                    .getHistoricalProcessExitReasons(null, 0, 3)
            }.getOrNull()?.forEach { info ->
                AppLog.event(
                    "exit-info", "EXIT_${info.reason}", "n/a", "启动",
                    "${info.description.orEmpty().take(80)} · pid=${info.pid}",
                )
            }
        }

        // 按全局异常处理的成熟写法：先留原处理器，记完崩溃再原样交还系统。
        val systemHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            AppLog.event("crash", "UNCAUGHT", "n/a", AppLog.lastPage, thread.name)
            AppLog.e(error, "崩溃 · 最后页面=${AppLog.lastPage} · 线程=${thread.name}")
            systemHandler?.uncaughtException(thread, error)
        }

        if (TokenStore(this).isEnabled()) LogScheduler.enable(this)
        AppLog.i("层见启动 · ${LogConfig.deviceLabel()} · ver=${AppLog.versionTag}")
    }
}
