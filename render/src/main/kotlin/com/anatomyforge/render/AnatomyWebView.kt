package com.anatomyforge.render

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.anatomyforge.logging.AppLog
import java.util.zip.GZIPInputStream

/** 3D 页的四档：在线全量、装在 APK 里的全量解剖、人体与穴位、三轴剖面。 */
enum class ViewMode(val label: String, val note: String) {
    ONLINE(
        "在线全量",
        "上游演示站 · 2234 个可点结构、十五个系统层；站点连不上会自动切到装包里的离线全量。",
    ),
    OFFLINE_FULL(
        "离线全量",
        "装包自带 · 2234 个结构、十五个系统层、搜索与爆炸图全在安装包里，飞行模式也能点结构、切系统、拉开来细看。",
    ),
    OFFLINE_ACU(
        "离线穴位",
        "穴位专用 · 人体、十四经连线与 124 个常用穴都在安装包里，断网也能转、点亮穴位看中文定位。",
    ),
    SECTION(
        "三轴剖面",
        "横、矢、冠三根切面 · 2234 个结构一起切，切口补成实心断面，点断面上的结构三维里同步框出来。",
    ),
}

/** 在线走公开演示站；三套本机页面与各自的词表、模型、脚本统一由 assets 根目录提供。 */
private const val ATLAS_URL = "https://human-atlas-seven.vercel.app"
private const val ASSET_HOST = "appassets.androidplatform.net"

/**
 * 页面装载完成后隔几秒回看一次画布：模型真起来没有、WebGL 能不能用、宽高多少。
 * 上游页面异步挂载，所以查四轮；结果经 __diag 写进运行日志，真机不用连电脑也能排查。
 */
private const val RENDER_PROBE = """
(function () {
  function probe() {
    var c = document.querySelector('canvas'), gl = null, err = '';
    try { gl = c && (c.getContext('webgl2') || c.getContext('webgl')); }
    catch (e) { err = ' · ' + String(e); }
    var st = document.getElementById('status');
    var info = 'canvas=' + !!c + ' gl=' + !!gl +
      ' w=' + (c ? c.clientWidth : 0) + ' h=' + (c ? c.clientHeight : 0) +
      ' status=' + ((st && st.textContent) || '').slice(0, 80) + err;
    if (gl) { window.__diag && window.__diag.report('render-ready', info); return true; }
    return false;
  }
  var tries = 0;
  (function tick() {
    if (probe()) return;
    tries += 1;
    if (tries < 4) setTimeout(tick, 2500);
    else window.__diag && window.__diag.report('webgl-error',
      '页面没有可用的 WebGL 画布 · ' + document.body.innerText.slice(0, 120));
  })();
})();
"""
const val OFFLINE_FULL_URL = "https://$ASSET_HOST/index.html"
const val OFFLINE_ACU_URL = "https://$ASSET_HOST/viewer/offline.html"
const val SECTION_URL = "https://$ASSET_HOST/viewer/section.html"

/**
 * 页面把渲染状态回传给 Android，写进按天分片的运行日志。
 * 真机上看不到 logcat 时，翻仓库里的日志就知道 WebGL 起没起、装了多少结构。
 */
private class WebDiagnostics(private val modeLabel: () -> String) {
    @JavascriptInterface
    fun report(kind: String, message: String) {
        val line = "网页 · ${modeLabel()} · $kind · ${message.take(240)}"
        when (kind) {
            "webgl-error", "error", "asset-error" -> AppLog.e(null, line)
            "warn" -> AppLog.w(line)
            else -> AppLog.i(line)
        }
    }
}

