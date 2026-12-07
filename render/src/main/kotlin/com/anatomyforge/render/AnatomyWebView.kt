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
import java.io.ByteArrayInputStream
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

/**
 * 页面把渲染状态回传给 Android，写进按天分片的运行日志。
 * 只报事件名与数值，网页正文一律不进日志：中文整句会被脱敏规则整行丢弃，
 * 最该看到的报错反而消失。CT 层位与断面书签另送给界面层。
 */
private class WebDiagnostics(
    private val modeLabel: () -> String,
    private val onSliceChanged: (String) -> Unit,
    private val onSectionEvent: (String, String) -> Unit,
    private val onStage: (String) -> Unit,
) {
    @JavascriptInterface
    fun report(kind: String, message: String) {
        val page = modeLabel()
        when (kind) {
            "render-ready" -> {
                AppLog.event("render-ready", "OK", page = page, detail = message)
                onStage("ready")
            }
            "webgl-error", "error", "asset-error" ->
                AppLog.event("render-fail", kind.uppercase(), page = page, detail = "len=${message.length}")
            "warn" -> AppLog.event("web-warn", "WARN", page = page, detail = "len=${message.length}")
            // 翻层事件统一由界面层节流后记一条，这里不再叠同义行。
            "slice-change" -> onSliceChanged(message)
            // 下面这组有专门的事件行，别再走兜底叠一条同义 web-event。
            "section-bookmark", "ai-locate", "ai-miss",
            "bookmark-restored", "skeleton-anchor",
            "hover-name" -> AppLog.event("hover-name", "OK", page = page,
                detail = "len=" + message.length)
            "structure-detail", "favorite", "acu-favorite",
            "system-browse",
            "img-favorite", "search-miss" -> Unit
            else -> AppLog.event("web-event", "OK", page = page, detail = "kind=$kind")
        }
        if (kind == "section-bookmark" || kind == "ai-locate" ||
            kind == "ai-miss" || kind == "bookmark-restored" || kind == "skeleton-anchor" ||
            kind == "structure-detail" || kind == "favorite" ||
            kind == "system-browse" ||
            kind == "acu-favorite" || kind == "img-favorite" || kind == "search-miss"
        ) {
            AppLog.event(kind, "OK", page = page, detail = "len=${message.length}")
            onSectionEvent(kind, message)
        }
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
 * 系统分类卡：上游每个系统按钮都带「只看X」的 title，点一下就是它自己的
 * 分层显隐。Compose 读随包 systems.json 画色卡，经这里派发，逻辑仍在上游。
 */
private const val ATLAS_SYSTEM_JS = """
(function () {
  if (window.__afSystem) return;
  window.__afSystem = function (zh) {
    var b = document.querySelector('button[title="只看' + zh + '"]');
    if (!b) {
      var all = Array.from(document.querySelectorAll('button[title^="只看"]'));
      b = all.find(function (x) {
        return (x.getAttribute('title') || '').indexOf(zh) >= 0;
      });
    }
    if (!b) return 'NO_BUTTON';
    // 体表那层外壳默认收起，只在分类卡点「体表」时放回来。
    window.__afShowSurface = (zh === '体表');
    var sc = window.__afScene;
    if (sc && sc.__afSurfaces) {
      for (var i = 0; i < sc.__afSurfaces.length; i++) {
        sc.__afSurfaces[i].visible = window.__afShowSurface;
      }
    }
    b.click();
    if (window.__diag) window.__diag.report('system-browse',
      JSON.stringify({ zh: zh, title: b.getAttribute('title') }));
    return 'OK';
  };
})();
"""

/**
 * 点中结构后贴底的中文信息条。默认只给一条窄条：中文大名、系统、侧别、
 * 收藏和「展开」；点开才把部位、实测、功能、临床、配对、归入逐行铺开。
 * 上游英文标题整行收起，中文主名由 ATLAS_SEARCH_JS 插进 detail-header。
 * 条贴在工具带上沿，人体胸腹头颈都留着，上游 React 逻辑照常跑。
 */
private const val ATLAS_DETAIL_CSS = """
(function () {
  if (document.getElementById('__af_detail_css')) return;
  var s = document.createElement('style');
  s.id = '__af_detail_css';
  s.textContent = '.detail-sheet.detail-sheet{'
    + 'position:fixed !important;inset:auto !important;left:12px !important;'
    + 'right:12px !important;bottom:170px !important;top:auto !important;'
    + 'width:auto !important;max-width:none !important;min-width:0 !important;'
    + 'height:auto !important;max-height:none !important;margin:0 !important;'
    + 'border:1px solid #D6D0C4 !important;border-radius:18px !important;'
    + 'background:#FFFDF8 !important;color:#12151C !important;'
    + 'box-shadow:0 8px 26px rgba(18,21,28,.18) !important;'
    + 'transform:none !important;opacity:1 !important;transition:none !important;'
    + 'backdrop-filter:none !important;overflow:hidden !important;'
    + 'display:flex !important;flex-direction:column !important;z-index:60 !important}'
    + '.detail-sheet .structure-title{display:none !important}'
    + '.detail-sheet .detail-header{position:relative !important;'
    + 'padding:12px 56px 34px 14px !important}'
    + '.detail-sheet .detail-header .eyebrow{font-size:11px !important;'
    + 'color:#7A756C !important}'
    + '.detail-sheet #__afName{font-size:19px;font-weight:700;color:#12151C;'
    + 'line-height:1.3;margin:3px 0 0}'
    + '.detail-sheet #__afMeta{font-size:12px;color:#7A756C;margin-top:3px}'
    + '.detail-sheet #__afMore{position:absolute;right:14px;bottom:10px;'
    + 'border:0;background:#EDE9DF;color:#0E4C92;border-radius:10px;'
    + 'padding:6px 12px;font:12px system-ui,sans-serif;cursor:pointer}'
    + '.detail-sheet.__af-collapsed .detail-scroll,'
    + '.detail-sheet.__af-collapsed .detail-actions,'
    + '.detail-sheet.__af-collapsed .context-note{display:none !important}'
    + '.detail-sheet .detail-scroll{overflow-y:auto !important;'
    + 'max-height:30vh !important;padding:0 14px 8px !important}'
    + '.detail-sheet .structure-description{color:#12151C !important;'
    + 'font-size:13px !important;line-height:1.6 !important}'
    + '.detail-sheet .__af-lines{margin:0}'
    + '.detail-sheet .__af-line{margin:0 0 4px;font-size:13px;'
    + 'line-height:1.55;color:#3E454F}'
    + '.detail-sheet .__af-title{display:none !important}'
    + '.detail-sheet .context-note{display:block;font-size:10px;'
    + 'color:#7A756C;padding:0 14px 8px !important}'
    + '.detail-sheet .source-link{display:none !important}'
    + '.detail-sheet .sr-only{display:none !important}'
    + '.detail-sheet .member-list{display:none !important}'
    + '.detail-sheet .member-list button{min-height:40px !important}'
    + '.detail-sheet .detail-actions{padding:6px 14px 10px !important;'
    + 'flex-wrap:wrap !important;gap:6px !important}'
    + '.detail-sheet .detail-actions button{min-height:40px !important;'
    + 'font-size:12px !important}';
  (document.head || document.documentElement).appendChild(s);
})();
"""

/**
 * 上游站自带三套 HUD、一进来就弹的整屏「来源与范围」说明层和左上角
 * 大标题。只加一层 display:none，不删 DOM、不用 opacity/visibility——
 * 那两种写法遮罩看不见却还吃全屏触摸，3D 能转不能点。
 * ATLAS_CONTROL_JS 靠文字查节点再 click，display:none 之后照样点得到。
 * 选择器逐个在 app/src/main/assets/assets/index-CJL16EO1.css 与
 * index-BiGiH7CN.js 里核过；.scene 本身 inset:0 铺满，不动它。
 */
private const val ATLAS_HIDE_CSS = """
(function () {
  if (document.getElementById('__af_hide')) return;
  var s = document.createElement('style');
  s.id = '__af_hide';
  s.textContent = '.layers-panel,.view-controls,.bottom-dock,.scene-caption,'
    + '.layer-presets,.dock-layers,.dock-reset,.status-dot,'
    + 'div[data-slot="sheet-overlay"],.about-sheet,.about-copy,'
    + 'header.identity,footer.studio-footer{display:none !important}';
  (document.head || document.documentElement).appendChild(s);
})();
"""

/**
 * 上游是原生 Three r159，scene / camera / controls 全关在组件闭包里，window
 * 上没有句柄。但 WebGLRenderer 与 Scene 构造末尾都会按 Three 官方 devtools
 * 协议向 __THREE_DEVTOOLS__ 派 observe（index-BiGiH7CN.js 偏移 833535 / 835481
 * 逐字可核）。借它拿 renderer，hook 实例方法 render(scene,camera)，首帧就能
 * 同时握住 scene 与 camera，上游源码与产物都不用动。
 *
 * 地面组逐字取自业务段偏移 889300：CircleGeometry(30,96) 大圆盘、
 * CylinderGeometry(.68,.7,.028,100) 台面、两圈 RingGeometry，都是
 * rotation.x=-PI/2 或 y<0 的水平件。藏掉它们，脚下不再有灰影。
 * camera.zoom 走投影矩阵，Raycaster 拾取共用同一矩阵，点骨头不会偏；
 * 画布铺满后按 760 基线回退倍率，高屏不切头、矮屏保持 1.55；
 * 上一版给 canvas 派合成滚轮会把相机推到距目标 0.07，钻进半径 30 的盘里，
 * 正是图 3 那块深灰大饼的成因，整段撤掉。
 */
/**
 * 手指按住模型先给一个小名字，抬手才把详情卡交给上游。
 *
 * 命中算法照抄上游 human-atlas 的 K：把每个 part 的包围盒投成屏幕矩形，
 * 取「指针到矩形边距 + 到中心距离 * 0.025」最小的那个。相机与 Vector3
 * 由 ATLAS_BOOTSTRAP 在 render 里借出，合并几何不用 faceIndex 反查。
 * 点/拖分离也照上游 PointerTap 的 12px 触屏阈值，再加 110ms 静止与
 * 300ms 抬手上限：按住不动才浮名，一划就收，抬手让上游自己弹卡。
 */
private const val ATLAS_HOVER_JS = """
(function () {
  if (window.__afHover) return;
  window.__afHover = 1;
  var HOLD_MS = 110, MOVE_PX = 12, TAP_MS = 300, NEAR_PX = 70, HIT_PX = 26;
  var canvas = document.querySelector('canvas');
  if (!canvas) return;
  canvas.style.touchAction = 'none';
  canvas.addEventListener('contextmenu', function (e) { e.preventDefault(); });

  var tip = document.createElement('div');
  tip.id = '__afTip';
  tip.setAttribute('role', 'tooltip');
  tip.hidden = true;
  tip.style.cssText = 'position:fixed;z-index:55;pointer-events:none;max-width:220px;'
    + 'padding:8px 12px;border-radius:10px;background:#FFFDF8;color:#12151C;'
    + 'box-shadow:0 2px 10px rgba(18,21,28,.18);'
    + 'font:14px/1.35 system-ui,-apple-system,sans-serif;';
  var main = document.createElement('div');
  main.style.fontWeight = '600';
  var sub = document.createElement('div');
  sub.style.cssText = 'font-size:11px;color:#7A756C;margin-top:2px;';
  tip.appendChild(main);
  tip.appendChild(sub);
  document.body.appendChild(tip);

  var PARTS = [], IDX = {};
  Promise.all([
    fetch('/models/atlas.json').then(function (r) { return r.json(); }),
    fetch('/models/structureIndex.json').then(function (r) { return r.json(); }),
  ]).then(function (a) {
    PARTS = a[0].parts;
    IDX = a[1];
  }).catch(function () { PARTS = []; });

  function hide() { tip.hidden = true; }

  function cleanZh(z) {
    return z && !/[A-Za-z]/.test(z) && z.length >= 2 ? z : '';
  }

  function pick(x, y) {
    var cam = window.__afCamera, v = window.__afVec;
    if (!cam || !v || !v.project || PARTS.length === 0) return null;
    var W = canvas.clientWidth, H = canvas.clientHeight;
    var near = [];
    for (var i = 0; i < PARTS.length; i++) {
      var b = PARTS[i].bounds;
      v.set((b[0][0] + b[1][0]) / 2, (b[0][1] + b[1][1]) / 2,
            (b[0][2] + b[1][2]) / 2).project(cam);
      var cx = (v.x + 1) * W / 2, cy = (1 - v.y) * H / 2;
      if (Math.hypot(cx - x, cy - y) <= NEAR_PX) near.push({ i: i, cx: cx, cy: cy });
    }
    var best = -1, score = 1e9;
    for (var k = 0; k < near.length; k++) {
      var n = near[k], b2 = PARTS[n.i].bounds;
      var l = 1e9, r = -1e9, t = 1e9, bt = -1e9;
      for (var c = 0; c < 8; c++) {
        v.set(c & 1 ? b2[1][0] : b2[0][0],
              c & 2 ? b2[1][1] : b2[0][1],
              c & 4 ? b2[1][2] : b2[0][2]).project(cam);
        var sx = (v.x + 1) * W / 2, sy = (1 - v.y) * H / 2;
        if (sx < l) l = sx;
        if (sx > r) r = sx;
        if (sy < t) t = sy;
        if (sy > bt) bt = sy;
      }
      var dx = Math.max(l - x, 0, x - r), dy = Math.max(t - y, 0, y - bt);
      var raw = Math.hypot(dx, dy);
      if (raw > HIT_PX) continue;
      var d = raw + Math.hypot(n.cx - x, n.cy - y) * 0.025;
      if (d < score) { score = d; best = n.i; }
    }
    if (best < 0) return null;
    var p = PARTS[best], info = IDX[p.conceptId] || {};
    var zh = cleanZh(info.z);
    return {
      id: p.id, fma: p.conceptId,
      name: zh || info.e || p.name,
      sys: info.s || '',
      zh: zh,
    };
  }

  function show(x, y) {
    var hit = pick(x, y);
    if (!hit) return;
    main.textContent = hit.name;
    sub.textContent = hit.sys ? hit.sys + ' · 松手看详情' : '松手看详情';
    tip.style.left = Math.max(8, Math.min(x + 14, canvas.clientWidth - 232)) + 'px';
    tip.style.top = Math.max(8, Math.min(y + 18, canvas.clientHeight - 70)) + 'px';
    tip.hidden = false;
    if (window.__diag) {
      window.__diag.report('hover-name', JSON.stringify({
        fma: hit.fma, sys: hit.sys, len: hit.name.length,
      }));
    }
  }

  var down = null, timer = null, active = {};
  function cancel() {
    if (timer) clearTimeout(timer);
    timer = null;
    down = null;
    hide();
  }
  canvas.addEventListener('pointerdown', function (e) {
    active[e.pointerId] = 1;
    if (Object.keys(active).length > 1) { cancel(); return; }
    hide();
    down = { id: e.pointerId, x: e.clientX, y: e.clientY, t: Date.now() };
    var sx = e.clientX, sy = e.clientY;
    timer = setTimeout(function () {
      if (!down) return;
      show(sx, sy);
    }, HOLD_MS);
  });
  canvas.addEventListener('pointermove', function (e) {
    if (!down || e.pointerId !== down.id) return;
    if (Math.hypot(e.clientX - down.x, e.clientY - down.y) > MOVE_PX) cancel();
  });
  canvas.addEventListener('pointerup', function (e) {
    delete active[e.pointerId];
    if (down && e.pointerId === down.id) {
      var quick = Date.now() - down.t <= TAP_MS;
      var still = Math.hypot(e.clientX - down.x, e.clientY - down.y) <= MOVE_PX;
      // 快而稳的这一下留给上游弹详情卡，浮名自己收掉。
      if (quick && still) hide();
    }
    cancel();
  });
  canvas.addEventListener('pointercancel', function (e) {
    delete active[e.pointerId];
    cancel();
  });
})();
"""

private const val ATLAS_BOOTSTRAP = """<script>
(function () {
  if (window.__afBoot) return;
  window.__afBoot = 1;
  function isFloor(o) {
    if (!o.isMesh || !o.geometry) return false;
    var g = o.geometry, p = g.parameters || {}, t = g.type || '';
    var flat = Math.abs(o.rotation.x + Math.PI / 2) < 1e-3;
    return (t === 'CircleGeometry' && p.radius >= 20)
        || (t === 'RingGeometry' && flat)
        || (t === 'CylinderGeometry' && o.position.y < 0 && p.height < 0.1);
  }
  window.__THREE_DEVTOOLS__ = {
    dispatchEvent: function (e) {
      var r = e && e.detail;
      if (!r || typeof r.render !== 'function' || r.__afHooked) return;
      r.__afHooked = 1;
      var orig = r.render;
      r.render = function (scene, camera) {
        if (scene && scene.traverse) {
          if (!scene.__afFloors) {
            var list = [];
            scene.traverse(function (o) { if (isFloor(o)) list.push(o); });
            scene.__afFloors = list;
            window.__afFloorHidden = list.length;
          }
          var f = scene.__afFloors;
          for (var i = 0; i < f.length; i++) f[i].visible = false;
          window.__afBootOK = 1;
          window.__afScene = scene;
          // 上游把「体表」画成 0.1 透明的外轮廓，桌面端给整体外形定位用；
          // 手机放大后成了一圈灰白影子。默认收起，分类卡点「体表」再打开。
          if (!scene.__afSurfaces || !scene.__afSurfaces.length) {
            var surf = [];
            scene.traverse(function (o) {
              if (o.isMesh && o.material && o.material.transparent &&
                  Math.abs((o.material.opacity == null ? 1 : o.material.opacity) - 0.1) < 1e-6) {
                surf.push(o);
              }
            });
            scene.__afSurfaces = surf;
            window.__afSurfaceCount = surf.length;
          }
          var showSurface = !!window.__afShowSurface;
          for (var j = 0; j < scene.__afSurfaces.length; j++) {
            scene.__afSurfaces[j].visible = showSurface;
          }
        }
        if (camera && camera.isPerspectiveCamera) {
          window.__afCamera = camera;
          if (!window.__afVec) window.__afVec = camera.position.clone();
          var c = document.querySelector('canvas');
          var h = c && c.clientHeight ? c.clientHeight : 760;
          var z = Math.max(1.28, Math.min(1.55, 1.55 * 760 / h));
          if (Math.abs(camera.zoom - z) > 0.01) {
            camera.zoom = z;
            camera.updateProjectionMatrix();
          }
        }
        return orig.call(this, scene, camera);
      };
    }
  };
})();
</script>"""

/**
 * 离线全量档的「查找结构」。上游 human-atlas 自己就有搜索框、匹配、选中、
 * 飞镜头和中文详情卡（.detail-sheet），0.9.16 藏 HUD 时把入口一起收掉了。
 * 这里不重写搜索，只把上游那条链重新接通：点它自己的按钮、用原生 setter
 * 改受控 input 的值、派发 input 事件、点第一个候选项。中文名先过别名表，
 * 因为上游 3432 个概念按英文 FMA 名过滤，输「股骨」它一个都不认。
 * 详情卡出现时挂一枚收藏钮，事件经 __diag 回界面层写 Room。
 */
/**
 * 离线全量档的「查找结构」与「点中结构后的信息卡」。
 *
 * 上游 human-atlas 的详情卡正文写在「系统」上：2234 个结构共用一段
 * 系统概览。点股骨弹这段，跟点的那根没关系。
 * 这版不读那段正文，按详情卡里的 FMA 编号查随包的 structureIndex.json，
 * 用图谱自己的数据拼几行：中文名与侧别、部位、实测跨度、左右配对、
 * 归入的解剖分类、包含的子结构；96 条人工词条命中时再补功能与临床联系。
 * 搜索与手指点模型都走同一张卡，收藏页存的也是这些内容，不存套话。
 *
 * 卡片位置与星标样式在 ATLAS_DETAIL_CSS；上游「单独看这个结构」按钮保留。
 */
private const val ATLAS_SEARCH_JS = """
(function () {
  if (window.__afSearch) return;
  var IDX = null;
  fetch('/models/structureIndex.json').then(function (r) {
    if (!r.ok) throw Error('no index');
    return r.json();
  }).then(function (j) {
    IDX = j;
    var s = document.querySelector('.detail-sheet');
    if (s) { s.removeAttribute('data-af-fma'); render(s); }
  }).catch(function () { IDX = {}; });

  function report(kind, obj) {
    if (window.__diag) window.__diag.report(kind, JSON.stringify(obj));
  }
  function text(n) { return n ? (n.textContent || '').trim() : ''; }
  function esc(v) {
    return String(v).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }
  function linesFor(sheet) {
    var all = (sheet.textContent || '').trim();
    var m = all.match(/FMA[0-9]{3,8}/);
    var key = m ? m[0] : '';
    var d = IDX && key ? IDX[key] : null;
    var en = text(sheet.querySelector('.structure-title'))
      || text(sheet.querySelector('[data-slot="sheet-title"]'));
    var ey = text(sheet.querySelector('.detail-header .eyebrow'));
    var q = window.__afLastQuery || '';
    var typed = /[^\x00-\x7F]/.test(q) ? q : '';
    var L = [];
    if (d) {
      var head = d.z || typed || '这个结构';
      L.push(head + (d.s ? ' · ' + d.s : (ey ? ' · ' + ey : ''))
        + (d.sd && d.sd !== '中线' ? ' · ' + d.sd : ''));
      if (d.r) L.push('部位：' + d.r);
      if (d.ln) L.push('实测：上下跨度约 ' + d.ln + ' 厘米');
      if (d.f) L.push('功能：' + d.f);
      if (d.c) L.push('临床：' + d.c);
      if (d.p) L.push('配对：' + d.p);
      if (d.g && d.g.length) L.push('归入：' + d.g.join(' → '));
      if (d.m && d.m.length) L.push('包含：' + d.m.join('、'));
      return { title: head, en: en, body: L.join('\n'), fma: key,
               lines: L, sys: d.s || ey, side: d.sd || '', auto: !d.f };
    }
    // 索引没到或没命中时只给中文，卡片不读上游页里的英文正文。
    L.push(typed || '这个结构');
    L.push('这块的信息还在补全，先看系统和部位');
    return { title: typed || '这个结构', en: en, body: L.join('\n'),
             fma: key, lines: L, sys: '人体', side: '', auto: true, noIndex: true };
  }
  function render(sheet) {
    if (!sheet) return;
    var all = (sheet.textContent || '').trim();
    var m = all.match(/FMA[0-9]{3,8}/);
    var key = m ? m[0] : '';
    if (sheet.getAttribute('data-af-fma') === key
        && sheet.querySelector('#__afFav')
        && sheet.querySelector('#__afName')
        && sheet.querySelector('.structure-description.__af-box')) return;
    var info = linesFor(sheet);
    var desc = sheet.querySelector('.structure-description');
    if (desc) {
      var box = document.createElement('div');
      box.className = 'structure-description __af-box';
      var html = '<div class="__af-lines">';
      for (var i = 0; i < info.lines.length; i++) {
        html += '<p class="__af-line' + (i === 0 ? ' __af-title' : '') + '">'
          + esc(info.lines[i]) + '</p>';
      }
      box.innerHTML = html + '</div>';
      desc.parentNode.replaceChild(box, desc);
    }
    var note = sheet.querySelector('.context-note');
    if (note) note.textContent = info.auto
      ? '按解剖分类自动生成 · 结构源自原始解剖数据'
      : '中文词条 + 解剖分类 · 结构源自原始解剖数据';
    var header = sheet.querySelector('.detail-header');
    var metaText = (info.sys || '人体')
      + (info.side && info.side !== '中线' ? ' · ' + info.side : '');
    if (header && !sheet.querySelector('#__afName')) {
      var name = document.createElement('div');
      name.id = '__afName';
      name.textContent = info.title;
      header.appendChild(name);
      var meta = document.createElement('div');
      meta.id = '__afMeta';
      meta.textContent = metaText;
      header.appendChild(meta);
      var more = document.createElement('button');
      more.id = '__afMore';
      more.type = 'button';
      more.textContent = '展开 ∨';
      more.onclick = function (e) {
        e.stopPropagation();
        var open = !sheet.classList.toggle('__af-collapsed');
        more.textContent = open ? '收起 ∧' : '展开 ∨';
      };
      header.appendChild(more);
      sheet.classList.add('__af-collapsed');
    } else if (header) {
      var curName = header.querySelector('#__afName');
      if (curName) curName.textContent = info.title;
      var curMeta = header.querySelector('#__afMeta');
      if (curMeta) curMeta.textContent = metaText;
    }
    if (header && !sheet.querySelector('#__afFav')) {
      var b = document.createElement('button');
      b.id = '__afFav';
      b.type = 'button';
      b.textContent = '☆';
      b.setAttribute('aria-label', '收藏这个结构');
      b.setAttribute('style', 'position:absolute;right:10px;top:10px;width:40px;'
        + 'height:40px;border:0;border-radius:14px;background:#0E4C92;'
        + 'color:#FFFDF8;font-size:20px;line-height:40px;font-family:inherit;cursor:pointer');
      b.onclick = function (e) {
        e.stopPropagation();
        report('favorite', info);
        b.textContent = '★';
        b.disabled = true;
      };
      header.appendChild(b);
    }
    // 上游卡片里还散着英文编号、子结构名和关闭提示，整块收起来只留中文。
    var nodes = sheet.querySelectorAll('*');
    for (var ni = 0; ni < nodes.length; ni++) {
      var el = nodes[ni];
      if (el.childElementCount || el.classList.contains('__af-line') ||
          el.id === '__afName' || el.id === '__afMeta' ||
          el.id === '__afMore' || el.id === '__afFav') continue;
      var t = (el.textContent || '').trim();
      if (t && /^[A-Za-z0-9 .:_\-]+$/.test(t)) el.style.display = 'none';
    }
    sheet.setAttribute('data-af-fma', key);
    report('structure-detail', info);
  }
  var mo = new MutationObserver(function () {
    render(document.querySelector('.detail-sheet'));
  });
  mo.observe(document.body, { childList: true, subtree: true, characterData: true });

  var ZH = {
    "颅骨": "Skull",
    "下颌骨": "Mandible",
    "脊柱": "Vertebral column",
    "肱骨": "Humerus",
    "桡骨": "Radius",
    "股骨": "Femur",
    "三角肌": "Deltoid",
    "股四头肌": "Quadriceps femoris",
    "口腔": "Oral cavity",
    "食管": "Esophagus",
    "胃": "Stomach",
    "肝": "Liver",
    "胆囊": "Gallbladder",
    "胰腺": "Pancreas",
    "小肠": "Small intestine",
    "大肠": "Large intestine",
    "鼻腔": "Nasal cavity",
    "咽": "Pharynx",
    "喉": "Larynx",
    "气管": "Trachea",
    "支气管": "Bronchus",
    "肺": "Lung",
    "肺泡": "Pulmonary alveolus",
    "胸膜": "Pleura",
    "心脏": "Heart",
    "左心室": "Left ventricle",
    "主动脉": "Aorta",
    "冠状动脉": "Coronary artery",
    "上腔静脉": "Superior vena cava",
    "颈动脉": "Carotid artery",
    "脾": "Spleen",
    "毛细血管": "Capillary",
    "肾": "Kidney",
    "肾单位": "Nephron",
    "输尿管": "Ureter",
    "膀胱": "Urinary bladder",
    "尿道": "Urethra",
    "肾盂": "Renal pelvis",
    "肾上腺": "Adrenal gland",
    "肾动脉": "Renal artery",
    "大脑": "Cerebrum",
    "小脑": "Cerebellum",
    "脑干": "Brainstem",
    "脊髓": "Spinal cord",
    "脊神经": "Spinal nerve",
    "坐骨神经": "Sciatic nerve",
    "迷走神经": "Vagus nerve",
    "脑脊膜": "Meninges",
    "垂体": "Pituitary gland",
    "甲状腺": "Thyroid gland",
    "甲状旁腺": "Parathyroid gland",
    "胰岛": "Pancreatic islet",
    "肾上腺皮质": "Adrenal cortex",
    "松果体": "Pineal gland",
    "胸腺": "Thymus",
    "下丘脑": "Hypothalamus",
    "睾丸": "Testis",
    "卵巢": "Ovary",
    "子宫": "Uterus",
    "输卵管": "Uterine tube",
    "前列腺": "Prostate",
    "阴道": "Vagina",
    "乳腺": "Mammary gland",
    "阴囊": "Scrotum",
    "眼球": "Eyeball",
    "视网膜": "Retina",
    "耳": "Ear",
    "耳蜗": "Cochlea",
    "前庭": "Vestibule",
    "嗅上皮": "Olfactory epithelium",
    "味蕾": "Taste bud",
    "视神经": "Optic nerve",
    "淋巴结": "Lymph node",
    "胸导管": "Thoracic duct",
    "扁桃体": "Tonsil",
    "骨髓": "Bone marrow",
    "阑尾": "Vermiform appendix",
    "派尔集合淋巴结": "Peyer's patches",
    "乳糜池": "Cisterna chyli",
    "淋巴管": "Lymphatic vessel",
    "皮肤": "Skin",
    "表皮": "Epidermis",
    "真皮": "Dermis",
    "汗腺": "Sweat gland",
    "毛囊": "Hair follicle",
    "皮脂腺": "Sebaceous gland",
    "指甲": "Nail",
    "皮下组织": "Subcutaneous tissue",
    "腹膜": "Peritoneum",
    "大网膜": "Greater omentum",
    "小网膜": "Lesser omentum",
    "肠系膜": "Mesentery",
    "网膜囊": "Omental bursa",
    "直肠子宫陷凹": "Rectouterine pouch",
    "纵隔": "Mediastinum",
    "腹膜后隙": "Retroperitoneal space",
    "大胯骨": "Femur",
    "大腿骨": "Femur",
    "膝盖骨": "Patella",
    "脑子": "Brain",
    "脑": "Brain",
    "心": "Heart",
    "骨头": "Skeleton",
    "脊椎": "Vertebral column",
  };

  var setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
  window.__afSearch = function (q) {
    q = (q || '').trim();
    if (!q) return 'EMPTY';
    window.__afLastQuery = q;
    var btn = document.querySelector('button[aria-label="搜索解剖结构"]');
    if (!btn) { report('search-miss', { q: q, why: 'NO_BUTTON' }); return 'NO_BUTTON'; }
    btn.click();
    setTimeout(function () {
      var inp = document.querySelector('input[aria-label="搜索已命名解剖结构"]');
      if (!inp) { report('search-miss', { q: q, why: 'NO_INPUT' }); return; }
      function type(v) {
        setter.call(inp, v);
        inp.dispatchEvent(new Event('input', { bubbles: true }));
      }
      function opts() { return document.querySelectorAll('[role="option"]'); }
      type(q);
      setTimeout(function () {
        if (!opts().length && ZH[q]) type(ZH[q]);
        function pickFirst(tries) {
          var first = opts()[0];
          if (!first) {
            if (tries < 5) setTimeout(function () { pickFirst(tries + 1); }, 400);
            else report('search-miss', { q: q, why: 'NO_OPTION' });
            return;
          }
          first.click();
          // 详情卡一出现，MutationObserver 会按 FMA 编号拼出信息卡。
          setTimeout(function () {
            var s = document.querySelector('.detail-sheet');
            if (s) render(s);
            else report('search-miss', { q: q, why: 'NO_DETAIL' });
          }, 600);
        }
        setTimeout(function () { pickFirst(0); }, 300);
      }, 300);
    }, 280);
    return 'PENDING';
  };
})();
"""

/**
 * 穴位与影像两档原先点完卡片什么也留不下。这里只加一枚浮动按钮，
 * 读当前卡片文字或影像层号，经同一个 __diag 出口回界面层写 Room。
 * 剖面档已有「存这一层」与书签面板，不重复挂。
 */
private const val VIEWER_FAVORITE_JS = """
(function () {
  if (window.__afFavFloat) return;
  window.__afFavFloat = 1;
  var b = document.createElement('button');
  b.id = '__afFavFloat';
  b.type = 'button';
  b.textContent = '☆ 存进收藏';
  b.setAttribute('style', 'position:fixed;left:12px;top:64px;z-index:60;'
    + 'min-height:44px;padding:8px 16px;border:0;border-radius:14px;'
    + 'background:#0E4C92;color:#FFFDF8;font-size:15px;font-family:inherit;cursor:pointer');
  b.onclick = function () {
    var card = document.querySelector('#card');
    var text = card ? (card.textContent || '').trim().slice(0, 240) : '';
    var state = (window.__imaging && window.__imaging.getState)
      ? window.__imaging.getState() : null;
    var index = state && typeof state.index === 'number' ? state.index : -1;
    if (window.__diag) window.__diag.report(state ? 'img-favorite' : 'acu-favorite',
      JSON.stringify({ text: text, index: index }));
    b.textContent = '★ 已存进收藏';
    setTimeout(function () { b.textContent = '☆ 存进收藏'; }, 1800);
  };
  (document.body || document.documentElement).appendChild(b);
})();
"""

/** 穴位 / 剖面 / 影像三档只收掉手势提示，状态文字留着报加载结果。 */
private const val VIEWER_HIDE_HINT_CSS = """
(function () {
  if (document.getElementById('__af_hint')) return;
  var s = document.createElement('style');
  s.id = '__af_hint';
  s.textContent = '#hint{display:none !important}';
  (document.head || document.documentElement).appendChild(s);
})();
"""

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
  var c0 = null;
  function probe() {
    var c = document.querySelector('canvas'), gl = null, err = '';
    c0 = c;
    try { gl = c && (c.getContext('webgl2') || c.getContext('webgl')); }
    catch (e) { err = ' exc=' + e.name; }
    var info = 'canvas=' + !!c + ' gl=' + !!gl +
      ' w=' + (c ? c.clientWidth : 0) + ' h=' + (c ? c.clientHeight : 0) + err;
    if (gl) { window.__diag && window.__diag.report('render-ready', info); return true; }
    return false;
  }
  var tries = 0;
  (function tick() {
    if (probe()) return;
    tries += 1;
    if (tries < 4) setTimeout(tick, 2500);
    else window.__diag && window.__diag.report('webgl-error',
      'canvas=' + !!c0 + ' gl=false tries=' + tries);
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
    onStage: (String) -> Unit = {},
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
    val stageCallback = rememberUpdatedState(onStage)
    // 网络不存快照：每个事件行写当时的 net，wifi 后面跟 offline 就是切换现场。
    var lastViewKey by remember { mutableStateOf("") }
    // page-loaded 的去重放进 WebViewClient 实例：渲染进程重建后新实例初值 -1，
    // 新现场的第一条 onPageFinished 一定留得下来，不会被旧 vid 吃掉。

    val assetLoader = remember {
        WebViewAssetLoader.Builder()
            .setDomain(ASSET_HOST)
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(appContext))
            .build()
    }
    val diagnostics = remember {
        WebDiagnostics(
            { currentMode.label },
            { sliceCallback.value(it) },
            { kind, payload -> sectionCallback.value(kind, payload) },
            { stageCallback.value(it) },
        )
    }

    // mode 与 WebView 实例任一变化都算一次新现场，用 key 收住 Compose 重组重复触发。
    LaunchedEffect(mode, webView, renderGeneration) {
        val view = webView ?: return@LaunchedEffect
        val key = "${mode.name}#$renderGeneration"
        if (key == lastViewKey) return@LaunchedEffect
        lastViewKey = key
        currentMode = mode
        progress = 0
        fallbackFired = false
        onProblem("")
        stageCallback.value("preparing")
        val url = when (mode) {
            ViewMode.ONLINE -> ATLAS_URL
            ViewMode.OFFLINE_FULL -> OFFLINE_FULL_URL
            ViewMode.OFFLINE_ACU -> OFFLINE_ACU_URL
            ViewMode.SECTION -> SECTION_URL
            ViewMode.IMAGING -> IMAGING_URL
        }
        val reason = if (renderGeneration == 0) "mode-${mode.name}" else "rebuild-$renderGeneration"
        AppLog.newView(reason, page = mode.label)
        AppLog.event("mode-open", "OK", page = mode.label, detail = "host=${hostOf(url)}")
        view.loadUrl(url)
    }

    fun fallBack() {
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
                        private var pageLoadedVid = -1

                        override fun shouldInterceptRequest(
                            view: WebView, request: WebResourceRequest,
                        ): WebResourceResponse? {
                            val response = assetLoader.shouldInterceptRequest(request.url)
                                ?: return null
                            // 旧缓存里可能留着上一版索引，本机资产每次都重新校验。
                            val headers = (response.responseHeaders ?: mutableMapOf()).toMutableMap()
                            headers["Cache-Control"] = "no-cache"
                            // bootstrap 必须早于 renderer 构造，onPageFinished 太晚；
                            // 借官方 AssetsPathHandler 的响应，把一小段 script 插进
                            // 主文档 head，产物文件一行不改。
                            if (currentMode == ViewMode.OFFLINE_FULL &&
                                request.isForMainFrame &&
                                request.url.host == ASSET_HOST &&
                                request.url.path?.endsWith("index.html") == true
                            ) {
                                val html = response.data?.readBytes()?.toString(Charsets.UTF_8)
                                if (html != null && html.contains("</head>", ignoreCase = true)) {
                                    // 插在 charset 声明之后、module script 之前：inline
                                    // 同步脚本一定先于 defer 的 module 跑，renderer
                                    // 构造时 __THREE_DEVTOOLS__ 已经就位。
                                    val patched = if (html.contains("<meta charset=\"UTF-8\"/>")) {
                                        html.replaceFirst(
                                            "<meta charset=\"UTF-8\"/>",
                                            "<meta charset=\"UTF-8\"/>" + ATLAS_BOOTSTRAP,
                                        )
                                    } else {
                                        html.replaceFirst(
                                            "</head>", ATLAS_BOOTSTRAP + "</head>",
                                            ignoreCase = true,
                                        )
                                    }
                                    return WebResourceResponse(
                                        response.mimeType, response.encoding,
                                        response.statusCode, response.reasonPhrase,
                                        headers, ByteArrayInputStream(patched.toByteArray(Charsets.UTF_8)),
                                    )
                                }
                            }
                            response.responseHeaders = headers
                            return response
                        }

                        override fun onRenderProcessGone(
                            view: WebView, detail: android.webkit.RenderProcessGoneDetail,
                        ): Boolean {
                            AppLog.event(
                                "webview-gone", "RENDER_GONE", page = currentMode.label,
                                detail = "didCrash=${detail.didCrash()} vid=${AppLog.viewId}",
                            )
                            AppLog.e(null, "网页渲染进程退出 · ${currentMode.label} · didCrash=${detail.didCrash()}")
                            // 官方要求进程没了就换一个新的 WebView 实例；代号一变，上面的
                            // LaunchedEffect 会为新实例开一个 vid，旧现场留在这行之前。
                            renderGeneration++
                            onProblem("")
                            return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            onProblem("")
                            stageCallback.value("preparing")
                            AppLog.i("网页开始装载 · ${currentMode.label}")
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            stageCallback.value("assembling")
                            val vid = AppLog.viewId
                            if (pageLoadedVid != vid) {
                                pageLoadedVid = vid
                                AppLog.event("page-loaded", "OK", page = currentMode.label,
                                    detail = "host=${hostOf(url)}")
                            }
                            view?.evaluateJavascript(RENDER_PROBE, null)
                            // 上游站产物一行不动，分档收掉自带 HUD；在线档是外部站，不注入。
                            // 地台与取景已在主文档 bootstrap 里随 renderer 首帧处理。
                            if (currentMode == ViewMode.OFFLINE_FULL) {
                                view?.evaluateJavascript(ATLAS_HIDE_CSS, null)
                                view?.evaluateJavascript(ATLAS_DETAIL_CSS, null)
                                view?.evaluateJavascript(ATLAS_CONTROL_JS, null)
                                view?.evaluateJavascript(ATLAS_SEARCH_JS, null)
                                view?.evaluateJavascript(ATLAS_SYSTEM_JS, null)
                                view?.evaluateJavascript(ATLAS_HOVER_JS, null)
                            } else if (currentMode != ViewMode.ONLINE) {
                                view?.evaluateJavascript(VIEWER_HIDE_HINT_CSS, null)
                                if (currentMode == ViewMode.OFFLINE_ACU ||
                                    currentMode == ViewMode.IMAGING
                                ) {
                                    view?.evaluateJavascript(VIEWER_FAVORITE_JS, null)
                                }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?, request: WebResourceRequest?,
                            error: android.webkit.WebResourceError?,
                        ) {
                                AppLog.e(null, "网页资源出错 · ${currentMode.label} · host=${hostOf(request?.url?.toString())} · main=${request?.isForMainFrame == true}")
                            if (request?.isForMainFrame == true) {
                                if (currentMode == ViewMode.ONLINE) fallBack()
                                else { stageCallback.value("failed"); onProblem("page") }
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
                                if (currentMode == ViewMode.ONLINE) fallBack()
                                else { stageCallback.value("failed"); onProblem("page") }
                            }
                        }

                        override fun onReceivedSslError(
                            view: WebView?, handler: SslErrorHandler?,
                            error: android.net.http.SslError?,
                        ) {
                            AppLog.e(null, "网页证书校验未通过 · ${currentMode.label}")
                            handler?.cancel()
                            if (currentMode == ViewMode.ONLINE) fallBack()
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
                                                "atlas-fetch", "FETCH_FAILED",
                                                page = currentMode.label, detail = "len=${text.length}",
                                            )
                                            AppLog.w("全量分片读取受阻，自动切到离线穴位")
                                            acuCallback.value()
                                        } else {
                                            stageCallback.value("failed")
                                            onProblem("asset")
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
                    // 发布包不开放 WebView 远程调试，本机文件日志照常写。
                    if ((appContext.applicationInfo.flags and
                            android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
                    ) {
                        WebView.setWebContentsDebuggingEnabled(true)
                    }
                    setOnLongClickListener { true }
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
