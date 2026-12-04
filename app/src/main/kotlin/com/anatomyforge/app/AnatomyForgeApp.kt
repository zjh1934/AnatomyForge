package com.anatomyforge.app

import android.app.Application
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.VaultConfig
import dagger.hilt.android.HiltAndroidApp

/**
 * 一进来就把本机日志装好，崩溃也留下一行。
 * 日志不会自动离开手机：只有用户在三级页亲手点上传才会写进私有仓。
 */
@HiltAndroidApp
class AnatomyForgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.versionTag = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        }.getOrDefault("")
        AppLog.versionCode = runCatching {
            val info = packageManager.getPackageInfo(packageName, 0)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION") info.versionCode
            }
        }.getOrDefault(0)
        AppLog.install(this)

        // 上一轮进程为什么退的，开机先读回日志；只记原因码与 pid 这类数值。
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            runCatching {
                getSystemService(android.app.ActivityManager::class.java)
                    .getHistoricalProcessExitReasons(null, 0, 3)
            }.getOrNull()?.forEach { info ->
                AppLog.event("EXIT_INFO", "EXIT_${info.reason}", "n/a", "启动", "pid=${info.pid}")
            }
        }

        // 按全局异常处理的成熟写法：先留原处理器，记完崩溃再原样交还系统。
        val systemHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // 记日志出任何意外都不拖住系统崩溃处理器；面包屑队列无锁，不会自锁。
            runCatching {
                AppLog.event(
                    "CRASH", "UNCAUGHT", "n/a", AppLog.lastPage,
                    "thread=${thread.name} trail=${AppLog.breadcrumbs()}",
                )
                AppLog.e(error, "崩溃 · 最后页面=${AppLog.lastPage}")
            }
            systemHandler?.uncaughtException(thread, error)
        }

        AppLog.i("层见启动 · ver=${AppLog.versionTag} · ${VaultConfig.deviceLabel()}")
    }
}
