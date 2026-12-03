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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.anatomyforge.logging.AppLog

/** 3D 页的五档：在线全量、装在 APK 里的全量解剖、人体与穴位、三轴剖面、真实 CT 阅片。 */
enum class ViewMode(
    val label: String,
    val shortLabel: String,
    val brief: String,
) {
    ONLINE(
        "在线全量", "在线",
        "云端全量 · 自动使用本机全量",
    ),
    OFFLINE_FULL(
        "离线全量", "全量",
        "装包自带 · 断网可用",
    ),
    OFFLINE_ACU(
        "离线穴位", "穴位",
        "穴位专用 · 一直能开",
    ),
    SECTION(
        "三轴剖面", "剖面",
        "横矢冠三切面 · 实心断面",
    ),
    IMAGING(
        "影像对照", "影像",
        "96 层真 CT · 滑到哪层，剖面切到哪层",
    ),
}

private const val ATLAS_URL = "https://human-atlas-seven.vercel.app"
private const val ASSET_HOST = "appassets.androidplatform.net"
const val OFFLINE_FULL_URL = "https://$ASSET_HOST/index.html"
const val OFFLINE_ACU_URL = "https://$ASSET_HOST/viewer/offline.html"
const val SECTION_URL = "https://$ASSET_HOST/viewer/section.html"
const val IMAGING_URL = "https://$ASSET_HOST/viewer/imaging.html"

/** 页面把渲染状态回传给 Android，写进按天分片的运行日志。CT 层位与断面书签另送给界面层。 */
private class WebDiagnostics(
    private val modeLabel: () -> String,
    private val netLabel: () -> String,
    private val onSliceChanged: (String) -> Unit,
    private val onSectionEvent: (String, String) -> Unit,
) {
    @JavascriptInterface
    fun report(kind: String, message: String) {
        val line = "网页 · ${modeLabel()} · $kind"
        when (kind) {
            "webgl-error", "error", "asset-error" -> AppLog.e(null, line)
            "warn" -> AppLog.w(line)
            else -> AppLog.i(line)
        }
        if (kind == "slice-change") onSliceChanged(message)
        if (kind == "section-bookmark" || kind == "ai-locate" ||
            kind == "ai-miss" || kind == "bookmark-restored"
        ) {
            AppLog.event(kind, "OK", netLabel(), modeLabel())
            onSectionEvent(kind, message)
        }
    }
}

/** 网络只记枚举，日志里不出现完整 URL 与 query。 */
private fun netLabel(context: android.content.Context): String {
    val manager = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as android.net.ConnectivityManager
    val caps = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) }
    return when {
        caps == null -> "offline"
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "cell"
        else -> "other"
    }
}

/** 只取域名：RULES 第 8 章允许域名，禁止完整 query 与内网地址。 */
private fun hostOf(url: String?): String = runCatching {
    android.net.Uri.parse(url.orEmpty()).host.orEmpty().take(60)
}.getOrDefault("")

/**
 * 页面装载完成后隔几秒回看一次画布：模型真起来没有、WebGL 能不能用、宽高多少。
 * 上游页面异步挂载，所以查四轮；结果经 __diag 写进运行日志。
 */
/**
 * 离线全量页是上游站产物，业务代码一行不动，只在装载完成后注入一层控制桥：
 * 等 React 把系统按钮挂出来，先「全部隐藏」再只勾骨骼，首帧就落在最强空间锚上；
 * 之后工具带的「+肌肉 / +血管 / 全部」按按钮名称点回去。
 */
