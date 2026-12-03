package com.anatomyforge.logging

import android.content.Context
import timber.log.Timber

/** 全 App 统一入口：logcat 与本地 Markdown 同时落一份。 */
object AppLog {

    @Volatile
    private var installed = false

    /** 崩溃时记下用户最后停在哪个页面，只存路由名，不带搜索词或编号。 */
    @Volatile
    var lastPage: String = "启动"

    fun install(context: Context, config: LogConfig = LogConfig()) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            Timber.plant(Timber.DebugTree())
            Timber.plant(FileLogTree(context.applicationContext.filesDir, config))
            installed = true
            Timber.i("日志就绪 · ${LogConfig.deviceLabel()}")
        }
    }

    fun v(message: String) = Timber.v(message)
    fun d(message: String) = Timber.d(message)
    fun i(message: String) = Timber.i(message)
    fun w(message: String) = Timber.w(message)
    fun e(throwable: Throwable?, message: String) = Timber.e(throwable, message)
}
