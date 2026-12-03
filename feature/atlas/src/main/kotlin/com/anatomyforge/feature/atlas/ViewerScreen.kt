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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
    // 装包里的那份永远能开，一进 3D 页先落这里；在线站是可选的一档。
    var modeName by rememberSaveable { mutableStateOf(ViewMode.OFFLINE_FULL.name) }
    val mode = ViewMode.entries.first { it.name == modeName }
    var fallbackNote by rememberSaveable { mutableStateOf("") }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var xray by remember { mutableStateOf(false) }
    var spin by remember { mutableStateOf(false) }
    var pointsOn by remember { mutableStateOf(true) }
    var sliceY by rememberSaveable { mutableFloatStateOf(0f) }
    var sliceX by rememberSaveable { mutableFloatStateOf(0f) }
    var sliceZ by rememberSaveable { mutableFloatStateOf(0f) }
    var sectionXray by rememberSaveable { mutableStateOf(false) }
    var sectionView by rememberSaveable { mutableStateOf("front") }

    LaunchedEffect(mode) {
        xray = false
        spin = false
        pointsOn = true
        sliceY = 0f
        sliceX = 0f
        sliceZ = 0f
        sectionXray = false
        sectionView = "front"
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
                        onClick = {
                            modeName = option.name
                            fallbackNote = ""
                        },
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
            if (fallbackNote.isNotBlank()) {
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Text(
                        fallbackNote,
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
                onFallbackToOffline = {
                    modeName = ViewMode.OFFLINE_FULL.name
                    fallbackNote = "上游演示站这次没连上，已切到装包里的离线全量，2234 个结构照样能点"
                },
            )

            if (mode == ViewMode.SECTION) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Text(
                        "拖切面看里头 · 推回 0 就收起；点断面上的结构，三维里同步框出来",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    SliceSlider("横断面", sliceY) { value ->
                        sliceY = value
                        webView?.evaluateJavascript("window.__section && window.__section.setSlice('y', $value)", null)
                    }
                    SliceSlider("矢状面", sliceX) { value ->
                        sliceX = value
                        webView?.evaluateJavascript("window.__section && window.__section.setSlice('x', $value)", null)
                    }
                    SliceSlider("冠状面", sliceZ) { value ->
                        sliceZ = value
                        webView?.evaluateJavascript("window.__section && window.__section.setSlice('z', $value)", null)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("正面" to "front", "俯视" to "top", "侧面" to "side").forEach { (label, key) ->
                            FilterChip(
                                selected = sectionView == key,
                                onClick = {
                                    sectionView = key
                                    webView?.evaluateJavascript(
                                        "window.__section && window.__section.setView('$key')", null,
                                    )
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                sliceY = 0f
                                sliceX = 0f
                                sliceZ = 0f
                                webView?.evaluateJavascript("window.__section && window.__section.reset()", null)
                            },
                        ) { Text("三面复位") }
                        FilterChip(
                            selected = sectionXray,
                            onClick = {
                                sectionXray = !sectionXray
                                webView?.evaluateJavascript(
                                    "window.__section && window.__section.setXray($sectionXray)", null,
                                )
                            },
                            label = { Text("透视") },
                        )
                        Text(
                            "2234 个结构一起切，切口补成实心断面",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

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

/** 一根切面一根滑杆，标签和百分比并排，拖动时把数值单向送进页面。 */
@Composable
private fun SliceSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(58.dp),
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..1f,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${(value * 100).toInt()}%",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.width(38.dp),
        )
    }
}

private fun hasNetwork(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) } ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