private const val ATLAS_CONTROL_JS = """
(function () {
  if (window.__atlasControl) return;
  function all() { return Array.prototype.slice.call(document.querySelectorAll('button')); }
  function exact(t) {
    return all().filter(function (b) { return (b.textContent || '').trim() === t; })[0] || null;
  }
  function numbered(prefix) {
    return all().filter(function (b) {
      var t = (b.textContent || '').trim();
      return t.indexOf(prefix) === 0 && /[0-9]/.test(t);
    })[0] || null;
  }
  // 系统按钮的语义是「只看这一系统」，会互斥；叠加系统要直接勾它的复选框。
  function checkbox(prefix) {
    return Array.prototype.slice.call(document.querySelectorAll('input[type=checkbox]'))
      .filter(function (x) {
        var t = ((x.parentElement && x.parentElement.textContent) || '').trim();
        return t.indexOf(prefix) === 0;
      })[0] || null;
  }
  var api = {
    isReady: function () { return !!exact('全部隐藏') && !!numbered('骨骼'); },
    skeletonOnly: function () {
      var hide = exact('全部隐藏');
      if (!hide) return false;
      hide.click();
      window.setTimeout(function () {
        var bone = numbered('骨骼');
        if (bone) bone.click();
      }, 120);
      return true;
    },
    addSystem: function (prefix) {
      var c = checkbox(prefix);
      if (c && !c.checked) c.click();
      return !!c;
    },
    showAll: function () { var b = exact('全部'); if (b) b.click(); return !!b; },
    reset: function () { var b = exact('复位'); if (b) b.click(); return !!b; }
  };
  window.__atlasControl = api;
  var tries = 0;
  (function tick() {
    if (api.isReady() && api.skeletonOnly()) {
      window.__diag && window.__diag.report('skeleton-anchor', '离线全量默认骨骼锚');
      return;
    }
    if (++tries < 24) window.setTimeout(tick, 500);
  })();
})();
"""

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

