@file:OptIn(ExperimentalMaterial3Api::class)

package com.anatomyforge.feature.atlas

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anatomyforge.render.AnatomyWebView
import com.anatomyforge.render.ViewMode

/**
 * 3D 页按商用解剖 App 的三段式摆：顶部一行分段导航，中间恒定尺寸的沉浸视口，
 * 工具收在视口下缘一条半透明窄带。档位说明、提示、错误、技巧、切面与视角面板
 * 全是画布上的浮层，不占流式高度；报错时视口矩形也不动。
 *
 * 真机实测校准过：商用软件 3D 画布净高 73.1%，右侧是一列无文字圆钮而非竖排列表。
 * 层见是六 tab 体系，只取三枚主圆钮加一枚底色入口，左侧竖条不搬。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen() {
    val context = LocalContext.current
    val prefs = remember { ViewerPrefs(context) }
    // 装包里的那份永远能开，一进 3D 页先落这里；在线站是可选的一档。
    var modeName by rememberSaveable { mutableStateOf(ViewMode.OFFLINE_FULL.name) }
    val mode = ViewMode.entries.first { it.name == modeName }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var problem by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf("") }
    var briefVisible by rememberSaveable { mutableStateOf(true) }
    var tipsVisible by remember { mutableStateOf(!prefs.tipsDismissed) }
    var immersive by rememberSaveable { mutableStateOf(false) }
    var xray by remember { mutableStateOf(false) }
    var spin by remember { mutableStateOf(false) }
    var pointsOn by remember { mutableStateOf(true) }
    var sliceY by rememberSaveable { mutableFloatStateOf(0f) }
    var sliceX by rememberSaveable { mutableFloatStateOf(0f) }
    var sliceZ by rememberSaveable { mutableFloatStateOf(0f) }
    var activeAxis by rememberSaveable { mutableStateOf("y") }
    var sectionXray by rememberSaveable { mutableStateOf(false) }
    var sectionView by rememberSaveable { mutableStateOf("front") }
    var slicesOpen by rememberSaveable { mutableStateOf(false) }
    var viewOpen by rememberSaveable { mutableStateOf(false) }
    var canvasOpen by rememberSaveable { mutableStateOf(false) }
    var bgKey by rememberSaveable { mutableStateOf("ink") }
    var frameRate by rememberSaveable { mutableStateOf("auto") }
    var aiHint by remember { mutableStateOf("") }
    val canvasTunable = mode == ViewMode.SECTION || mode == ViewMode.OFFLINE_ACU

    LaunchedEffect(mode) {
        xray = false
        spin = false
        pointsOn = true
        sliceY = 0f
        sliceX = 0f
        sliceZ = 0f
        activeAxis = "y"
        sectionXray = false
        sectionView = "front"
        slicesOpen = false
        viewOpen = false
        canvasOpen = false
        problem = ""
        briefVisible = true
    }

    // 页面脚本异步挂载，注入一段会等桥出现的脚本，把上一次选的底色与帧率带回去。
    LaunchedEffect(mode, webView) {
        if (webView == null) return@LaunchedEffect
        if (mode == ViewMode.SECTION || mode == ViewMode.OFFLINE_ACU) {
            applyCanvasPrefs(webView, bgKey, frameRate)
        }
    }

    LaunchedEffect(notice) {
        if (notice.isNotBlank()) {
            kotlinx.coroutines.delay(3200)
            notice = ""
        }
    }
    LaunchedEffect(aiHint) {
        if (aiHint.isNotBlank()) {
            kotlinx.coroutines.delay(2600)
            aiHint = ""
        }
    }
    LaunchedEffect(mode) {
        briefVisible = true
        kotlinx.coroutines.delay(2400)
        briefVisible = false
    }

    Scaffold(
        topBar = {
            if (!immersive) {
                TopAppBar(title = { Text("3D 人体", style = MaterialTheme.typography.titleMedium) })
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (!immersive) {
                ModeSegments(mode) { option ->
                    modeName = option.name
                    notice = ""
                }
            }

            Box(Modifier.fillMaxWidth().weight(1f)) {
                AnatomyWebView(
                    mode = mode,
                    modifier = Modifier.fillMaxSize(),
                    onReady = { webView = it },
                    onFallbackToOffline = {
                        modeName = ViewMode.OFFLINE_FULL.name
                        notice = "上游站连上了再看，已经回到装包里的全量"
                    },
                    onProblem = { problem = it },
                )

                // 顶部胶囊同屏只留一条：提示优先，空闲时才显示档位说明。
                val topNotice = when {
                    problem.isNotBlank() || prefs.noticesDismissed -> ""
                    mode == ViewMode.ONLINE && !hasNetwork(context) ->
                        "当前没网，在线这档先收着；点「全量」照样能看"
                    notice.isNotBlank() -> notice
                    else -> ""
                }
                if (!immersive && topNotice.isNotBlank()) {
                    NoticePill(topNotice) {
                        prefs.noticesDismissed = true
                        notice = ""
                    }
                }

                // 档位说明从流式行收进画布，视口净高让给模型。
                if (!immersive && briefVisible && topNotice.isBlank() && problem.isBlank()) {
                    Text(
                        mode.brief,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 12.dp, top = 12.dp)
                            .background(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                RoundedCornerShape(14.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }

                // 首次进 3D 才教一次高级手势，✕ 点掉就永久收起。
                if (!immersive && tipsVisible && problem.isBlank() &&
                    !slicesOpen && !viewOpen && !canvasOpen
                ) {
                    TipsCard(onClose = {
                        tipsVisible = false
                        prefs.tipsDismissed = true
                    })
                }

                // 切面改成「文字标签 + 单滑块」，三轴数值都留着，一次只拖一根。
                if (!immersive && mode == ViewMode.SECTION && slicesOpen && problem.isBlank()) {
                    SlicePanel(
                        axis = activeAxis,
                        y = sliceY, x = sliceX, z = sliceZ,
                        onAxis = { activeAxis = it },
                        onValue = { value ->
                            when (activeAxis) {
                                "y" -> sliceY = value
                                "x" -> sliceX = value
                                else -> sliceZ = value
                            }
                            callSection(webView, "setSlice('$activeAxis', $value)")
                        },
                        onReset = {
                            sliceY = 0f; sliceX = 0f; sliceZ = 0f
                            callSection(webView, "reset()")
                        },
                    )
                }
                if (!immersive && mode == ViewMode.SECTION && viewOpen && problem.isBlank()) {
                    ViewPanel(sectionView) { key ->
                        sectionView = key
                        callSection(webView, "setView('$key')")
                        viewOpen = false
                    }
                }
                if (!immersive && canvasOpen && problem.isBlank()) {
                    CanvasPanel(
                        bgKey, frameRate, canvasTunable,
                        onBg = { key ->
                            bgKey = key
                            callBridge(webView, mode, "setBackground('$key')")
                        },
                        onFps = { key ->
                            frameRate = key
                            callBridge(webView, mode, "setFrameRate('$key')")
                        },
                        onClose = { canvasOpen = false },
                    )
                }

                // 工具带按档位换词，全量档给「骨骼 / +肌肉 / +血管 / 全部」的递增加法。
                if (!immersive && mode != ViewMode.ONLINE) {
                    ToolBand(
                        mode = mode,
                        pointsOn = pointsOn,
                        xray = xray,
                        spin = spin,
                        sectionXray = sectionXray,
                        slicesOpen = slicesOpen,
                        viewOpen = viewOpen,
                        onPoints = {
                            val next = !pointsOn
                            pointsOn = next
                            webView?.evaluateJavascript(
                                "window.__anatomy && window.__anatomy.setPoints($next)", null,
                            )
                        },
                        onXray = {
                            val next = !xray
                            xray = next
                            webView?.evaluateJavascript(
                                "window.__anatomy && window.__anatomy.setXray($next)", null,
                            )
                        },
                        onSpin = {
                            val next = !spin
                            spin = next
                            webView?.evaluateJavascript(
                                "window.__anatomy && window.__anatomy.setSpin($next)", null,
                            )
                        },
                        onReset = {
                            webView?.evaluateJavascript(
                                "window.__anatomy && window.__anatomy.reset()", null,
                            )
                        },
                        onSkeleton = {
                            webView?.evaluateJavascript(
                                "window.__atlasControl && window.__atlasControl.skeletonOnly()", null,
                            )
                        },
                        onAddMuscle = {
                            webView?.evaluateJavascript(
                                "window.__atlasControl && window.__atlasControl.addSystem('肌肉')", null,
                            )
                        },
                        onAddVessel = {
                            webView?.evaluateJavascript(
                                "window.__atlasControl && window.__atlasControl.addSystem('动脉')", null,
                            )
                        },
                        onShowAll = {
                            webView?.evaluateJavascript(
                                "window.__atlasControl && window.__atlasControl.showAll()", null,
                            )
                        },
                        onSlices = { slicesOpen = !slicesOpen; viewOpen = false; canvasOpen = false },
                        onViews = { viewOpen = !viewOpen; slicesOpen = false; canvasOpen = false },
                        onSectionXray = {
                            val next = !sectionXray
                            sectionXray = next
                            callSection(webView, "setXray($next)")
                        },
                        onSectionReset = {
                            sliceY = 0f; sliceX = 0f; sliceZ = 0f
                            sectionView = "front"
                            callSection(webView, "reset()")
                            callSection(webView, "setView('front')")
                        },
                    )
                }

                // 右侧只留四枚圆钮：真机是六枚无字钮，六 tab 体系下减到这个数才不挤。
                if (!immersive) {
                    RailButtons(
                        spin = spin,
                        immersive = immersive,
                        canvasOpen = canvasOpen,
                        onReset = {
                            when (mode) {
                                ViewMode.OFFLINE_FULL -> webView?.evaluateJavascript(
                                    "window.__atlasControl && window.__atlasControl.reset()", null,
                                )
                                ViewMode.SECTION -> callSection(webView, "reset()")
                                ViewMode.OFFLINE_ACU -> webView?.evaluateJavascript(
                                    "window.__anatomy && window.__anatomy.reset()", null,
                                )
                                else -> aiHint = "在线档的旋转由页面手势控制"
                            }
                        },
                        onSpin = {
                            if (canvasTunable) {
                                val next = !spin
                                spin = next
                                callBridge(webView, mode, "setSpin($next)")
                            } else {
                                aiHint = "在线与全量档用手指转，点结构看名字"
                            }
                        },
                        onImmersive = { immersive = !immersive; canvasOpen = false },
                        onCanvas = { canvasOpen = !canvasOpen; slicesOpen = false; viewOpen = false },
                    )
                    if (!canvasOpen) {
                        AiBall(onClick = { aiHint = "AI 识图定位开发中，先把壳挂上" })
                    }
                }

                // 同一时刻全页只有这一处承载状态；工具带不隐藏也不位移。
                if (problem.isNotBlank()) {
                    ProblemCard(
                        onRetry = {
                            problem = ""
                            webView?.reload()
                        },
                        onFallback = {
                            problem = ""
                            modeName = ViewMode.OFFLINE_ACU.name
                            notice = "已切到离线穴位，这档一直能开"
                        },
                    )
                }

                if (immersive) {
                    ImmersiveExit(onClick = { immersive = false })
                }
                if (aiHint.isNotBlank()) {
                    HintBubble(aiHint)
                }
            }
        }
    }
}

/** 引导与提示的关闭状态记在本机，老用户第三次进页就不会再看见。 */
private class ViewerPrefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("viewer_ui", Context.MODE_PRIVATE)

    var tipsDismissed: Boolean
        get() = sp.getBoolean(KEY_TIPS, false)
        set(value) = sp.edit().putBoolean(KEY_TIPS, value).apply()

    var noticesDismissed: Boolean
        get() = sp.getBoolean(KEY_NOTICES, false)
        set(value) = sp.edit().putBoolean(KEY_NOTICES, value).apply()

    private companion object {
        const val KEY_TIPS = "tips_dismissed"
        const val KEY_NOTICES = "notices_dismissed"
    }
}

