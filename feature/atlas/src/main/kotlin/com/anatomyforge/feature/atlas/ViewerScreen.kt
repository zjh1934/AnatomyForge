@file:OptIn(ExperimentalMaterial3Api::class)

package com.anatomyforge.feature.atlas

import android.content.Context
import android.os.SystemClock
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.anatomyforge.logging.AppLog
import com.anatomyforge.render.AnatomyWebView
import com.anatomyforge.render.ViewMode
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.height

/** Material3 NavigationBar 带文字标签的默认高度；浮层底栏之上留一条固定净空。 */
private val BottomNavHeight = 80.dp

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
fun ViewerScreen(sectionBookmark: String = "") {
    val context = LocalContext.current
    val prefs = remember { ViewerPrefs(context) }
    val atlasViewModel: AtlasViewModel = hiltViewModel()
    val scope = rememberCoroutineScope()
    // 装包里的那份永远能开，一进 3D 页先落这里；在线站是可选的一档。
    var modeName by rememberSaveable { mutableStateOf(ViewMode.OFFLINE_FULL.name) }
    val mode = ViewMode.entries.first { it.name == modeName }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var problem by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf("") }
    var stage by rememberSaveable { mutableStateOf("preparing") }
    var veilVisible by remember { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }
    val status = loadStatusLines()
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
    var bgKey by rememberSaveable { mutableStateOf("paper") }
    var frameRate by rememberSaveable { mutableStateOf("auto") }
    var aiHint by remember { mutableStateOf("") }
    var aiOpen by rememberSaveable { mutableStateOf(false) }
    var aiText by rememberSaveable { mutableStateOf("") }
    var pendingAiQuery by rememberSaveable { mutableStateOf("") }
    var bookmarkDraft by rememberSaveable { mutableStateOf("") }
    var bookmarkWords by rememberSaveable { mutableStateOf("") }
    var pendingBookmark by rememberSaveable { mutableStateOf("") }
    var imagingIndex by rememberSaveable { mutableIntStateOf(0) }
    // 滑 96 层每帧都回调，200ms 且层号变了才落一行，日志不被自己的调试事件冲掉。
    val sliceThrottleMs = 200L
    var lastSliceAt by remember { mutableStateOf(0L) }
    var lastSliceIdx by remember { mutableStateOf(-1) }
    var lastCutAt by remember { mutableStateOf(0L) }
    var imagingRegion by rememberSaveable { mutableStateOf("头颈") }
    var imagingWorldY by rememberSaveable { mutableFloatStateOf(1.84f) }
    var imagingT by rememberSaveable { mutableFloatStateOf(0f) }
    var pendingSectionT by rememberSaveable { mutableFloatStateOf(-1f) }
    var pendingImagingIndex by rememberSaveable { mutableIntStateOf(-1) }
    var windowOpen by rememberSaveable { mutableStateOf(false) }
    var windowKey by rememberSaveable { mutableStateOf("standard") }
    var crosshairOn by rememberSaveable { mutableStateOf(false) }
    var invertOn by rememberSaveable { mutableStateOf(false) }
    var sourceOpen by rememberSaveable { mutableStateOf(false) }
    var imagingNotice by remember { mutableStateOf(!prefs.imagingNoticeDismissed) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchText by rememberSaveable { mutableStateOf("") }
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
        windowOpen = false
        sourceOpen = false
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

    // 影像选好层，点「对照 3D」：等剖面桥挂出来，把同一个 t 交给横断切面。
    LaunchedEffect(mode, webView, pendingSectionT) {
        val t = pendingSectionT
        if (mode != ViewMode.SECTION || t < 0f || webView == null) return@LaunchedEffect
        waitForBridge(webView, "__section", "setSlice('y', $t)")
        sliceY = t
        activeAxis = "y"
        pendingSectionT = -1f
        notice = "已对照第 ${imagingIndex + 1} 层，横断面切到同一高度"
    }

    // 剖面拖好横断切面，点「看这层影像」：t 乘层数反查最近一张 CT。
    LaunchedEffect(mode, webView, pendingImagingIndex) {
        val i = pendingImagingIndex
        if (mode != ViewMode.IMAGING || i < 0 || webView == null) return@LaunchedEffect
        waitForBridge(webView, "__imaging", "goto($i)")
        pendingImagingIndex = -1
    }

    // 说一个名字就定位：先落到剖面档，等页面桥挂出来再把词送进去。
    LaunchedEffect(mode, webView, pendingAiQuery) {
        val q = pendingAiQuery
        if (mode != ViewMode.SECTION || q.isBlank() || webView == null) return@LaunchedEffect
        waitForBridge(webView, "__section", "focusByName(${org.json.JSONObject.quote(q)})")
        notice = "在剖面里找「$q」，橙框标出位置"
        pendingAiQuery = ""
    }

    // 收藏页点一条剖面书签：回到剖面档，把当时那一层连同相机一起还原。
    LaunchedEffect(sectionBookmark) {
        if (sectionBookmark.isBlank()) return@LaunchedEffect
        modeName = ViewMode.SECTION.name
        pendingBookmark = sectionBookmark
    }
    LaunchedEffect(mode, webView, pendingBookmark) {
        val payload = pendingBookmark
        if (mode != ViewMode.SECTION || payload.isBlank() || webView == null) return@LaunchedEffect
        waitForBridge(
            webView, "__section",
            "restoreBookmark(${org.json.JSONObject.quote(payload)})",
        )
        notice = "已回到存下来的那一层"
        pendingBookmark = ""
    }

    LaunchedEffect(stage) {
        slow = false
        veilVisible = false
        if (stage == "ready" || stage == "failed") return@LaunchedEffect
        kotlinx.coroutines.delay(220)
        veilVisible = true
        kotlinx.coroutines.delay(status.slowAfterMs)
        if (stage != "ready") slow = true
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

    // 3D 页自己处理状态栏与底栏净空，内层 Scaffold 不再二次压画布。
    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { _ ->
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                AnatomyWebView(
                    mode = mode,
                    modifier = Modifier.fillMaxSize(),
                    onReady = { webView = it },
                    onFallbackToOffline = {
                        modeName = ViewMode.OFFLINE_FULL.name
                        notice = "在线站没连上，已经回到装包里的人体，照常能点"
                    },
                    onProblem = { problem = it },
                    onStage = { stage = it },
                    onFallbackToAcu = {
                        modeName = ViewMode.OFFLINE_ACU.name
                        notice = "全量这档没打开，先换到穴位图，这档一直能开"
                    },
                    onSliceChanged = { payload ->
                        runCatching {
                            val j = org.json.JSONObject(payload)
                            val idx = j.getInt("index")
                            val t = j.getDouble("t").toFloat()
                            imagingIndex = idx
                            imagingRegion = j.getString("region")
                            imagingWorldY = j.getDouble("worldY").toFloat()
                            imagingT = t
                            val now = SystemClock.elapsedRealtime()
                            if (idx != lastSliceIdx && now - lastSliceAt >= sliceThrottleMs) {
                                lastSliceIdx = idx
                                lastSliceAt = now
                                AppLog.event("slice-index", "OK", page = "影像对照",
                                    detail = "index=$idx t=$t")
                            }
                        }.onFailure {
                            AppLog.event("slice-index", "BAD_JSON", page = "影像对照",
                                detail = "len=${payload.length}")
                        }
                    },
                    onSectionEvent = { kind, payload ->
                        if (kind == "section-bookmark") {
                            bookmarkDraft = payload
                            bookmarkWords = ""
                        } else if (kind == "favorite" || kind == "acu-favorite" ||
                            kind == "img-favorite"
                        ) {
                            val text = runCatching {
                                val j = org.json.JSONObject(payload)
                                val label = when (kind) {
                                    "favorite" -> {
                                        val head = j.optString("title").ifBlank { "结构" } +
                                            " " + j.optString("en")
                                        val first = j.optString("body").lineSequence()
                                            .drop(1).firstOrNull().orEmpty()
                                        if (first.isBlank()) head else "$head｜$first"
                                    }
                                    "img-favorite" -> {
                                        val layer = j.optInt("index", -1) + 1
                                        "第 $layer/96 层影像"
                                    }
                                    else -> j.optString("text").lineSequence().firstOrNull().orEmpty()
                                }
                                label.ifBlank { "收藏" }
                            }.getOrDefault("收藏")
                            scope.launch {
                                atlasViewModel.saveSectionBookmark(
                                    "FAV:${System.currentTimeMillis()}", text,
                                )
                            }
                            notice = "$text 存进收藏了"
                        } else if (kind == "search-miss") {
                            notice = "没找到这个名字，换个叫法试试；穴位名去「穴位」档"
                        }
                    },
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
                            .statusBarsPadding()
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
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastCutAt >= sliceThrottleMs) {
                                lastCutAt = now
                                AppLog.event("cut", "OK", page = "三轴剖面",
                                    detail = "op=drag axis=$activeAxis v=$value")
                            }
                        },
                        onReset = {
                            sliceY = 0f; sliceX = 0f; sliceZ = 0f
                            callSection(webView, "reset()")
                            AppLog.event("cut", "OK", page = "三轴剖面",
                                detail = "op=reset axis=$activeAxis v=0.0")
                        },
                        onToImaging = {
                            val i = (sliceY * 95f + 0.5f).toInt().coerceIn(0, 95)
                            pendingImagingIndex = i
                            modeName = ViewMode.IMAGING.name
                            notice = ""
                            AppLog.event("cross-view", "TO_IMAGING", page = "三轴剖面", detail = "index=$i")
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

                if (!immersive && mode == ViewMode.IMAGING && windowOpen && problem.isBlank()) {
                    WindowPanel(windowKey) { key ->
                        windowKey = key
                        webView?.evaluateJavascript(
                            "window.__imaging && window.__imaging.setPreset('$key')", null,
                        )
                    }
                }
                if (!immersive && mode == ViewMode.IMAGING && sourceOpen) {
                    SourceCard(onClose = { sourceOpen = false })
                }
                if (!immersive && mode == ViewMode.IMAGING && imagingNotice &&
                    problem.isBlank() && !windowOpen && !sourceOpen
                ) {
                    ImagingNoticeCard(onClose = {
                        imagingNotice = false
                        prefs.imagingNoticeDismissed = true
                    })
                }

                // 影像档自己一条工具带：窗位预设、反色、对照 3D、复位。
                if (!immersive && mode == ViewMode.IMAGING) {
                    ImagingToolBand(
                        windowOpen = windowOpen,
                        onWindow = { windowOpen = !windowOpen; sourceOpen = false },
                        onInvert = {
                            val next = !invertOn
                            invertOn = next
                            webView?.evaluateJavascript(
                                "window.__imaging && window.__imaging.setInvert($next)", null,
                            )
                        },
                        onToSection = {
                            pendingSectionT = imagingT
                            modeName = ViewMode.SECTION.name
                            notice = ""
                            AppLog.event("cross-view", "TO_SECTION", page = "影像对照", detail = "t=$imagingT")
                        },
                        onReset = {
                            windowKey = "standard"
                            webView?.evaluateJavascript(
                                "window.__imaging && window.__imaging.reset()", null,
                            )
                        },
                    )
                } else if (!immersive && mode != ViewMode.ONLINE) {
                    // 工具带按档位换词，全量档给「骨骼 / +肌肉 / +血管 / 全部」的递增加法。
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

                // 全量档接回上游自己的搜索：Compose 给入口，网页做匹配与飞镜头。
                if (!immersive && mode == ViewMode.OFFLINE_FULL) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 10.dp, end = 12.dp)
                            .background(
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable(onClickLabel = "查找结构") { searchOpen = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            "查找",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }

                if (searchOpen && !immersive) {
                    SearchPanel(
                        text = searchText,
                        onText = { searchText = it },
                        onClose = { searchOpen = false },
                        onGo = { q ->
                            searchOpen = false
                            webView?.evaluateJavascript(
                                "window.__afSearch && window.__afSearch(" +
                                    org.json.JSONObject.quote(q) + ")",
                                null,
                            )
                        },
                        onSystem = { zh, count ->
                            searchOpen = false
                            webView?.evaluateJavascript(
                                "window.__afSystem && window.__afSystem(" +
                                    org.json.JSONObject.quote(zh) + ")",
                                null,
                            )
                            notice = status.systemBrowse
                                .replace("{system}", zh)
                                .replace("{count}", count.toString())
                        },
                    )
                }

                // 档位贴在视口顶端，画在模型上面；不再单独占一行把画布压矮。
                if (!immersive) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 6.dp)
                            .background(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                RoundedCornerShape(14.dp),
                            ),
                    ) {
                        ModeSegments(mode) { option ->
                            modeName = option.name
                            notice = status.modeOpen[option.name].orEmpty()
                            stage = "preparing"
                        }
                    }
                }

                // 右侧只留四枚圆钮：真机是六枚无字钮，六 tab 体系下减到这个数才不挤。
                if (!immersive) {
                    RailButtons(
                        imaging = mode == ViewMode.IMAGING,
                        spin = if (mode == ViewMode.IMAGING) crosshairOn else spin,
                        gestureEnabled = canvasTunable || mode == ViewMode.SECTION ||
                            mode == ViewMode.IMAGING,
                        immersive = immersive,
                        canvasOpen = if (mode == ViewMode.IMAGING) sourceOpen else canvasOpen,
                        onReset = {
                            when (mode) {
                                ViewMode.IMAGING -> webView?.evaluateJavascript(
                                    "window.__imaging && window.__imaging.reset()", null,
                                )
                                ViewMode.OFFLINE_FULL -> webView?.evaluateJavascript(
                                    "window.__atlasControl && window.__atlasControl.reset()", null,
                                )
                                ViewMode.SECTION -> callSection(webView, "reset()")
                                ViewMode.OFFLINE_ACU -> webView?.evaluateJavascript(
                                    "window.__anatomy && window.__anatomy.reset()", null,
                                )
                                else -> Unit
                            }
                        },
                        onSpin = {
                            if (mode == ViewMode.IMAGING) {
                                val next = !crosshairOn
                                crosshairOn = next
                                webView?.evaluateJavascript(
                                    "window.__imaging && window.__imaging.setCrosshair($next)", null,
                                )
                            } else if (canvasTunable) {
                                val next = !spin
                                spin = next
                                callBridge(webView, mode, "setSpin($next)")
                            }
                        },
                        onImmersive = {
                            immersive = !immersive
                            canvasOpen = false
                            sourceOpen = false
                        },
                        onCanvas = {
                            if (mode == ViewMode.IMAGING) {
                                sourceOpen = !sourceOpen
                                windowOpen = false
                            } else {
                                canvasOpen = !canvasOpen
                                slicesOpen = false
                                viewOpen = false
                            }
                        },
                    )
                    if (!canvasOpen && !sourceOpen) {
                        AiBall(onClick = { aiOpen = true; aiText = "" })
                    }
                }

                if (aiOpen && problem.isBlank()) {
                    AiLocatePanel(
                        text = aiText,
                        onText = { aiText = it },
                        onClose = { aiOpen = false },
                        onGo = { q ->
                            aiOpen = false
                            when (mode) {
                                ViewMode.SECTION -> {
                                    pendingAiQuery = q
                                }
                                ViewMode.OFFLINE_FULL -> webView?.evaluateJavascript(
                                    "window.__afSearch && window.__afSearch(" +
                                        org.json.JSONObject.quote(q) + ")", null,
                                )
                                else -> aiHint =
                                    "说名字定位在剖面档；穴位名直接在「穴位」档点"
                            }
                        },
                    )
                }

                if (bookmarkDraft.isNotBlank() && problem.isBlank()) {
                    BookmarkPanel(
                        words = bookmarkWords,
                        onWords = { bookmarkWords = it },
                        onClose = { bookmarkDraft = "" },
                        onSave = {
                            val line = buildSectionBookmark(bookmarkDraft, bookmarkWords)
                            scope.launch {
                                atlasViewModel.saveSectionBookmark(
                                    "SEC:${System.currentTimeMillis()}", line,
                                )
                            }
                            bookmarkDraft = ""
                            notice = "这一层连同一句话存进收藏了"
                        },
                    )
                }

                // 装载时先给一句人话；模型好了就收，工具带不隐藏也不位移。
                if (problem.isBlank() && stage != "ready" && veilVisible &&
                    status.stages.isNotEmpty()
                ) {
                    LoadingVeil(status, stage, slow) {
                        modeName = ViewMode.OFFLINE_ACU.name
                        notice = "先切到穴位，这边好了会自己亮起来"
                    }
                }

                // 同一时刻全页只有这一处承载状态；工具带不隐藏也不位移。
                if (problem.isNotBlank()) {
                    ProblemCard(
                        status = status,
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

    var imagingNoticeDismissed: Boolean
        get() = sp.getBoolean(KEY_IMAGING_NOTICE, false)
        set(value) = sp.edit().putBoolean(KEY_IMAGING_NOTICE, value).apply()

    private companion object {
        const val KEY_TIPS = "tips_dismissed"
        const val KEY_NOTICES = "notices_dismissed"
        const val KEY_IMAGING_NOTICE = "imaging_notice_dismissed"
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

/** 一条半透明窄带贴在视口下缘，所有档位共用这一层外壳。 */
@Composable
private fun BoxScope.ToolShell(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(
                start = 10.dp,
                end = 10.dp,
                top = 10.dp,
                bottom = BottomNavHeight + 10.dp,
            )
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** 影像档四枚按钮：窗位、反色、对照 3D、复位。 */
@Composable
private fun BoxScope.ImagingToolBand(
    windowOpen: Boolean,
    onWindow: () -> Unit,
    onInvert: () -> Unit,
    onToSection: () -> Unit,
    onReset: () -> Unit,
) {
    ToolShell {
        ToolChip("窗位", windowOpen, onWindow)
        ToolChip("反色", false, onInvert)
        ToolChip("对照 3D", false, onToSection)
        ToolChip("复位", false, onReset)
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
    ToolShell {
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
    imaging: Boolean,
    spin: Boolean,
    gestureEnabled: Boolean,
    immersive: Boolean,
    canvasOpen: Boolean,
    onReset: () -> Unit,
    onSpin: () -> Unit,
    onImmersive: () -> Unit,
    onCanvas: () -> Unit,
) {
    val labels = if (imaging) listOf("复位", "十字", "全屏", "来源")
    else listOf("复位", "自转", "全屏", "底色")
    Column(
        Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 12.dp)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.46f),
                RoundedCornerShape(16.dp),
            )
            .padding(vertical = 8.dp, horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RailButton(labels[0], false, gestureEnabled, onReset)
        RailButton(labels[1], spin, gestureEnabled, onSpin)
        RailButton(labels[2], immersive, true, onImmersive)
        RailButton(labels[3], canvasOpen, true, onCanvas)
    }
}

@Composable
private fun RailButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val bg = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        selected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .background(bg, CircleShape)
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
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
            .navigationBarsPadding()
            .padding(end = 12.dp, bottom = BottomNavHeight + 96.dp)
            .sizeIn(minWidth = 48.dp, minHeight = 56.dp)
            .background(MaterialTheme.colorScheme.tertiary, CircleShape)
            .clickable(onClickLabel = "问 AI", onClick = onClick),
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
            .navigationBarsPadding()
            .padding(horizontal = 12.dp)
            .padding(bottom = BottomNavHeight + 96.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("画布", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text(
                    "✕",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClickLabel = "关闭", onClick = onClose).padding(horizontal = 6.dp),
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
    onToImaging: () -> Unit,
) {
    val value = when (axis) { "y" -> y; "x" -> x; else -> z }
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp)
            .padding(bottom = BottomNavHeight + 68.dp)
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                RoundedCornerShape(16.dp),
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
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedButton(onClick = onReset, modifier = Modifier.weight(1f)) {
                Text("三面复位")
            }
            Button(onClick = onToImaging, modifier = Modifier.weight(1f)) {
                Text("看这层影像")
            }
        }
    }
}

@Composable
private fun BoxScope.ViewPanel(current: String, onPick: (String) -> Unit) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = BottomNavHeight + 68.dp)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                RoundedCornerShape(16.dp),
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

/** 状态话术一处维护：形状学自 3DBody 资源表，文案全是咱自己的。 */
private data class StatusLines(
    val stages: Map<String, Pair<String, String>>,
    val slowAfterMs: Long,
    val slowTitle: String,
    val slowHint: String,
    val failedTitle: String,
    val failedHint: String,
    val retry: String,
    val fallback: String,
    val slowExit: String,
    val modeOpen: Map<String, String>,
    val systemBrowse: String,
)

private fun emptyStatusLines() = StatusLines(
    emptyMap(), 8000L, "", "", "", "", "重一次", "先看穴位图", "先切穴位档",
    emptyMap(), "",
)

@Composable
private fun loadStatusLines(): StatusLines {
    val context = LocalContext.current
    return remember {
        runCatching {
            val text = context.assets.open("anatomy/statusLines.json")
                .bufferedReader().use { it.readText() }
            val j = org.json.JSONObject(text)
            val st = j.getJSONObject("stages")
            fun line(k: String) = st.getJSONObject(k).getString("title") to
                st.getJSONObject(k).getString("hint")
            val slow = j.getJSONObject("slow")
            val failed = j.getJSONObject("failed")
            val act = j.getJSONObject("actions")
            val mo = j.getJSONObject("modeOpen")
            StatusLines(
                stages = listOf("preparing", "assembling", "ready").associateWith { line(it) },
                slowAfterMs = slow.getLong("afterMs"),
                slowTitle = slow.getString("title"),
                slowHint = slow.getString("hint"),
                failedTitle = failed.getString("title"),
                failedHint = failed.getString("hint"),
                retry = act.getString("retry"),
                fallback = act.getString("fallback"),
                slowExit = act.getString("slowExit"),
                modeOpen = (0 until mo.length()).associate { i ->
                    val k = mo.names().getString(i)
                    k to mo.getString(k)
                },
                systemBrowse = j.getString("systemBrowse"),
            )
        }.getOrDefault(emptyStatusLines())
    }
}

/** 装载浮层：超过 220ms 才出现，久等给一条能直接点的出路。 */
@Composable
private fun BoxScope.LoadingVeil(
    status: StatusLines,
    stage: String,
    slow: Boolean,
    onExit: () -> Unit,
) {
    val line = status.stages[stage] ?: status.stages["preparing"] ?: ("" to "")
    val title = if (slow) status.slowTitle else line.first
    val hint = if (slow) status.slowHint else line.second
    Card(
        Modifier
            .align(Alignment.Center)
            .padding(horizontal = 32.dp)
            .fillMaxWidth(0.86f),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(
                Modifier.size(28.dp),
                strokeWidth = 3.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (hint.isNotBlank()) {
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (slow) {
                OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                    Text(status.slowExit)
                }
            }
        }
    }
}

/** 错误只有这一张卡：标题与出路都读话术表，一句人话、两个明确动作。 */
@Composable
private fun BoxScope.ProblemCard(
    status: StatusLines,
    onRetry: () -> Unit,
    onFallback: () -> Unit,
) {
    Card(
        Modifier
            .align(Alignment.Center)
            .padding(horizontal = 28.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(status.failedTitle, style = MaterialTheme.typography.titleMedium)
            Text(
                status.failedHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onRetry, modifier = Modifier.weight(1f)) {
                    Text(status.retry)
                }
                OutlinedButton(onClick = onFallback, modifier = Modifier.weight(1f)) {
                    Text(status.fallback)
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
            .statusBarsPadding()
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
            modifier = Modifier.clickable(onClickLabel = "不再提示", onClick = onDismissForever),
        )
    }
}

/** 首次进 3D 教一次高级手势，卡片浮在画布上、下方留呼吸带。 */
@Composable
private fun BoxScope.TipsCard(onClose: () -> Unit) {
    Card(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = BottomNavHeight + 74.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        ),
        shape = RoundedCornerShape(16.dp),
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
                modifier = Modifier.clickable(onClickLabel = "关闭", onClick = onClose).padding(horizontal = 6.dp),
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
            .navigationBarsPadding()
            .padding(start = 16.dp, bottom = BottomNavHeight + 24.dp)
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
            .clickable(onClickLabel = "打开切面", onClick = onClick)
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
            .navigationBarsPadding()
            .padding(bottom = BottomNavHeight + 220.dp)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** 窗位预设：四档作用在当前这张 8 位教学切片上，点开才浮出来。 */
@Composable
private fun BoxScope.WindowPanel(current: String, onPick: (String) -> Unit) {
    Card(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp)
            .padding(bottom = BottomNavHeight + 96.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text("窗宽窗位", style = MaterialTheme.typography.labelMedium)
            Text(
                "按组织选一档，作用在当前这张教学切片",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 3.dp),
            )
            OptionRow(
                listOf(
                    "标准" to "standard", "软组织" to "soft",
                    "肺" to "lung", "骨" to "bone",
                ),
                current, onPick,
            )
        }
    }
}

/** 来源与许可：把数据名、许可、署名和教学用途写清楚，断网也能看。 */
@Composable
private fun BoxScope.SourceCard(onClose: () -> Unit) {
    Card(
        Modifier
            .align(Alignment.Center)
            .padding(horizontal = 20.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "影像来源与许可",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "✕",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClickLabel = "关闭", onClick = onClose).padding(horizontal = 6.dp),
                )
            }
            SourceLine("数据", "Visible Human Project 男性轴位 CT，1mm 层距")
            SourceLine("提供", "U.S. National Library of Medicine")
            SourceLine("许可", "NLM Terms and Conditions（2019 年 7 月起）")
            SourceLine("署名", "Courtesy of the U.S. National Library of Medicine")
            SourceLine("改编", "每约 19.5mm 抽一层；12bit 灰度按全局窗映射成 8bit PNG")
            SourceLine("用途", "解剖教学与自学，不作诊断依据")
            Text(
                "data.lhncbc.nlm.nih.gov/public/Visible-Human/Male-Images",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun SourceLine(key: String, value: String) {
    Row(Modifier.padding(top = 7.dp)) {
        Text(
            key,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(38.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 首次进影像档说清教学用途，✕ 点过就记住，版本升级也不会反复弹。 */
@Composable
private fun BoxScope.ImagingNoticeCard(onClose: () -> Unit) {
    Card(
        Modifier
            .align(Alignment.TopCenter)
            .padding(start = 16.dp, top = 58.dp, end = 16.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("影像说明", style = MaterialTheme.typography.labelMedium)
                Text(
                    "本页取自公开教学数据集，用于解剖层面对照，不构成诊疗意见；影像已去标识化，与真实就诊记录无关。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            Text(
                "✕",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable(onClickLabel = "关闭", onClick = onClose).padding(horizontal = 6.dp),
            )
        }
    }
}

/** 等目标页面的桥挂出来再执行调用，切档时页面脚本还在装载也稳。 */
private fun waitForBridge(webView: WebView?, obj: String, call: String) {
    webView?.evaluateJavascript(
        """
        (function () {
          var n = 0;
          (function tick() {
            var o = window.$obj;
            if (o) { o.$call; return; }
            if (++n < 30) setTimeout(tick, 250);
          })();
        })();
        """.trimIndent(),
        null,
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

/** 说一个结构名或口语叫法，剖面档把镜头推过去；输入不出手机。 */
@Composable
private fun BoxScope.AiLocatePanel(
    text: String,
    onText: (String) -> Unit,
    onClose: () -> Unit,
    onGo: (String) -> Unit,
) {
    Card(
        Modifier.align(Alignment.Center).padding(horizontal = 20.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "说个名字，模型转过去",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "✕",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClickLabel = "关闭", onClick = onClose).padding(horizontal = 6.dp),
                )
            }
            Text(
                "标准名、英文术语和口语叫法都认；定位后橙框标出结构，卡片给一段教学说明。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            OutlinedTextField(
                value = text,
                onValueChange = onText,
                singleLine = true,
                label = { Text("结构名或口语叫法") },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("股骨", "心脏", "大胯骨").forEach { word ->
                    FilterChip(
                        selected = false,
                        onClick = { onText(word) },
                        label = { Text(word, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { if (text.isNotBlank()) onGo(text.trim()) },
                    modifier = Modifier.weight(1f),
                ) { Text("定位") }
                OutlinedButton(onClick = onClose) { Text("收起") }
            }
            Text(
                "定位全程在手机里完成，输入内容不上传。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** 断面点「存这一层」后，给这一层留一句话，收藏页里随时能回来。 */
@Composable
private fun BoxScope.BookmarkPanel(
    words: String,
    onWords: (String) -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    Card(
        Modifier.align(Alignment.Center).padding(horizontal = 20.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "给这一层留句话",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "✕",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClickLabel = "关闭", onClick = onClose).padding(horizontal = 6.dp),
                )
            }
            Text(
                "切面、层位、旋转中心和相机一起存下来，收藏页点一下就回到这一层。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            OutlinedTextField(
                value = words,
                onValueChange = onWords,
                minLines = 2,
                label = { Text("这一层看到什么") },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onSave, modifier = Modifier.weight(1f)) { Text("存进收藏") }
                OutlinedButton(onClick = onClose) { Text("收起") }
            }
        }
    }
}

/** 一条剖面书签就是收藏表里的一行，八个字段用竖线隔开，导出日志也能读。 */
private fun buildSectionBookmark(payload: String, words: String): String {
    val j = org.json.JSONObject(payload)
    fun triple(key: String): String {
        val a = j.optJSONArray(key) ?: return "0,0,0"
        return (0 until a.length()).joinToString(",") { i -> a.optDouble(i, 0.0).toString() }
    }
    val clean = words.trim().replace('|', '／').replace('\n', ' ').ifEmpty { "这一层" }
    return listOf(
        clean,
        j.optString("zh").ifEmpty { "断面" },
        j.optString("label").ifEmpty { "横断面" },
        j.optString("axis", "y"),
        j.optDouble("t", 0.0).toString(),
        triple("target"),
        triple("camera"),
        j.optString("fma"),
    ).joinToString("|")
}

/** 系统分类卡：名称、颜色、顺序与结构数都从随包 systems.json 读，一处维护。 */
private data class SystemCard(
    val id: String, val zh: String, val color: String,
    val order: Int, val count: Int,
)

@Composable
private fun loadSystemCards(): List<SystemCard> {
    val context = LocalContext.current
    return remember {
        runCatching {
            val text = context.assets.open("anatomy/systems.json")
                .bufferedReader().use { it.readText() }
            val arr = org.json.JSONObject(text).getJSONArray("systems")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SystemCard(
                    o.getString("id"), o.getString("zh"), o.getString("color"),
                    o.getInt("order"), o.getInt("count"),
                )
            }.sortedBy { it.order }
        }.getOrDefault(emptyList())
    }
}

/** 全量档的查找入口：文字交给上游搜索，分类卡按系统直接切显隐，都在网页里。 */
@Composable
private fun BoxScope.SearchPanel(
    text: String,
    onText: (String) -> Unit,
    onClose: () -> Unit,
    onGo: (String) -> Unit,
    onSystem: (String, Int) -> Unit,
) {
    val cards = loadSystemCards()
    Box(
        Modifier
            .align(Alignment.Center)
            .fillMaxWidth(0.88f)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("查找结构", style = MaterialTheme.typography.titleMedium)
            Text(
                "中文名、英文名、口语叫法都行，例如「股骨」「大胯骨」「heart」",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = text,
                onValueChange = onText,
                singleLine = true,
                placeholder = { Text("输入结构名") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { if (text.isNotBlank()) onGo(text.trim()) },
                    modifier = Modifier.weight(1f),
                ) { Text("定位") }
                OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                    Text("收起")
                }
            }
            if (cards.isNotEmpty()) {
                Text("按系统浏览", style = MaterialTheme.typography.labelLarge)
                Text(
                    "点一下只看这一系统，数字是这一类的结构数",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 224.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cards.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { c ->
                                Row(
                                    Modifier
                                        .weight(1f)
                                        .background(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable(onClickLabel = "只看${c.zh}") {
                                            onSystem(c.zh, c.count)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .size(10.dp)
                                            .background(
                                                Color(android.graphics.Color.parseColor(c.color)),
                                                RoundedCornerShape(10.dp),
                                            ),
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            c.zh,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                        Text(
                                            "${c.count} 个",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            repeat(3 - row.size) {
                                Box(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
