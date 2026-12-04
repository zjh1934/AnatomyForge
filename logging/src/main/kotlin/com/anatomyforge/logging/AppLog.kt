package com.anatomyforge.logging

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import timber.log.Timber
import java.util.concurrent.ConcurrentLinkedDeque
import java.util.concurrent.atomic.AtomicInteger

/**
 * 运行时诊断日志的唯一入口。记的是「刚才在哪一档、哪一步、出了什么事」，
 * 翻一遍就能还原现场、定位 bug。日志正文只写运行时事件，版本归属放每行 `ver=`。
 *
 * 本机按天落纯文本 .log，只有用户在三级页亲手点上传才会离开手机。
 * 事件行只写枚举、数值、档位与域名；用户录入内容一律不进日志（RULES 第 8 章）。
 *
 * 一次冷启一个 sid；每次进 3D 视口或渲染进程重建，vid 自增。同一次现场里
 * mode-open / page-loaded / render-ready / 翻层 / 切面 / 报错都带同一对号码，
 * Compose 重组重复触发也能靠 lastViewKey 收敛成一次。
 */
object AppLog {

    @Volatile
    private var installed = false
    private var appContext: Context? = null

    /** 崩溃时记下用户最后停在哪个页面，只存路由名。 */
    @Volatile
    var lastPage: String = "启动"

    /** 版本跟安装包走，翻旧日志能分清是哪个包写的。 */
    @Volatile
    var versionTag: String = ""
    @Volatile
    var versionCode: Int = 0

    /** 冷启号：进程号 + 安全随机，杀进程重开不会跟同一天的旧日志撞号。 */
    private val sessionId: String = runCatching {
        val pid = android.os.Process.myPid().toString(16)
        val rnd = java.security.SecureRandom().nextInt(0x1000000)
            .toString(16).padStart(6, '0')
        "$pid-$rnd"
    }.getOrDefault("0-000000")
    private val viewSeq = AtomicInteger(0)
    // 崩溃线程也要能读，不用 synchronized：写盘时自己抛异常不会把系统崩溃处理器锁死。
    private val recent = ConcurrentLinkedDeque<String>()

    /** 当前视口号；同一串事件用它归成一次现场。 */
    val viewId: Int get() = viewSeq.get()

    /** 进一次 3D 视口或重建一次 WebView 调一次，返回新 vid。 */
    fun newView(reason: String, net: String = netNow(), page: String = lastPage): Int {
        val next = viewSeq.incrementAndGet()
        event("view-enter", "OK", net, page, "reason=$reason")
        return next
    }

    /** 崩溃行带上最近 12 条事件码，不用翻整本日志就能看出走到哪一步挂的。 */
    fun breadcrumbs(): String =
        if (recent.isEmpty()) "none" else recent.joinToString(",")

    /** 每行都读当时的网络：翻日志看到 wifi 后面跟 offline，就是切换现场，不用另加监听器。 */
    fun netNow(): String {
        val ctx = appContext ?: return "n/a"
        return runCatching {
            val manager = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) }
            when {
                caps == null -> "offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cell"
                else -> "other"
            }
        }.getOrDefault("n/a")
    }

    /** detail 只放枚举与数值，不放输入词、笔记、留言或完整 URL。 */
    fun event(
        kind: String,
        code: String,
        net: String = netNow(),
        page: String = lastPage,
        detail: String = "",
    ) {
        val suffix = if (detail.isBlank()) "" else " · $detail"
        Timber.i("事件 · sid=$sessionId vid=${viewSeq.get()} kind=$kind code=$code net=$net page=$page ver=$versionTag$suffix")
        recent.addLast("$kind:$code")
        while (recent.size > 12) recent.pollFirst()
    }

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            appContext = context.applicationContext
            // 发布包不往 logcat 再写一份，本机文件树始终在。
            if ((context.applicationInfo.flags and
                    android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                Timber.plant(Timber.DebugTree())
            }
            Timber.plant(FileLogTree(context.applicationContext.filesDir))
            installed = true
            Timber.i("日志就绪 · sid=$sessionId · ver=$versionTag · ${VaultConfig.deviceLabel()}")
            AppLog.event("SES_START", "OK", "n/a", "启动",
                "pid=${android.os.Process.myPid()} reason=cold")
        }
    }

    fun v(message: String) = Timber.v(message)
    fun d(message: String) = Timber.d(message)
    fun i(message: String) = Timber.i(message)
    fun w(message: String) = Timber.w(message)
    fun e(throwable: Throwable?, message: String) = Timber.e(throwable, message)
}