/** 四档互斥，等宽分段，末项不会再被屏幕边缘裁掉。 */
@Composable
private fun ModeSegments(current: ViewMode, onPick: (ViewMode) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ViewMode.entries.forEach { option ->
            FilterChip(
                selected = current == option,
                onClick = { onPick(option) },
                label = {
                    Text(
                        option.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** 一条半透明窄带贴在视口下缘，模型和它之间留出呼吸带。 */
@Composable
private fun BoxScope.ToolBand(
    mode: ViewMode,
    pointsOn: Boolean,
    xray: Boolean,
    spin: Boolean,
    sectionXray: Boolean,
    slicesOpen: Boolean,
    viewOpen: Boolean,
    onPoints: () -> Unit,
    onXray: () -> Unit,
    onSpin: () -> Unit,
    onReset: () -> Unit,
    onSkeleton: () -> Unit,
    onAddMuscle: () -> Unit,
    onAddVessel: () -> Unit,
    onShowAll: () -> Unit,
    onSlices: () -> Unit,
    onViews: () -> Unit,
    onSectionXray: () -> Unit,
    onSectionReset: () -> Unit,
) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                RoundedCornerShape(22.dp),
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (mode) {
            ViewMode.OFFLINE_FULL -> {
                ToolChip("骨骼", false, onSkeleton)
                ToolChip("+肌肉", false, onAddMuscle)
                ToolChip("+血管", false, onAddVessel)
                ToolChip("全部", false, onShowAll)
            }
            ViewMode.OFFLINE_ACU -> {
                ToolChip("穴位", pointsOn, onPoints)
                ToolChip("半透明", xray, onXray)
                ToolChip("旋转", spin, onSpin)
                ToolChip("复位", false, onReset)
            }
            ViewMode.SECTION -> {
                ToolChip("切面", slicesOpen, onSlices)
                ToolChip("视角", viewOpen, onViews)
                ToolChip("透视", sectionXray, onSectionXray)
                ToolChip("复位", false, onSectionReset)
            }
            else -> Unit
        }
    }
}

/** 选中态用实色填充加反色文字，跟模型高亮一眼分得开。 */
@Composable
private fun RowScope.ToolChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier.weight(1f),
    )
}

/** 右侧四枚圆钮，选中态实白填充反色字，不占流式高度。 */
@Composable
private fun BoxScope.RailButtons(
    spin: Boolean,
    immersive: Boolean,
    canvasOpen: Boolean,
    onReset: () -> Unit,
    onSpin: () -> Unit,
    onImmersive: () -> Unit,
    onCanvas: () -> Unit,
) {
    Column(
        Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 12.dp)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.46f),
                RoundedCornerShape(22.dp),
            )
            .padding(vertical = 8.dp, horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RailButton("复位", false, onReset)
        RailButton("自转", spin, onSpin)
        RailButton("全屏", immersive, onImmersive)
        RailButton("底色", canvasOpen, onCanvas)
    }
}

