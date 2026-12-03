package com.anatomyforge.render

import android.annotation.SuppressLint
import android.graphics.Bitmap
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

/** 3D 页的三个来源：在线全量、装在 APK 里的全量解剖、装在 APK 里的人体与穴位。 */
enum class ViewMode(val label: String, val note: String) {
    ONLINE(
        "在线全量",
        "需联网 · 2234 个可点结构、十五个系统层、按 FMA 检索，来自开源 human-atlas，联网时最全。",
    ),
    OFFLINE_FULL(
        "离线全量",
        "装包自带 · 2234 个结构、十五个系统层、搜索与爆炸图全在安装包里，飞行模式也能点结构、切系统、拉开来细看。",
    ),
    OFFLINE_ACU(
        "离线穴位",
        "穴位专用 · 人体、十四经连线与 124 个常用穴都在安装包里，断网也能转、点亮穴位看中文定位。",
    ),
}

/** 在线走公开演示站；两套本机页面与各自的词表、模型、脚本统一由 assets 根目录提供。 */
private const val ATLAS_URL = "https://human-atlas-seven.vercel.app"
const val OFFLINE_FULL_URL = "https://appassets.androidplatform.net/index.html"
const val OFFLINE_ACU_URL = "https://appassets.androidplatform.net/viewer/offline.html"

/**
 * 按 Android Developers「在 Compose 中封装 WebView」与「加载应用内的内容」两篇写法：
 * 一个根路径映射把 assets 变成同源 HTTPS 站点，站点按根路径发布，页面、脚本、
 * 索引与 gzip 几何分片各回各家。上层拿到 WebView 引用后用 evaluateJavascript
 * 调页面里的小操作，单向调用。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AnatomyWebView(
    mode: ViewMode,
    modifier: Modifier = Modifier,
    onReady: (WebView) -> Unit,
) {
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentMode by remember { mutableStateOf(mode) }

    val assetLoader = remember {
        WebViewAssetLoader.Builder()
            .setDomain("appassets.androidplatform.net")
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
    }

    LaunchedEffect(mode, webView) {
        val view = webView ?: return@LaunchedEffect
        currentMode = mode
        progress = 0
        failed = false
        view.loadUrl(
            when (mode) {
                ViewMode.ONLINE -> ATLAS_URL
                ViewMode.OFFLINE_FULL -> OFFLINE_FULL_URL
                ViewMode.OFFLINE_ACU -> OFFLINE_ACU_URL
            },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView, request: WebResourceRequest,
                        ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            failed = false
                        }

                        override fun onReceivedError(
                            view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true && currentMode == ViewMode.ONLINE) failed = true
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }
                    }
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        setSupportZoom(false)
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    }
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
                Text("在线图谱这次没连上", style = MaterialTheme.typography.bodyLarge)
                Text("切到「离线全量」照样能点 2234 个结构，或者再试一次联网", style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    failed = false
                    webView?.reload()
                }) { Text("重新加载") }
            }
        }
    }
}
