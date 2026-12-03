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

/** 3D 页的两个来源：在线全量查看器，以及装在 APK 里的本机离线人体。 */
enum class ViewMode(val label: String, val note: String) {
    ONLINE(
        "在线全量",
        "2234 个可点结构、十五个系统层、按 FMA 检索，来自开源 human-atlas，联网时最全。",
    ),
    OFFLINE(
        "离线本机",
        "人体基础模型装在安装包里，断网也能转、能缩放、能切半透明，走到哪都能看。",
    ),
}

/** 在线走公开演示站，离线走 WebViewAssetLoader 映射出来的本机 HTTPS 地址。 */
private const val ATLAS_URL = "https://human-atlas-seven.vercel.app"
const val OFFLINE_URL = "https://appassets.androidplatform.net/layer/viewer/offline.html"

/**
 * 按 Android Developers「在 Compose 中封装 WebView」与「加载应用内的内容」两篇写法：
 * WebViewAssetLoader 把 assets 映射成同源 HTTPS 地址，GLTFLoader 用 fetch 直接读本机 glb。
 * 上层拿到 WebView 引用后，用 evaluateJavascript 调页面里的小操作，单向调用不暴露 Java 接口。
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
            .addPathHandler("/layer/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
    }

    LaunchedEffect(mode, webView) {
        val view = webView ?: return@LaunchedEffect
        currentMode = mode
        progress = 0
        failed = false
        view.loadUrl(if (mode == ViewMode.ONLINE) ATLAS_URL else OFFLINE_URL)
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

        if (mode == ViewMode.ONLINE && progress in 1..99 && !failed) {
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
                Text("切到「离线本机」照样能转人体，或者再试一次联网", style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    failed = false
                    webView?.reload()
                }) { Text("重新加载") }
            }
        }
    }
}
