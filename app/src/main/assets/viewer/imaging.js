/**
 * 层见影像阅片页的适配层。
 *
 * 底下的渲染、窗宽窗位、缩放平移、切层手势全用随包携带的 Cornerstone 经典版
 * （vendor/ 里五个 MIT 库，版本见 VERSION.txt）。这里只做三件事：把 NLM 的
 * 抽层 PNG 序列喂进去、把手机上的工具条接成一套状态、把「当前层」报给 Android。
 *
 * 单一状态是 state.index：滑条、单指拖动、滚轮、Compose 传进来的 goto 都写它，
 * 每次变化经 __diag.report('slice-change') 上报一次，Compose 拿它去切三轴剖面。
 */
(function () {
  var $ = function (id) { return document.getElementById(id); };
  var el = $('image');
  var stage = $('stage');
  var statusEl = $('status');
  var errEl = $('err');

  var manifest = null;
  var imageIds = [];
  var stack = null;
  var state = { index: 0, preset: 'standard', invert: false, crosshair: false, ready: false };
  var defaultViewport = null;
  var loading = false;

  var PRESETS = {
    standard: { name: '标准', ww: 255, wc: 128 },
    soft: { name: '软组织', ww: 150, wc: 110 },
    lung: { name: '肺', ww: 200, wc: 75 },
    bone: { name: '骨', ww: 110, wc: 200 }
  };

  function diag(kind, message) {
    if (window.__diag) window.__diag.report(kind, message);
  }

  function toast(text) {
    statusEl.textContent = text;
    statusEl.style.opacity = '1';
    window.setTimeout(function () { statusEl.style.opacity = '0'; }, 2200);
  }

  function showError(text) {
    $('errtext').textContent = text;
    errEl.style.display = 'block';
    diag('asset-error', '影像页 · ' + text);
  }

  function sliceAt(i) { return manifest.slices[i]; }

  function reportSlice() {
    var s = sliceAt(state.index);
    diag('slice-change', JSON.stringify({
      index: state.index,
      count: manifest.slices.length,
      region: s.region,
      worldY: s.worldY,
      t: s.t,
      sourceNumber: s.sourceNumber
    }));
  }

  function paintChrome() {
    var s = sliceAt(state.index);
    var total = manifest.slices.length;
    $('title').textContent = 'CT · 轴位 · 第 ' + (state.index + 1) + ' / ' + total + ' 层';
    $('meta').textContent = s.region + ' · 高度 ' + s.worldY.toFixed(2) + ' m';
    $('seq').value = String(state.index);
    $('region').textContent = s.region;
    $('lo').textContent = String(state.index).padStart(3, '0');
    $('hi').textContent = String(total - 1).padStart(3, '0');
  }

  function prefetch(i) {
    [i - 2, i - 1, i + 1, i + 2].forEach(function (k) {
      if (k >= 0 && k < imageIds.length) cornerstone.loadAndCacheImage(imageIds[k]).catch(function () {});
    });
  }

  function goto(i) {
    if (!state.ready || loading) return;
    var n = Math.max(0, Math.min(manifest.slices.length - 1, Number(i) || 0));
    if (n === state.index) return;
    loading = true;
    state.index = n;
    stack.currentImageIdIndex = n;
    cornerstone.loadAndCacheImage(imageIds[n]).then(function (image) {
      cornerstone.displayImage(el, image);
      paintChrome();
      reportSlice();
      prefetch(n);
      loading = false;
    }).catch(function (e) {
      loading = false;
      showError('这一层没读出来，点重新加载再试');
      console.error('影像切片没读出来', e);
    });
  }

  function applyPreset(key) {
    var p = PRESETS[key] || PRESETS.standard;
    state.preset = PRESETS[key] ? key : 'standard';
    var vp = cornerstone.getViewport(el);
    vp.voi.windowWidth = p.ww;
    vp.voi.windowCenter = p.wc;
    cornerstone.setViewport(el, vp);
    toast(p.name + '窗 · W' + p.ww + ' / L' + p.wc);
    diag('imaging-window', p.name + '窗 W' + p.ww + ' L' + p.wc);
  }

  function setInvert(on) {
    state.invert = !!on;
    var vp = cornerstone.getViewport(el);
    vp.invert = state.invert;
    cornerstone.setViewport(el, vp);
    diag('imaging-invert', state.invert ? '反色开' : '反色关');
  }

  function setCrosshair(on) {
    state.crosshair = !!on;
    $('cross').className = state.crosshair ? 'on' : '';
    diag('imaging-crosshair', state.crosshair ? '十字线开' : '十字线关');
  }

  function fit() {
    if (defaultViewport) {
      var vp = cornerstone.getViewport(el);
      vp.scale = defaultViewport.scale;
      vp.translation = { x: 0, y: 0 };
      vp.voi = { windowWidth: PRESETS[state.preset].ww, windowCenter: PRESETS[state.preset].wc };
      vp.invert = state.invert;
      cornerstone.setViewport(el, vp);
    }
    if (cornerstone.fitToWindow) cornerstone.fitToWindow(el);
  }

  function reset() {
    state.preset = 'standard';
    state.invert = false;
    setCrosshair(false);
    fit();
    goto(0);
    toast('回到第一层');
  }

  function getState() {
    var s = sliceAt(state.index);
    return {
      ready: state.ready,
      index: state.index,
      count: manifest.slices.length,
      region: s.region,
      worldY: s.worldY,
      t: s.t,
      preset: state.preset,
      invert: state.invert,
      crosshair: state.crosshair,
      credit: manifest.credit
    };
  }

  // 页面把渲染状态回传给 Android，写进按天分片的运行日志。
  window.__imaging = {
    goto: goto,
    getState: getState,
    isReady: function () { return state.ready; },
    setPreset: applyPreset,
    setInvert: setInvert,
    setCrosshair: setCrosshair,
    reset: reset,
    fit: fit
  };

  $('seq').addEventListener('input', function (e) { goto(Number(e.target.value)); });
  $('retry').addEventListener('click', function () {
    errEl.style.display = 'none';
    var i = state.index;
    state.index = -1;
    loading = false;
    goto(i);
  });

  function boot() {
    // 官方 web-image-loader 的 loadImage 走 XHR 取同源字节，注册给 http/https 两种前缀。
    cornerstoneWebImageLoader.external.cornerstone = cornerstone;
    cornerstone.registerImageLoader('https', cornerstoneWebImageLoader.loadImage);
    cornerstone.registerImageLoader('http', cornerstoneWebImageLoader.loadImage);

    cornerstoneTools.external.cornerstone = cornerstone;
    cornerstoneTools.external.cornerstoneMath = cornerstoneMath;
    cornerstoneTools.external.Hammer = Hammer;
    cornerstoneTools.init();

    fetch('/imaging/manifest.json').then(function (r) {
      if (!r.ok) throw new Error('manifest ' + r.status);
      return r.json();
    }).then(function (m) {
      manifest = m;
      imageIds = m.slices.map(function (s) { return window.location.origin + '/imaging/' + s.file; });
      $('seq').max = String(m.slices.length - 1);
      $('foot').textContent = 'Visible Human Project 男性 CT · ' + m.adaptation +
        ' · 共 ' + m.slices.length + ' 层';

      cornerstone.enable(el);
      stack = { currentImageIdIndex: 0, imageIds: imageIds };
      cornerstoneTools.addStackStateManager(el, ['stack']);
      cornerstoneTools.addToolState(el, 'stack', stack);

      // 单指纵向拖动切层、双指捏合缩放、滚轮切层、右键调窗，全是官方工具。
      [
        [cornerstoneTools.StackScrollTool, 'StackScroll', { mouseButtonMask: 1 }],
        [cornerstoneTools.StackScrollMouseWheelTool, 'StackScrollMouseWheel', {}],
        [cornerstoneTools.ZoomTouchPinchTool, 'ZoomTouchPinch', {}],
        [cornerstoneTools.WwwcTool, 'Wwwc', { mouseButtonMask: 2 }],
        [cornerstoneTools.PanTool, 'Pan', { mouseButtonMask: 4 }]
      ].forEach(function (row) {
        cornerstoneTools.addTool(row[0]);
        cornerstoneTools.setToolActive(row[1], row[2]);
      });

      // 工具自己切层时也把滑条、层号和 Android 侧同步过来。
      el.addEventListener('cornerstoneimagerendered', function () {
        var ts = cornerstoneTools.getToolState(el, 'stack');
        if (!ts || !ts.data || !ts.data.length) return;
        var i = ts.data[0].currentImageIdIndex;
        if (typeof i === 'number' && i !== state.index && !loading) {
          state.index = i;
          paintChrome();
          reportSlice();
          prefetch(i);
        }
      });

      return cornerstone.loadAndCacheImage(imageIds[0]);
    }).then(function (image) {
      cornerstone.displayImage(el, image);
      defaultViewport = cornerstone.getViewport(el);
      state.ready = true;
      state.index = 0;
      paintChrome();
      reportSlice();
      prefetch(0);
      diag('ready', '影像阅片页 · ' + manifest.slices.length + ' 层真 CT 已就绪');
      toast('影像已就绪 · 上下拖动切换层');
      window.setTimeout(function () {
        if (window.__diag) window.__diag.report('render-ready', '影像页 canvas ' +
          (el.querySelector('canvas') ? '已挂载' : '缺失'));
      }, 900);
    }).catch(function (e) {
      showError('影像清单或切片没读出来，点重新加载再试');
      console.error('影像页装载失败', e);
    });
  }

  boot();
})();
