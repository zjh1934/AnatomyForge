package com.anatomyforge.render

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * 把 human-atlas 的在线 3D 查看器放进 App：2234 个可点结构、15 个系统层、FMA 检索。
 * 封装方式按 Android Developers「在 Compose 中封装 WebView」的 AndroidView 写法。
 * 应用代码 MIT，模型数据 BodyParts3D 4.0 CC BY 4.0，署名见 ATTRIBUTION.md。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HumanAtlasWebView(modifier: Modifier = Modifier) {
    var progress by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            failed = false
                        }

                        override fun onReceivedError(
                            view: WebView?, request: android.webkit.WebResourceRequest?,
                            error: android.webkit.WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) failed = true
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
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    }
                    webView = this
                    loadUrl(ATLAS_URL)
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
                Text("3D 图谱需要联网加载", style = MaterialTheme.typography.bodyLarge)
                Text("离线时先去「图谱」看十二系统词表", style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    failed = false
                    webView?.reload()
                }) { Text("重新加载") }
            }
        }
    }
}

/** human-atlas 公开演示站，由 ashemag/human-atlas 部署，无需密钥。 */
const val ATLAS_URL = "https://human-atlas-seven.vercel.app"
