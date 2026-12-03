package com.anatomyforge.logging

import android.content.Context
import timber.log.Timber

/**
 * 全 App 统一入口：本机按天落纯文本 .log，只有用户主动点上传才会离开手机。
 * 事件行只写枚举、数值、档位与域名；用户录入内容一律不进日志（RULES 第 8 章）。
 */
object AppLog {

    @Volatile
    private var installed = false

    /** 崩溃时记下用户最后停在哪个页面，只存路由名。 */
    @Volatile
    var lastPage: String = "启动"

    /** 版本跟安装包走，翻旧日志能分清是哪个包写的。 */
    @Volatile
    var versionTag: String = ""
    @Volatile
    var versionCode: Int = 0

    /** detail 只放枚举与数值，不放输入词、笔记、留言或完整 URL。 */
    fun event(kind: String, code: String, net: String, page: String, detail: String = "") {
        val suffix = if (detail.isBlank()) "" else " · $detail"
        Timber.i("事件 · kind=$kind code=$code net=$net page=$page ver=$versionTag$suffix")
    }

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            Timber.plant(Timber.DebugTree())
            Timber.plant(FileLogTree(context.applicationContext.filesDir))
            installed = true
            Timber.i("日志就绪 · ver=$versionTag · ${VaultConfig.deviceLabel()}")
        }
    }

    fun v(message: String) = Timber.v(message)
    fun d(message: String) = Timber.d(message)
    fun i(message: String) = Timber.i(message)
    fun w(message: String) = Timber.w(message)
    fun e(throwable: Throwable?, message: String) = Timber.e(throwable, message)
}