@Composable
private fun RailButton(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .size(40.dp)
            .background(bg, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}

/** 右下角 AI 球先做出壳，点击给一句短提示，不进菜单也不给二级页。 */
@Composable
private fun BoxScope.AiBall(onClick: () -> Unit) {
    Box(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = 150.dp)
            .size(56.dp)
            .background(MaterialTheme.colorScheme.tertiary, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "AI",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onTertiary,
        )
    }
}

/** 画布三段底色与 30/60/自动 帧率，全量档沿用上游底色并如实说明。 */
@Composable
private fun BoxScope.CanvasPanel(
    bgKey: String,
    frameRate: String,
    tunable: Boolean,
    onBg: (String) -> Unit,
    onFps: (String) -> Unit,
    onClose: () -> Unit,
) {
    Card(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 12.dp)
            .padding(bottom = 96.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        ),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("画布", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text(
                    "✕",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 6.dp),
                )
            }
            if (!tunable) {
                Text(
                    "在线与全量档沿用上游底色，剖面与穴位档可切墨 / 灰 / 纸。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            } else {
                Text(
                    "底色",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                OptionRow(
                    listOf("墨" to "ink", "灰" to "gray", "纸" to "paper"),
                    bgKey, onBg,
                )
                Text(
                    "帧率",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                OptionRow(
                    listOf("自动" to "auto", "30" to "30", "60" to "60"),
                    frameRate, onFps,
                )
            }
        }
    }
}

