/*
 * 层见 · 三轴剖面
 *
 * 读透再改写：
 * - three.js 官方 webgl_clipping_stencil：背面递增 / 正面递减写模板，再用
 *   NotEqualStencilFunc 在切面位置渲染封盖平面，切口补成实心断面；每个切面
 *   单独一组，封盖平面用其余切面裁剪，渲染后清一次模板。
 * - three.js 官方 webgl_clipping：THREE.Plane + renderer.localClippingEnabled +
 *   material.clippingPlanes，只改 constant 即时生效，不重编着色器。
 * - human-atlas 的分片：atlas.json 给出每个结构的 chunk 与字节偏移，构建期已把
 *   gzip 解成裸 .bin，页面按 Float32 / Int16 / Uint32 视图读取。
 *
 * 本工程自写的部分：按系统合并成一整块几何并配解剖色、把 conceptId 对齐到
 * 中文词表、三根切面的范围与百分比、点断面后用橙色包围盒在三维里同步定位、
 * 静止时跳过渲染。业务代码在这里，上游产物一行不动。
 */
(function () {
  'use strict';

  var status = document.getElementById('status');
  var hint = document.getElementById('hint');
  var card = document.getElementById('card');
  var cardBody = document.getElementById('card-body');

  var SYSTEM_ZH = {
    skeletal: '骨骼系统', muscular: '肌肉系统', arterial: '动脉系统',
    venous: '静脉系统', cardiac: '心脏', nervous: '神经系统',
    digestive: '消化系统', respiratory: '呼吸系统', urinary: '泌尿系统',
    reproductive: '生殖系统', endocrine: '内分泌系统', integumentary: '皮肤系统',
    lymphatic: '淋巴系统', sensory: '感觉器官', connective: '结缔组织'
  };

  // 每个系统一个柔和解剖色，封盖用暖米色压住主体，让断面一眼可辨。
  var SYSTEM_RGB = {
    skeletal: [0.86, 0.81, 0.70], muscular: [0.68, 0.29, 0.27],
    arterial: [0.73, 0.24, 0.23], venous: [0.29, 0.40, 0.66],
    cardiac: [0.68, 0.27, 0.30], nervous: [0.87, 0.76, 0.42],
    digestive: [0.66, 0.47, 0.33], respiratory: [0.55, 0.72, 0.72],
    urinary: [0.64, 0.55, 0.72], reproductive: [0.72, 0.52, 0.58],
    endocrine: [0.70, 0.68, 0.42], integumentary: [0.88, 0.73, 0.62],
    lymphatic: [0.48, 0.70, 0.52], sensory: [0.78, 0.70, 0.55],
    connective: [0.72, 0.72, 0.68]
  };

  // 横断面从上往下、矢状面从右往左、冠状面从前往后；0 表示这一面收起来。
  var DEFS = [
    { key: 'y', label: '横断面', normal: new THREE.Vector3(0, -1, 0), hi: 1.84, lo: 0.02 },
    { key: 'x', label: '矢状面', normal: new THREE.Vector3(-1, 0, 0), hi: 0.44, lo: -0.44 },
    { key: 'z', label: '冠状面', normal: new THREE.Vector3(0, 0, -1), hi: 0.34, lo: -0.34 }
  ];

  // 画布三段底色：中性墨、灰、纸。默认取真机量到的中性墨。
  var BG = { ink: 0xEDE8DC, gray: 0xD6D0C4, paper: 0xFFFDF8 };
  var bgKey = 'ink';
  var frameRate = 'auto';
  var lastRender = 0;

  var scene = new THREE.Scene();
  scene.background = new THREE.Color(BG[bgKey]);
  scene.add(new THREE.HemisphereLight(0xffffff, 0x35506b, 1.05));
  var key = new THREE.DirectionalLight(0xffffff, 0.9);
  key.position.set(2, 3, 4);
  scene.add(key);
  var fill = new THREE.DirectionalLight(0x9fd8e8, 0.5);
  fill.position.set(-3, 1, -2);
  scene.add(fill);

  var camera = new THREE.PerspectiveCamera(45, window.innerWidth / window.innerHeight, 0.01, 1000);
  var renderer;
  try {
    renderer = new THREE.WebGLRenderer({ antialias: true, stencil: true, alpha: false });
  } catch (e) {
    status.textContent = '这台手机没能开 3D 渲染，点重新加载再试';
    hint.style.opacity = '0';
    if (window.__diag) window.__diag.report('webgl-error', String(e));
    return;
  }
  if (window.__diag) window.__diag.report('webgl-ready', '三轴剖面页');
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
  renderer.setSize(window.innerWidth, window.innerHeight);
  renderer.outputEncoding = THREE.sRGBEncoding;
  renderer.localClippingEnabled = true;
  document.body.appendChild(renderer.domElement);

  var controls = new THREE.OrbitControls(camera, renderer.domElement);
  controls.enableDamping = true;
  controls.dampingFactor = 0.08;
  controls.rotateSpeed = 0.7;
  controls.zoomSpeed = 0.8;

  // 三个 Plane 对象一直挂在材质上，收起时把 constant 推到远处，避免重建材质。
  var clipPlanes = DEFS.map(function (d) { return new THREE.Plane(d.normal.clone(), 100); });
  var capGeom = new THREE.PlaneGeometry(4, 4);
  var stencilGroups = [];
  var caps = [];
  var body = null;
  var geometry = null;
  var ranges = [];
  var zhMap = {};
  var conceptNames = {};
  var conceptList = [];
  var partById = {};
  var lastLabel = '';
  var parts = [];
  var home = { x: 0, y: 0.9, z: 3.2 };
  var ready = false;
  var dirty = true;
  var boxHelper = null;
  // 三根切面各自的百分比、最近点中的结构、最近一次定位命中的结构。
  var sliceT = { y: 0, x: 0, z: 0 };
  var lastPart = null;

  // 中文名与口语叫法归一到 BodyParts3D 自带的 FMA 概念英文名。
  // 中文原词留作卡片标题，英文术语只用来检索，不拿编号去硬套会错位的中文词表。
  var ALIASES = {
    '颅骨': 'skull', '下颌骨': 'mandible', '下巴': 'mandible', '脊柱': 'vertebral column',
    '肱骨': 'humerus', '桡骨': 'radius', '股骨': 'femur', '三角肌': 'deltoid',
    '股四头肌': 'quadriceps', '口腔': 'oral cavity', '食管': 'esophagus', '胃': 'stomach',
    '肝': 'liver', '胆囊': 'gallbladder', '胰腺': 'pancreas', '小肠': 'small intestine',
    '大肠': 'large intestine', '鼻腔': 'nasal cavity', '咽': 'pharynx', '喉': 'larynx',
    '气管': 'trachea', '支气管': 'bronchus', '肺': 'lung', '肺泡': 'alveolus',
    '胸膜': 'pleura', '心脏': 'heart', '左心室': 'left ventricle', '主动脉': 'aorta',
    '冠状动脉': 'coronary artery', '上腔静脉': 'superior vena cava', '颈动脉': 'carotid',
    '脾': 'spleen', '肾': 'kidney', '输尿管': 'ureter', '膀胱': 'urinary bladder',
    '尿道': 'urethra', '肾上腺': 'adrenal gland', '大脑': 'brain', '小脑': 'cerebellum',
    '脑干': 'brainstem', '脊髓': 'spinal cord', '坐骨神经': 'sciatic nerve',
    '迷走神经': 'vagus nerve', '垂体': 'pituitary', '甲状腺': 'thyroid',
    '松果体': 'pineal', '胸腺': 'thymus', '下丘脑': 'hypothalamus', '睾丸': 'testis',
    '卵巢': 'ovary', '子宫': 'uterus', '前列腺': 'prostate', '乳腺': 'mammary gland',
    '眼球': 'eyeball', '视网膜': 'retina', '耳蜗': 'cochlea', '视神经': 'optic nerve',
    '淋巴结': 'lymph node', '胸导管': 'thoracic duct', '扁桃体': 'tonsil',
    '骨髓': 'bone marrow', '阑尾': 'appendix', '皮肤': 'skin', '表皮': 'epidermis',
    '真皮': 'dermis', '腹膜': 'peritoneum', '大网膜': 'greater omentum',
    '肠系膜': 'mesentery', '纵隔': 'mediastinum',
    '大胯骨': 'femur', '胯骨': 'femur', '大腿骨': 'femur', '上臂骨': 'humerus',
    '脖子': 'vertebral column', '颈椎骨': 'vertebral column', '脊梁骨': 'vertebral column',
    '脊椎': 'vertebral column', '膝盖骨': 'patella', '波棱盖': 'patella',
    '肩胛': 'scapula', '琵琶骨': 'scapula', '心': 'heart', '脑': 'brain',
    '骨盆': 'pelvis', '肋骨': 'rib', '胸骨': 'sternum'
  };

  function clean(s) { return String(s || '').toLowerCase().replace(/[\s_\-]/g, ''); }

  // 卡片用 innerHTML 拼装，用户输入与结构名都先转义，这是 Web 侧的标准写法。
  function esc(s) {
    return String(s || '').replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }

  function normalize(text) {
    var raw = String(text || '').trim();
    var s = raw.toLowerCase()
      .replace(/[\uff01-\uff5e]/g, function (c) { return String.fromCharCode(c.charCodeAt(0) - 0xfee0); })
      .replace(/[\s_\-·、，,。.]/g, '');
    Object.keys(ALIASES).forEach(function (k) {
      if (s === k || s.indexOf(k) === 0) s = clean(ALIASES[k]);
    });
    return { q: clean(s), label: /[\u4e00-\u9fff]/.test(raw) ? raw : '' };
  }

  function rgb(system) { return SYSTEM_RGB[system] || [0.72, 0.76, 0.78]; }
  function zh(system) { return SYSTEM_ZH[system] || system; }

  function fit(box) {
    var center = box.getCenter(new THREE.Vector3());
    var size = box.getSize(new THREE.Vector3());
    var span = Math.max(size.x, size.y, size.z) || 2;
    home = { x: center.x, y: center.y, z: center.z + span * 1.22 };
    camera.position.set(home.x, home.y, home.z);
    camera.near = span / 300;
    camera.far = span * 20;
    camera.updateProjectionMatrix();
    controls.target.copy(center);
    controls.update();
    dirty = true;
  }

  function resetCamera() {
    var center = geometry
      ? geometry.boundingBox.getCenter(new THREE.Vector3())
      : new THREE.Vector3(0, 0.9, 0);
    camera.up.set(0, 1, 0);
    camera.position.set(home.x, home.y, home.z);
    controls.target.copy(center);
    controls.update();
    dirty = true;
  }

  /** 横断面是水平面，俯视才看得全；矢状面用侧视。 */
  function setView(kind) {
    if (!geometry) return;
    var center = geometry.boundingBox.getCenter(new THREE.Vector3());
    var size = geometry.boundingBox.getSize(new THREE.Vector3());
    var span = Math.max(size.x, size.y, size.z) || 2;
    camera.up.set(0, 1, 0);
    if (kind === 'top') {
      camera.up.set(0, 0, -1);
      camera.position.set(center.x, center.y + span * 0.62, center.z + 0.0001);
    } else if (kind === 'side') {
      camera.position.set(center.x + span * 0.95, center.y, center.z);
    } else {
      camera.position.set(home.x, home.y, home.z);
    }
    controls.target.copy(center);
    controls.update();
    dirty = true;
  }

  /** 官方 createPlaneStencilGroup 的本工程写法：一组背面递增、一组正面递减。 */
  function makeStencilGroup(geo, plane, order) {
    var group = new THREE.Group();
    var base = new THREE.MeshBasicMaterial();
    base.depthWrite = false;
    base.depthTest = false;
    base.colorWrite = false;
    base.stencilWrite = true;
    base.stencilFunc = THREE.AlwaysStencilFunc;
    [
      [THREE.BackSide, THREE.IncrementWrapStencilOp],
      [THREE.FrontSide, THREE.DecrementWrapStencilOp]
    ].forEach(function (pair) {
      var mat = base.clone();
      mat.side = pair[0];
      mat.clippingPlanes = [plane];
      mat.stencilFail = pair[1];
      mat.stencilZFail = pair[1];
      mat.stencilZPass = pair[1];
      var mesh = new THREE.Mesh(geo, mat);
      mesh.renderOrder = order;
      mesh.frustumCulled = false;
      group.add(mesh);
    });
    return group;
  }

  /** 官方示例的封盖：模板非 0 处渲染平面，渲染完清一次模板。 */
  function makeCap(index) {
    var others = clipPlanes.filter(function (_, j) { return j !== index; });
    var mat = new THREE.MeshStandardMaterial({
      color: 0xE8873C, roughness: 0.88, metalness: 0.0, side: THREE.DoubleSide,
      clippingPlanes: others,
      stencilWrite: true,
      stencilRef: 0,
      stencilFunc: THREE.NotEqualStencilFunc,
      stencilFail: THREE.ReplaceStencilOp,
      stencilZFail: THREE.ReplaceStencilOp,
      stencilZPass: THREE.ReplaceStencilOp
    });
    var mesh = new THREE.Mesh(capGeom, mat);
    mesh.renderOrder = index + 1.1;
    mesh.onAfterRender = function (r) { r.clearStencil(); };
    mesh.visible = false;
    return mesh;
  }

  function poseCap(index) {
    var plane = clipPlanes[index];
    var cap = caps[index];
    plane.coplanarPoint(cap.position);
    cap.lookAt(
      cap.position.x - plane.normal.x,
      cap.position.y - plane.normal.y,
      cap.position.z - plane.normal.z
    );
  }

  function setSlice(key, value) {
    var index = -1;
    DEFS.forEach(function (d, i) { if (d.key === key) index = i; });
    if (index < 0) return;
    var v = Math.max(0, Math.min(1, Number(value) || 0));
    var active = v > 0.001;
    sliceT[key] = v;
    var d = DEFS[index];
    clipPlanes[index].constant = active ? d.hi - v * (d.hi - d.lo) : 100;
    if (stencilGroups[index]) stencilGroups[index].visible = active;
    if (caps[index]) {
      caps[index].visible = active;
      if (active) poseCap(index);
    }
    dirty = true;
  }

  function reset() {
    DEFS.forEach(function (d) { setSlice(d.key, 0); });
    hideCard();
    clearBox();
    resetCamera();
  }

  function hideCard() { card.style.display = 'none'; }
  function showCard(html) { cardBody.innerHTML = html; card.style.display = 'block'; }

  function clearBox() {
    if (boxHelper) { scene.remove(boxHelper); boxHelper.geometry.dispose(); boxHelper = null; }
  }

  function showBox(part) {
    clearBox();
    var b = part.bounds;
    var min = b[0], max = b[1];
    var w = Math.max(max[0] - min[0], 0.01);
    var h = Math.max(max[1] - min[1], 0.01);
    var d = Math.max(max[2] - min[2], 0.01);
    boxHelper = new THREE.LineSegments(
      new THREE.EdgesGeometry(new THREE.BoxGeometry(w, h, d)),
      new THREE.LineBasicMaterial({ color: 0xF5A25D, depthTest: false })
    );
    boxHelper.position.set((min[0] + max[0]) / 2, (min[1] + max[1]) / 2, (min[2] + max[2]) / 2);
    boxHelper.renderOrder = 10;
    scene.add(boxHelper);
    dirty = true;
  }

  function partAt(faceIndex) {
    if (faceIndex == null) return null;
    for (var i = 0; i < ranges.length; i++) {
      var r = ranges[i];
      if (faceIndex >= r.start && faceIndex < r.end) return parts[r.pi];
    }
    return null;
  }

  var raycaster = new THREE.Raycaster();
  var ndc = new THREE.Vector2();
  var down = null;

  function pick(clientX, clientY) {
    if (!ready || !body) return;
    ndc.x = (clientX / window.innerWidth) * 2 - 1;
    ndc.y = -(clientY / window.innerHeight) * 2 + 1;
    raycaster.setFromCamera(ndc, camera);
    var hits = raycaster.intersectObject(body, false);
    var hit = null;
    for (var i = 0; i < hits.length; i++) {
      var pt = hits[i].point;
      var kept = clipPlanes.every(function (p) { return p.distanceToPoint(pt) >= -0.0005; });
      if (kept) { hit = hits[i]; break; }
    }
    if (!hit) { hideCard(); clearBox(); dirty = true; return; }
    var part = partAt(hit.faceIndex);
    if (!part) { hideCard(); clearBox(); dirty = true; return; }
    lastPart = part;
    var zhName = zhMap['FMA:' + String(part.conceptId || '').replace(/^FMA/, '')];
    var title = zhName || part.name;
    var sub = (zhName ? part.name + ' · ' : '') + zh(part.system);
    showCard(
      '<div class="t">' + title + '<small>' + (part.conceptId || part.id) + '</small></div>' +
      '<div class="s">' + sub + '</div>' +
      '<div class="d">点断面上的结构，三维里用橙色框同步标出它的位置。</div>' +
      '<button id="save-layer" type="button">存这一层，连同我的一句话</button>' +
      '<div class="n">结构名沿用解剖学标准术语，教学参考，不构成诊疗建议</div>'
    );
    showBox(part);
  }

  // 收藏页里点一条剖面书签，会把这里存的轴、层位、相机原样送回来。
  function currentState() {
    var axis = 'y';
    ['y', 'x', 'z'].forEach(function (k) { if (sliceT[k] > 0.001) axis = k; });
    var p = lastPart || {};
    var zhName = lastLabel ||
      zhMap['FMA:' + String(p.conceptId || '').replace(/^FMA/, '')] || p.name || '';
    return {
      axis: axis, t: sliceT[axis],
      target: controls.target.toArray(), camera: camera.position.toArray(),
      fma: p.conceptId || p.id || '', zh: zhName, system: p.system || '',
      label: DEFS.filter(function (d) { return d.key === axis; })[0].label
    };
  }

  function focusPart(part, teaching, label) {
    if (!part) return null;
    lastPart = part;
    lastLabel = label || '';
    var b = part.bounds;
    var center = new THREE.Vector3(
      (b[0][0] + b[1][0]) / 2, (b[0][1] + b[1][1]) / 2, (b[0][2] + b[1][2]) / 2
    );
    var span = Math.max(b[1][0] - b[0][0], b[1][1] - b[0][1], b[1][2] - b[0][2], 0.08);
    var dir = camera.position.clone().sub(controls.target).normalize();
    if (!isFinite(dir.x) || dir.lengthSq() < 0.001) dir = new THREE.Vector3(0, 0, 1);
    controls.target.copy(center);
    camera.position.copy(center).add(dir.multiplyScalar(span * 2.4));
    controls.update();
    showBox(part);
    var zhName = zhMap['FMA:' + String(part.conceptId || '').replace(/^FMA/, '')];
    var title = label || zhName || part.name;
    var note = teaching
      ? '<div class="d">「' + esc(teaching) + '」已定位到 <b>' + esc(title) + '</b>，橙框标出它在三维里的位置。</div>' +
        '<div class="d">归 ' + esc(zh(part.system)) + '。单指转、双指缩放，双击把它设成旋转中心。</div>'
      : '<div class="d">切成这一层看里头，点结构出中文名，三维里用橙框同步标位置。</div>';
    showCard(
      '<div class="t">' + esc(title) + '<small>' + esc(part.conceptId || part.id) + '</small></div>' +
      '<div class="s">' + (title === part.name ? '' : esc(part.name) + ' · ') + esc(zh(part.system)) + '</div>' +
      note +
      '<button id="save-layer" type="button">存这一层，连同我的一句话</button>' +
      '<div class="n">教学参考，不构成诊疗建议；定位全程在手机里完成</div>'
    );
    dirty = true;
    return { fma: part.conceptId || part.id || '', zh: title, system: part.system || '' };
  }

  // 概念名精确 > 前后缀 > 包含；同级取名字最短的，避免「肺」落到一段支气管上。
  function bestConcept(q) {
    var best = null;
    for (var i = 0; i < conceptList.length; i++) {
      var c = conceptList[i];
      var name = clean(c.name);
      if (name.length < q.length) continue;
      var score = name === q ? 4
        : (name.indexOf(q) === 0 || name.lastIndexOf(q) === name.length - q.length) ? 3
          : (q.length >= 4 && name.indexOf(q) >= 0) ? 2 : 0;
      if (score === 0) continue;
      if (!best || score > best.score ||
          (score === best.score && c.name.length < best.c.name.length)) {
        best = { c: c, score: score };
      }
    }
    return best && best.c;
  }

  // 一个概念挂着很多结构，挑名字里带这个词又最短的那个做镜头落点。
  function partFromConcept(c, q) {
    var best = null;
    (c.elements || []).forEach(function (id) {
      var p = partById[id];
      if (!p) return;
      var name = clean(p.name);
      var score = name === q ? 3 : (name.indexOf(q) >= 0 ? 2 : 1);
      if (!best || score > best.score ||
          (score === best.score && p.name.length < best.p.name.length)) {
        best = { p: p, score: score };
      }
    });
    return best && best.p;
  }

  function findByName(text) {
    var n = normalize(text);
    var q = n.q;
    if (!q || !ready) return null;
    var concept = bestConcept(q);
    if (concept) {
      var fromConcept = partFromConcept(concept, q);
      if (fromConcept) return { part: fromConcept, label: n.label };
    }
    var best = null;
    for (var i = 0; i < parts.length; i++) {
      var p = parts[i];
      var en = clean(p.name);
      var own = clean(conceptNames[p.conceptId]);
      var score = (en === q || own === q) ? 4
        : (en.indexOf(q) === 0 || own.indexOf(q) === 0) ? 3
          : (q.length >= 4 && (en.indexOf(q) >= 0 || own.indexOf(q) >= 0)) ? 2 : 0;
      if (score === 0) continue;
      if (!best || score > best.score ||
          (score === best.score && p.name.length < best.p.name.length)) {
        best = { p: p, score: score };
      }
    }
    return best ? { part: best.p, label: n.label } : null;
  }

  // 卡片每次重画，用父节点上的一次委托接住「存这一层」。
  cardBody.addEventListener('click', function (e) {
    if (!e.target || e.target.id !== 'save-layer') return;
    if (window.__diag) window.__diag.report('section-bookmark', JSON.stringify(currentState()));
  });

  renderer.domElement.addEventListener('pointerdown', function (e) {
    if (e.isPrimary) down = { x: e.clientX, y: e.clientY };
  });
  renderer.domElement.addEventListener('pointerup', function (e) {
    if (!down || !e.isPrimary) return;
    var dx = e.clientX - down.x, dy = e.clientY - down.y;
    down = null;
    if (dx * dx + dy * dy < 100) pick(e.clientX, e.clientY);
  });
  // 双击把旋转中心挪到点中的结构：商用软件把它写在技巧卡上当卖点讲。
  renderer.domElement.addEventListener('dblclick', function (e) {
    if (!ready || !body) return;
    ndc.x = (e.clientX / window.innerWidth) * 2 - 1;
    ndc.y = -(e.clientY / window.innerHeight) * 2 + 1;
    raycaster.setFromCamera(ndc, camera);
    var hits = raycaster.intersectObject(body, false);
    if (!hits.length) return;
    controls.target.copy(hits[0].point);
    controls.update();
    dirty = true;
    status.textContent = '已把旋转中心移到点中的结构';
    status.style.opacity = '1';
    window.setTimeout(function () { status.style.opacity = '0'; }, 2200);
    if (window.__diag) window.__diag.report('pivot', '双击设旋转中心');
  });
  document.getElementById('close').addEventListener('click', function () {
    hideCard(); clearBox(); dirty = true;
  });
  window.addEventListener('resize', function () {
    camera.aspect = window.innerWidth / window.innerHeight;
    camera.updateProjectionMatrix();
    renderer.setSize(window.innerWidth, window.innerHeight);
    dirty = true;
  });

  // 静止时跳过整帧渲染：stencil 会把同一份几何走好几遍，手机上这一步最省电。
  // 自动档只跳静止帧；30/60 档在转动时按目标间隔限帧，中低端机更稳。
  function frame(ts) {
    requestAnimationFrame(frame);
    ts = ts || performance.now();
    var moved = controls.update();
    if (!moved && !dirty) return;
    var gap = frameRate === '30' ? 33.3 : (frameRate === '60' ? 16.7 : 0);
    if (gap && ts - lastRender < gap) return;
    lastRender = ts;
    renderer.render(scene, camera);
    dirty = false;
  }
  frame();

  /** 按 MDN 的 DecompressionStream 写法， gzip 头存在时先解开再读字节。 */
  function readChunk(chunk) {
    return fetch(chunk.gzip || chunk.url).then(function (r) {
      if (!r.ok) throw new Error('解剖模型文件未能载入');
      return r.arrayBuffer();
    }).then(function (raw) {
      var head = new Uint8Array(raw, 0, 2);
      var gz = chunk.gzip && typeof DecompressionStream !== 'undefined' && head[0] === 31 && head[1] === 139;
      if (!gz) return raw;
      return new Response(new Blob([raw]).stream().pipeThrough(new DecompressionStream('gzip'))).arrayBuffer();
    }).then(function (buf) {
      if (buf.byteLength !== chunk.bytes) throw new Error('解剖模型文件不完整');
      return buf;
    });
  }

  function load() {
    var atlas, wordbook;
    return Promise.all([
      fetch('/models/atlas.json').then(function (r) { return r.json(); }),
      fetch('/anatomy/structures.json').then(function (r) { return r.json(); })
    ]).then(function (both) {
      atlas = both[0];
      wordbook = both[1];
      parts = atlas.parts;
      (wordbook.structures || []).forEach(function (s) { zhMap[s.fma] = s.zhCn; });
      conceptList = atlas.concepts || [];
      conceptList.forEach(function (c) { conceptNames[c.id] = c.name; });
      parts.forEach(function (p) { partById[p.id] = p; });

      var vBase = [], iBase = [], totalV = 0, totalI = 0;
      parts.forEach(function (p, pi) {
        vBase[pi] = totalV;
        iBase[pi] = totalI;
        totalV += p.vertexCount;
        totalI += p.indexCount;
        ranges.push({ start: iBase[pi] / 3, end: (iBase[pi] + p.indexCount) / 3, pi: pi });
      });

      var positions = new Float32Array(totalV * 3);
      var normals = new Float32Array(totalV * 3);
      var colors = new Float32Array(totalV * 3);
      var indices = new Uint32Array(totalI);

      function fillChunk(ci, buf) {
        parts.forEach(function (p, pi) {
          if (p.chunk !== ci) return;
          var pos = new Float32Array(buf, p.positions, p.vertexCount * 3);
          var nor = new Int16Array(buf, p.normals, p.vertexCount * 3);
          var idx = new Uint32Array(buf, p.indices, p.indexCount);
          var vo = vBase[pi] * 3, io = iBase[pi];
          positions.set(pos, vo);
          for (var j = 0; j < nor.length; j++) normals[vo + j] = nor[j] / 32767;
          for (var k = 0; k < idx.length; k++) indices[io + k] = idx[k] + vBase[pi];
          var c = rgb(p.system);
          for (var v = 0; v < p.vertexCount; v++) {
            colors[(vBase[pi] + v) * 3] = c[0];
            colors[(vBase[pi] + v) * 3 + 1] = c[1];
            colors[(vBase[pi] + v) * 3 + 2] = c[2];
          }
        });
      }

      var next = 0, done = 0;
      function worker() {
        return (async function () {
          for (;;) {
            var ci = next++;
            if (ci >= atlas.chunks.length) return;
            var buf = await readChunk(atlas.chunks[ci]);
            fillChunk(ci, buf);
            done++;
            status.textContent = '正在装入解剖几何 ' + Math.round(done / atlas.chunks.length * 100) + '%';
          }
        })();
      }

      return Promise.all([worker(), worker(), worker()]).then(function () {
        geometry = new THREE.BufferGeometry();
        geometry.setAttribute('position', new THREE.BufferAttribute(positions, 3));
        geometry.setAttribute('normal', new THREE.BufferAttribute(normals, 3));
        geometry.setAttribute('color', new THREE.BufferAttribute(colors, 3));
        geometry.setIndex(new THREE.BufferAttribute(indices, 1));
        geometry.computeBoundingBox();
        geometry.computeBoundingSphere();

        var bodyMat = new THREE.MeshStandardMaterial({
          vertexColors: true, roughness: 0.8, metalness: 0.02,
          side: THREE.FrontSide, clippingPlanes: clipPlanes
        });
        body = new THREE.Mesh(geometry, bodyMat);
        body.frustumCulled = false;
        scene.add(body);

        DEFS.forEach(function (d, i) {
          var group = makeStencilGroup(geometry, clipPlanes[i], i + 1);
          group.visible = false;
          scene.add(group);
          stencilGroups.push(group);
          var cap = makeCap(i);
          scene.add(cap);
          caps.push(cap);
        });

        fit(geometry.boundingBox);
        ready = true;
        status.textContent = '2234 个结构已就绪';
        if (window.__diag) window.__diag.report('ready', '2234 个结构 · ' + atlas.chunks.length + ' 个分片');
        window.setTimeout(function () { status.style.opacity = '0'; }, 2200);
        window.setTimeout(function () { hint.style.opacity = '0'; }, 4200);
        dirty = true;
      });
    });
  }

  load().catch(function (err) {
    status.textContent = '模型没装好，点重新加载再试';
    hint.style.opacity = '0';
    if (window.__diag) window.__diag.report('asset-error', String(err));
    console.error('模型分片没读出来', err);
  });

  // 单向桥：App 用 evaluateJavascript 调这里，页面不反过来拿 Android 对象。
  window.__section = {
    setSlice: setSlice,
    setView: setView,
    setXray: function (on) {
      if (!body) return;
      var mat = body.material;
      mat.transparent = !!on;
      mat.opacity = on ? 0.42 : 1;
      mat.depthWrite = !on;
      mat.needsUpdate = true;
      dirty = true;
    },
    reset: reset,
    isReady: function () { return ready; },
    getTarget: function () { return controls.target.toArray(); },
    setBackground: function (key) {
      if (!BG[key]) return;
      bgKey = key;
      scene.background.setHex(BG[key]);
      document.documentElement.setAttribute('data-bg', key);
      dirty = true;
      if (window.__diag) window.__diag.report('canvas-bg', '剖面页底色 ' + key);
    },
    setFrameRate: function (key) {
      frameRate = (key === '30' || key === '60') ? key : 'auto';
      dirty = true;
      if (window.__diag) window.__diag.report('frame-rate', '剖面页帧率 ' + frameRate);
    },
    setSpin: function (on) {
      controls.autoRotate = !!on;
      dirty = true;
    },
    getState: function () {
      return { bg: bgKey, fps: frameRate, spin: controls.autoRotate, sliceT: sliceT };
    },
    getBookmarkState: function () { return currentState(); },
    // 说一个名字，镜头推过去、橙框亮起来、卡片给一段教学说明；全程不联网。
    focusByName: function (text) {
      var found = findByName(text);
      if (!found) {
        showCard(
          '<div class="t">没找到这个名字</div>' +
          '<div class="s">试试结构名或口语叫法</div>' +
          '<div class="d">比如「股骨」「心脏」「肺」「大胯骨」「下巴」，也可以直接输英文术语。</div>' +
          '<div class="n">定位在手机里完成，不上传输入内容</div>'
        );
        if (window.__diag) window.__diag.report('ai-miss', String(text || '').slice(0, 60));
        return;
      }
      var info = focusPart(found.part, String(text || '').trim(), found.label);
      if (window.__diag) window.__diag.report('ai-locate', JSON.stringify(info));
    },
    // 收藏页把存下来的轴、层位与相机原样送回来，点一下就回到那一层。
    // 字段用 | 隔开：文字|中文名|切面名|轴|t|旋转中心|相机|结构号
    restoreBookmark: function (payload) {
      try {
        var b = String(payload).split('|');
        if (b.length < 8) return;
        ['y', 'x', 'z'].forEach(function (k) { setSlice(k, 0); });
        setSlice(b[3] || 'y', parseFloat(b[4]) || 0);
        var target = b[5].split(',').map(Number);
        var cam = b[6].split(',').map(Number);
        if (target.length === 3 && target.every(isFinite)) controls.target.fromArray(target);
        if (cam.length === 3 && cam.every(isFinite)) camera.position.fromArray(cam);
        controls.update();
        var part = b[7] ? parts.filter(function (p) {
          return String(p.conceptId || p.id) === String(b[7]);
        })[0] : null;
        if (part) focusPart(part, '', b[1] || '');
        dirty = true;
        if (window.__diag) window.__diag.report('bookmark-restored', b[2] || b[3]);
      } catch (e) {
        if (window.__diag) window.__diag.report('warn', '书签恢复：' + e);
      }
    }
  };
})();
