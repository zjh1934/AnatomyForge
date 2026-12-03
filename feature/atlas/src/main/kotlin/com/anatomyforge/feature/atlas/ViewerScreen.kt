package com.anatomyforge.feature.atlas

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.WebView
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.anatomyforge.render.AnatomyWebView
import com.anatomyforge.render.ViewMode

/** 有网进在线全量，没网落到安装包里的全量解剖；三个来源随点随换。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen() {
    val context = LocalContext.current
    var modeName by rememberSaveable {
        mutableStateOf(if (hasNetwork(context)) ViewMode.ONLINE.name else ViewMode.OFFLINE_FULL.name)
    }
    val mode = ViewMode.entries.first { it.name == modeName }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var xray by remember { mutableStateOf(false) }
    var spin by remember { mutableStateOf(false) }
    var pointsOn by remember { mutableStateOf(true) }

    LaunchedEffect(mode) {
        xray = false
        spin = false
        pointsOn = true
    }

    Scaffold(topBar = { TopAppBar(title = { Text("3D 人体") }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ViewMode.entries.forEach { option ->
                    FilterChip(
                        selected = mode == option,
                        onClick = { modeName = option.name },
                        label = { Text(option.label) },
                    )
                }
            }
            if (mode == ViewMode.ONLINE && !hasNetwork(context)) {
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Text(
                        "现在没网，在线全量打不开；点上面的「离线全量」，装包里那套照样能点",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    mode.note,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                if (mode == ViewMode.OFFLINE_ACU) {
                    FilterChip(
                        selected = pointsOn,
                        onClick = {
                            val next = !pointsOn
                            pointsOn = next
                            webView?.evaluateJavascript(
                                "window.__anatomy && window.__anatomy.setPoints($next)", null,
                            )
                        },
                        label = { Text("穴位") },
                    )
                }
            }

            AnatomyWebView(
                mode = mode,
                modifier = Modifier.fillMaxWidth().weight(1f),
                onReady = { webView = it },
            )

            if (mode == ViewMode.OFFLINE_ACU) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            xray = !xray
                            webView?.evaluateJavascript(
                                "window.__anatomy && window.__anatomy.setXray($xray)", null,
                            )
                        },
                        Modifier.weight(1f),
                    ) { Text(if (xray) "恢复实体" else "半透明") }
                    OutlinedButton(
                        onClick = {
                            spin = !spin
                            webView?.evaluateJavascript(
                                "window.__anatomy && window.__anatomy.setSpin($spin)", null,
                            )
                        },
                        Modifier.weight(1f),
                    ) { Text(if (spin) "停下" else "自动旋转") }
                    OutlinedButton(
                        onClick = {
                            webView?.evaluateJavascript(
                                "window.__anatomy && window.__anatomy.reset()", null,
                            )
                        },
                        Modifier.weight(1f),
                    ) { Text("复位") }
                }
            }
        }
    }
}

private fun hasNetwork(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) } ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