@Composable
private fun OptionRow(
    options: List<Pair<String, String>>,
    current: String,
    onPick: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (label, key) ->
            FilterChip(
                selected = current == key,
                onClick = { onPick(key) },
                label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** 文字标签切轴，一次只露一根滑杆；三轴数值都留着，切轴不丢位置。 */
@Composable
private fun BoxScope.SlicePanel(
    axis: String,
    y: Float, x: Float, z: Float,
    onAxis: (String) -> Unit,
    onValue: (Float) -> Unit,
    onReset: () -> Unit,
) {
    val value = when (axis) { "y" -> y; "x" -> x; else -> z }
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 10.dp)
            .padding(bottom = 68.dp)
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        OptionRow(
            listOf("横断" to "y", "矢状" to "x", "冠状" to "z"),
            axis, onAxis,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Slider(
                value = value,
                onValueChange = onValue,
                valueRange = 0f..1f,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.width(36.dp),
            )
        }
        OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
            Text("三面复位")
        }
    }
}

@Composable
private fun BoxScope.ViewPanel(current: String, onPick: (String) -> Unit) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 68.dp)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                RoundedCornerShape(20.dp),
            )
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf("正面" to "front", "俯视" to "top", "侧面" to "side").forEach { (label, key) ->
            FilterChip(
                selected = current == key,
                onClick = { onPick(key) },
                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            )
        }
    }
}