/**
 * 按 Android Developers「在 Compose 中封装 WebView」「加载应用内的内容」「拦截
 * JavaScript 控制台消息」三篇写法：assets 由官方 AssetsPathHandler 原生分发，
 * 几何分片在构建期已解成裸文件，页面 fetch 到的就是静态字节。
 * WebView 显式给足布局尺寸，网页错误统一回传给界面层的一张卡片。
 */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun AnatomyWebView(
    mode: ViewMode,
    modifier: Modifier = Modifier,
    onReady: (WebView) -> Unit,
    onFallbackToOffline: () -> Unit = {},
    onFallbackToAcu: () -> Unit = {},
    onProblem: (String) -> Unit = {},
    onSliceChanged: (String) -> Unit = {},
    onSectionEvent: (String, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    var progress by remember { mutableIntStateOf(0) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentMode by remember { mutableStateOf(mode) }
    var fallbackFired by remember { mutableStateOf(false) }
    var renderGeneration by remember { mutableIntStateOf(0) }
    val sliceCallback = rememberUpdatedState(onSliceChanged)
    val sectionCallback = rememberUpdatedState(onSectionEvent)
    val acuCallback = rememberUpdatedState(onFallbackToAcu)
    val net = remember { netLabel(appContext) }

    val assetLoader = remember {
        WebViewAssetLoader.Builder()
            .setDomain(ASSET_HOST)
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(appContext))
            .build()
    }
    val diagnostics = remember {
        WebDiagnostics(
            { currentMode.label }, { net },
            { sliceCallback.value(it) },
        ) { kind, payload -> sectionCallback.value(kind, payload) }
    }

    LaunchedEffect(mode, webView) {
        val view = webView ?: return@LaunchedEffect
        currentMode = mode
        progress = 0
        fallbackFired = false
        onProblem("")
        val url = when (mode) {
            ViewMode.ONLINE -> ATLAS_URL
            ViewMode.OFFLINE_FULL -> OFFLINE_FULL_URL
            ViewMode.OFFLINE_ACU -> OFFLINE_ACU_URL
            ViewMode.SECTION -> SECTION_URL
            ViewMode.IMAGING -> IMAGING_URL
        }
        AppLog.i("打开 3D 页面 · ${mode.label} · host=${hostOf(url)}")
        AppLog.event("mode-open", "OK", net, mode.label, "host=${hostOf(url)}")
        view.loadUrl(url)
    }

    fun fallBack(reason: String) {
        if (currentMode != ViewMode.ONLINE || fallbackFired) return
        fallbackFired = true
        AppLog.w("在线档自动使用本机全量")
        onFallbackToOffline()
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 渲染进程退出后换一整个 WebView 实例，代号一变这里就重建。
        key(renderGeneration) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    // Compose 里 WebView 显式给足 MATCH_PARENT，部分机型才量得出高度。
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView, request: WebResourceRequest,
                        ): WebResourceResponse? {
                            val response = assetLoader.shouldInterceptRequest(request.url)
                                ?: return null
                            // 旧缓存里可能留着上一版索引，本机资产每次都重新校验。
                            val headers = (response.responseHeaders ?: mutableMapOf()).toMutableMap()
                            headers["Cache-Control"] = "no-cache"
                            response.responseHeaders = headers
                            return response
                        }

                        override fun onRenderProcessGone(
                            view: WebView, detail: android.webkit.RenderProcessGoneDetail,
                        ): Boolean {
                            AppLog.event(
                                "webview-gone", "RENDER_GONE", net, currentMode.label,
                                "didCrash=${detail.didCrash()}",
                            )
                            AppLog.e(null, "网页渲染进程退出 · ${currentMode.label} · didCrash=${detail.didCrash()}")
                            // 官方要求进程没了就换一个新的 WebView 实例，界面层负责重建。
                            renderGeneration++
                            onProblem("")
                            return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            onProblem("")
                            AppLog.i("网页开始装载 · ${currentMode.label}")
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            AppLog.i("网页装载完成 · ${currentMode.label} · host=${hostOf(url)}")
                            AppLog.event("page-loaded", "OK", net, currentMode.label, "host=${hostOf(url)}")
                            view?.evaluateJavascript(RENDER_PROBE, null)
                            if (currentMode == ViewMode.OFFLINE_FULL) {
                                view?.evaluateJavascript(ATLAS_CONTROL_JS, null)
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?, request: WebResourceRequest?,
                            error: android.webkit.WebResourceError?,
                        ) {
                                                AppLog.e(null, "网页资源出错 · ${currentMode.label} · host=${hostOf(request?.url?.toString())} · main=${request?.isForMainFrame == true}")
                            if (request?.isForMainFrame == true) {
                                if (currentMode == ViewMode.ONLINE) fallBack(desc)
                                else onProblem("本机页面没读出来")
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?, request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?,
                        ) {
                            val code = errorResponse?.statusCode ?: 0
                            if (code < 400) return
                            AppLog.e(null, "网页 HTTP $code · ${currentMode.label} · host=${hostOf(request?.url?.toString())}")
                            if (request?.isForMainFrame == true) {
                                if (currentMode == ViewMode.ONLINE) fallBack("HTTP $code")
                                else onProblem("本机页面没读出来")
                            }
                        }

                        override fun onReceivedSslError(
                            view: WebView?, handler: SslErrorHandler?,
                            error: android.net.http.SslError?,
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
                            val text = message.message()
                            val line = "level=${message.messageLevel()} host=${hostOf(message.sourceId())} line=${message.lineNumber()} len=${text.length}"
                            when (message.messageLevel()) {
                                ConsoleMessage.MessageLevel.ERROR -> {
                                    AppLog.e(null, "网页控制台 · ${currentMode.label} · $line")
                                    // 上游页面自己会弹一张英文错误卡，这里让界面层给出路。
                                    if (text.contains("fetch", ignoreCase = true) ||
                                        text.contains("load", ignoreCase = true) ||
                                        text.contains("模型")
                                    ) {
                                        if (currentMode == ViewMode.OFFLINE_FULL) {
                                            AppLog.event(
                                                "atlas-fetch", "FETCH_FAILED", net,
                                                currentMode.label, "len=${text.length}",
                                            )
                                            AppLog.w("全量分片读取受阻，自动切到离线穴位")
                                            acuCallback.value()
                                        } else {
                                            onProblem("模型分片没读出来")
                                        }
                                    }
                                }
                                ConsoleMessage.MessageLevel.WARNING ->
                                    AppLog.w("网页控制台 · ${currentMode.label} · $line")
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
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}