/**
 * 按 Android Developers「在 Compose 中封装 WebView」「加载应用内的内容」「拦截
 * JavaScript 控制台消息」三篇写法：一个根路径映射把 assets 变成同源 HTTPS 站点，
 * WebView 显式给足布局尺寸，gzip 分片在 Android 侧解开，页面错误统一进运行日志。
 */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun AnatomyWebView(
    mode: ViewMode,
    modifier: Modifier = Modifier,
    onReady: (WebView) -> Unit,
    onFallbackToOffline: () -> Unit = {},
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    var progress by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var failureText by remember { mutableStateOf("") }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentMode by remember { mutableStateOf(mode) }
    var fallbackFired by remember { mutableStateOf(false) }

    val assetLoader = remember {
        WebViewAssetLoader.Builder()
            .setDomain(ASSET_HOST)
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(appContext))
            .build()
    }
    val diagnostics = remember { WebDiagnostics { currentMode.label } }

    LaunchedEffect(mode, webView) {
        val view = webView ?: return@LaunchedEffect
        currentMode = mode
        progress = 0
        failed = false
        failureText = ""
        fallbackFired = false
        val url = when (mode) {
            ViewMode.ONLINE -> ATLAS_URL
            ViewMode.OFFLINE_FULL -> OFFLINE_FULL_URL
            ViewMode.OFFLINE_ACU -> OFFLINE_ACU_URL
            ViewMode.SECTION -> SECTION_URL
        }
        AppLog.i("打开 3D 页面 · ${mode.label} · $url")
        view.loadUrl(url)
    }

    /** 上游演示站这次没连上，自动落到装包里那份同样的 2234 结构。 */
    fun fallBack(reason: String) {
        if (currentMode != ViewMode.ONLINE || fallbackFired) return
        fallbackFired = true
        AppLog.w("在线图谱 $reason，自动切到离线全量")
        failureText = "上游演示站这次没连上，已切到装包里的离线全量"
        onFallbackToOffline()
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    // Compose 里 WebView 最容易被忽略的一步：显式给足 MATCH_PARENT，
                    // 否则部分机型量出 0 高，页面加载完也是一片空白。
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView, request: WebResourceRequest,
                        ): WebResourceResponse? {
                            val url = request.url
                            val path = url.path.orEmpty()
                            // 关键兼容：页面在 DecompressionStream 可用时请求 .bin.gz，
                            // 不可用时回退去请求 .bin；安装包里只有 .gz 一份。
                            // 两个路径都在这里映射到同一份 gzip 并解开，页面拿到的始终是
                            // 解压后的字节，跟 WebView 版本、Content-Encoding 全无关。
                            if (url.host == ASSET_HOST && path.startsWith("/models/") &&
                                (path.endsWith(".bin") || path.endsWith(".bin.gz"))
                            ) {
                                val assetPath = path.removeSuffix(".gz").removePrefix("/") + ".gz"
                                return runCatching {
                                    WebResourceResponse(
                                        "application/octet-stream", "utf-8", 200, "OK",
                                        mapOf("Cache-Control" to "no-store"),
                                        GZIPInputStream(
                                            java.io.BufferedInputStream(
                                                appContext.assets.open(assetPath), 64 * 1024,
                                            ),
                                        ),
                                    )
                                }.getOrElse {
                                    AppLog.e(it, "几何分片读取受阻 · $assetPath")
                                    null
                                }
                            }
                            return assetLoader.shouldInterceptRequest(url)
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            failed = false
                            AppLog.i("网页开始装载 · ${currentMode.label}")
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            AppLog.i("网页装载完成 · ${currentMode.label} · ${url?.take(120).orEmpty()}")
                            view?.evaluateJavascript(RENDER_PROBE, null)
                        }

                        override fun onReceivedError(
                            view: WebView?, request: WebResourceRequest?,
                            error: android.webkit.WebResourceError?,
                        ) {
                            val desc = error?.description?.toString().orEmpty()
                            AppLog.e(null, "网页资源出错 · ${currentMode.label} · ${request?.url?.toString()?.take(120).orEmpty()} · $desc")
                            if (request?.isForMainFrame == true) {
                                if (currentMode == ViewMode.ONLINE) fallBack(desc)
                                else {
                                    failed = true
                                    failureText = "本机页面没读出来，点重新加载再试一次"
                                }
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?, request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?,
                        ) {
                            val code = errorResponse?.statusCode ?: 0
                            if (code < 400) return
                            AppLog.e(null, "网页 HTTP $code · ${currentMode.label} · ${request?.url?.toString()?.take(120).orEmpty()}")
                            if (request?.isForMainFrame == true) {
                                if (currentMode == ViewMode.ONLINE) fallBack("HTTP $code")
                                else {
                                    failed = true
                                    failureText = "本机页面返回 HTTP $code，点重新加载再试一次"
                                }
                            }
                        }

                        override fun onReceivedSslError(
                            view: WebView?, handler: SslErrorHandler?, error: android.net.http.SslError?,
                        ) {
                            AppLog.e(null, "网页证书校验未通过 · ${currentMode.label}")
                            handler?.cancel()
                            if (currentMode == ViewMode.ONLINE) fallBack("证书校验未通过")
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }

                        override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                            val line = "${message.sourceId()}:${message.lineNumber()} · ${message.message().take(240)}"
                            when (message.messageLevel()) {
                                ConsoleMessage.MessageLevel.ERROR -> AppLog.e(null, "网页控制台 · ${currentMode.label} · $line")
                                ConsoleMessage.MessageLevel.WARNING -> AppLog.w("网页控制台 · ${currentMode.label} · $line")
                                else -> AppLog.i("网页控制台 · ${currentMode.label} · $line")
                            }
                            return true
                        }
                    }
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        loadsImagesAutomatically = true
                        mediaPlaybackRequiresUserGesture = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        setSupportZoom(false)
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    }
                    addJavascriptInterface(diagnostics, "__diag")
                    WebView.setWebContentsDebuggingEnabled(true)
                    webView = this
                    onReady(this)
                }
            },
        )

        if (progress in 1..99 && !failed) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        if (failed) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("3D 页面这次没打开", style = MaterialTheme.typography.bodyLarge)
                Text(failureText.ifBlank { "装包里的离线全量照样能点 2234 个结构" }, style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    failed = false
                    webView?.reload()
                }) { Text("重新加载") }
                Button(onClick = onFallbackToOffline) { Text("切到离线全量") }
            }
        }
    }
}