/** 错误只有这一张卡：一句人话、两个明确出路，不出现英文异常名。 */
@Composable
private fun BoxScope.ProblemCard(onRetry: () -> Unit, onFallback: () -> Unit) {
    Card(
        Modifier
            .align(Alignment.Center)
            .padding(horizontal = 28.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        ),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("模型没加载出来", style = MaterialTheme.typography.titleMedium)
            Text(
                "这档的几何还没准备好，重一次就好；也可以先用离线穴位看着。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onRetry, modifier = Modifier.weight(1f)) { Text("重新加载") }
                OutlinedButton(onClick = onFallback, modifier = Modifier.weight(1f)) {
                    Text("用离线穴位")
                }
            }
        }
    }
}

/** 顶部胶囊带「不再提醒」，点一次就永久收起，错误卡不受影响。 */
@Composable
private fun BoxScope.NoticePill(text: String, onDismissForever: () -> Unit) {
    Row(
        Modifier
            .align(Alignment.TopCenter)
            .padding(top = 10.dp)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            "不再提醒",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onDismissForever),
        )
    }
}

/** 首次进 3D 教一次高级手势，卡片浮在画布上、下方留呼吸带。 */
@Composable
private fun BoxScope.TipsCard(onClose: () -> Unit) {
    Card(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 16.dp)
            .padding(bottom = 74.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        ),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("小技巧", style = MaterialTheme.typography.labelMedium)
                Text(
                    "双击任意结构，即可将它设为旋转中心；单指转、双指缩放。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            Text(
                "✕",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 6.dp),
            )
        }
    }
}

@Composable
private fun BoxScope.ImmersiveExit(onClick: () -> Unit) {
    Text(
        "退出全屏",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 16.dp, bottom = 24.dp)
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun BoxScope.HintBubble(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 220.dp)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

private fun callSection(webView: WebView?, call: String) {
    webView?.evaluateJavascript("window.__section && window.__section.$call", null)
}

/** 等页面把桥挂出来再应用偏好，切档回来不会把上一次选的底色丢掉。 */
private fun applyCanvasPrefs(webView: WebView?, bg: String, fps: String) {
    webView?.evaluateJavascript(
        """
        (function () {
          var n = 0;
          (function tick() {
            var o = window.__section || window.__anatomy;
            if (o && o.setBackground && o.setFrameRate) {
              o.setBackground('$bg'); o.setFrameRate('$fps'); return;
            }
            if (++n < 24) setTimeout(tick, 300);
          })();
        })();
        """.trimIndent(),
        null,
    )
}

/** 剖面与穴位两档共用同一套底色、帧率、自转接口；全量档不硬改上游画布。 */
private fun callBridge(webView: WebView?, mode: ViewMode, call: String) {
    val obj = when (mode) {
        ViewMode.SECTION -> "window.__section"
        ViewMode.OFFLINE_ACU -> "window.__anatomy"
        else -> return
    }
    webView?.evaluateJavascript("$obj && $obj.$call", null)
}

private fun hasNetwork(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) } ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
