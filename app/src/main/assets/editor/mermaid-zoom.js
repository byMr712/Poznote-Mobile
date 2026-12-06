(function () {
  'use strict';

  var MIN_SCALE = 0.2;
  var MAX_SCALE = 8;
  var FIT_PADDING = 24;
  var viewer = null;

  function clamp(value, min, max) {
    return Math.min(max, Math.max(min, value));
  }

  function installStyle() {
    if (document.getElementById('pz-mermaid-zoom-style')) return;
    var style = document.createElement('style');
    style.id = 'pz-mermaid-zoom-style';
    style.textContent =
      'html.pz-mermaid-open, html.pz-mermaid-open body { overflow: hidden !important; }' +
      '#pz-mermaid-viewer {' +
      ' position: fixed; inset: 0; z-index: 2147483000;' +
      ' background: var(--bg, #ffffff); color: var(--text, #333333);' +
      ' display: flex; flex-direction: column;' +
      ' font-family: Inter, system-ui, sans-serif;' +
      ' }' +
      '#pz-mermaid-viewer .pz-mz-bar {' +
      ' display: flex; align-items: center; gap: 6px;' +
      ' padding: 6px 8px; border-bottom: 1px solid var(--border, #e0e0e0);' +
      ' }' +
      '#pz-mermaid-viewer .pz-mz-title {' +
      ' flex: 1; font-size: 14px; font-weight: 600;' +
      ' }' +
      '#pz-mermaid-viewer button {' +
      ' min-width: 34px; height: 34px; border-radius: 8px;' +
      ' border: 1px solid var(--border, #e0e0e0);' +
      ' background: var(--surface, #ffffff); color: var(--text, #333333);' +
      ' font-size: 15px; cursor: pointer;' +
      ' }' +
      '#pz-mermaid-viewer .pz-mz-stage {' +
      ' flex: 1; overflow: hidden; position: relative;' +
      ' touch-action: none; user-select: none;' +
      ' }' +
      '#pz-mermaid-viewer .pz-mz-canvas {' +
      ' position: absolute; left: 0; top: 0; transform-origin: 0 0;' +
      ' will-change: transform;' +
      ' }' +
      '#pz-mermaid-viewer .pz-mz-canvas svg {' +
      ' max-width: none !important; max-height: none !important; display: block;' +
      ' }';
    document.head.appendChild(style);
  }

  function applyTransform() {
    var v = viewer;
    if (!v) return;
    v.canvas.style.transform = 'translate(' + v.x + 'px,' + v.y + 'px) scale(' + v.scale + ')';
  }

  function fit() {
    var v = viewer;
    if (!v) return;
    var rect = v.stage.getBoundingClientRect();
    var width = Math.max(1, rect.width - FIT_PADDING * 2);
    var height = Math.max(1, rect.height - FIT_PADDING * 2);
    v.scale = clamp(Math.min(width / v.width, height / v.height), MIN_SCALE, MAX_SCALE);
    v.x = (rect.width - v.width * v.scale) / 2;
    v.y = (rect.height - v.height * v.scale) / 2;
    applyTransform();
  }

  function zoomAt(scale, px, py) {
    var v = viewer;
    if (!v) return;
    var next = clamp(scale, MIN_SCALE, MAX_SCALE);
    v.x = px - (px - v.x) * next / v.scale;
    v.y = py - (py - v.y) * next / v.scale;
    v.scale = next;
    applyTransform();
  }

  function stagePoint(event) {
    var rect = viewer.stage.getBoundingClientRect();
    return { x: event.clientX - rect.left, y: event.clientY - rect.top };
  }

  function pair() {
    var ids = Object.keys(viewer.pointers);
    var a = viewer.pointers[ids[0]];
    var b = viewer.pointers[ids[1]];
    return {
      distance: Math.max(1, Math.hypot(a.x - b.x, a.y - b.y)),
      x: (a.x + b.x) / 2,
      y: (a.y + b.y) / 2
    };
  }

  function startGesture() {
    var v = viewer;
    var ids = Object.keys(v.pointers);
    v.gesture = null;
    if (ids.length === 1) {
      var p = v.pointers[ids[0]];
      v.gesture = { type: 'pan', x: p.x, y: p.y, tx: v.x, ty: v.y };
    } else if (ids.length >= 2) {
      var p2 = pair();
      v.gesture = {
        type: 'pinch',
        distance: p2.distance,
        cx: p2.x,
        cy: p2.y,
        scale: v.scale,
        x: v.x,
        y: v.y
      };
    }
  }

  function onPointerDown(event) {
    if (event.pointerType === 'mouse' && event.button !== 0) return;
    event.preventDefault();
    try { viewer.stage.setPointerCapture(event.pointerId); } catch (e) { /* ignore */ }
    viewer.pointers[event.pointerId] = stagePoint(event);
    startGesture();
    viewer.lastTap = 0;
  }

  function onPointerMove(event) {
    var v = viewer;
    if (!v || !v.pointers[event.pointerId] || !v.gesture) return;
    event.preventDefault();
    v.pointers[event.pointerId] = stagePoint(event);
    var g = v.gesture;
    if (g.type === 'pan') {
      var p = v.pointers[event.pointerId];
      v.x = g.tx + p.x - g.x;
      v.y = g.ty + p.y - g.y;
      applyTransform();
    } else if (g.type === 'pinch') {
      var p2 = pair();
      var next = clamp(g.scale * p2.distance / g.distance, MIN_SCALE, MAX_SCALE);
      v.x = p2.x - (g.cx - g.x) * next / g.scale;
      v.y = p2.y - (g.cy - g.y) * next / g.scale;
      v.scale = next;
      applyTransform();
    }
  }

  function onPointerUp(event) {
    var v = viewer;
    if (!v || !v.pointers[event.pointerId]) return;
    var before = v.pointers[event.pointerId];
    delete v.pointers[event.pointerId];
    startGesture();
    if (Object.keys(v.pointers).length) return;

    var now = Date.now();
    if (now - v.lastTap < 300 && v.lastTapPoint) {
      var point = stagePoint(event);
      if (Math.hypot(point.x - v.lastTapPoint.x, point.y - v.lastTapPoint.y) < 24) {
        zoomAt(v.scale * 1.5, point.x, point.y);
        v.lastTap = 0;
        v.lastTapPoint = null;
        return;
      }
    }
    if (before) {
      v.lastTap = now;
      v.lastTapPoint = { x: before.x, y: before.y };
    }
  }

  function makeButton(label, title, onClick) {
    var button = document.createElement('button');
    button.type = 'button';
    button.textContent = label;
    button.title = title;
    button.setAttribute('aria-label', title);
    button.addEventListener('click', onClick);
    return button;
  }

  function setOverlayOpen(open) {
    try {
      if (window.Android && typeof window.Android.onOverlayChanged === 'function') {
        window.Android.onOverlayChanged(!!open);
      }
    } catch (e) { /* ignore */ }
  }

  function close() {
    if (!viewer) return;
    document.removeEventListener('keydown', onKeyDown, true);
    document.documentElement.classList.remove('pz-mermaid-open');
    if (viewer.root.parentNode) viewer.root.parentNode.removeChild(viewer.root);
    viewer = null;
    setOverlayOpen(false);
  }

  function onKeyDown(event) {
    if (event.key === 'Escape') close();
  }

  async function open(source) {
    close();
    installStyle();
    if (!window.mermaid) return;

    var root = document.createElement('div');
    root.id = 'pz-mermaid-viewer';

    var bar = document.createElement('div');
    bar.className = 'pz-mz-bar';
    var back = makeButton('\u2190', 'Back', close);
    back.className = 'pz-mz-back';
    bar.appendChild(back);
    var title = document.createElement('div');
    title.className = 'pz-mz-title';
    title.textContent = 'Mermaid';
    bar.appendChild(title);
    bar.appendChild(makeButton('−', window.EditorI18n.t('zoomOut'), function () {
      var rect = viewer.stage.getBoundingClientRect();
      zoomAt(viewer.scale / 1.25, rect.width / 2, rect.height / 2);
    }));
    bar.appendChild(makeButton('1:1', window.EditorI18n.t('zoomReset'), function () {
      var rect = viewer.stage.getBoundingClientRect();
      zoomAt(1, rect.width / 2, rect.height / 2);
    }));
    bar.appendChild(makeButton('+', window.EditorI18n.t('zoomIn'), function () {
      var rect = viewer.stage.getBoundingClientRect();
      zoomAt(viewer.scale * 1.25, rect.width / 2, rect.height / 2);
    }));
    bar.appendChild(makeButton('×', window.EditorI18n.t('close'), close));

    var stage = document.createElement('div');
    stage.className = 'pz-mz-stage';
    var canvas = document.createElement('div');
    canvas.className = 'pz-mz-canvas';
    stage.appendChild(canvas);
    root.appendChild(bar);
    root.appendChild(stage);
    document.body.appendChild(root);
    document.documentElement.classList.add('pz-mermaid-open');
    setOverlayOpen(true);

    viewer = {
      root: root,
      stage: stage,
      canvas: canvas,
      pointers: {},
      gesture: null,
      scale: 1,
      x: 0,
      y: 0,
      width: 1,
      height: 1,
      lastTap: 0,
      lastTapPoint: null
    };

    stage.addEventListener('pointerdown', onPointerDown, { passive: false });
    stage.addEventListener('pointermove', onPointerMove, { passive: false });
    stage.addEventListener('pointerup', onPointerUp);
    stage.addEventListener('pointercancel', onPointerUp);
    document.addEventListener('keydown', onKeyDown, true);

    try {
      var result = await mermaid.render('pz-mermaid-zoom-svg', source || '');
      canvas.innerHTML = result.svg;
      var svg = canvas.querySelector('svg');
      if (!svg) return;
      var box = svg.viewBox && svg.viewBox.baseVal;
      var width = box && box.width > 0 ? box.width : svg.getBoundingClientRect().width;
      var height = box && box.height > 0 ? box.height : svg.getBoundingClientRect().height;
      viewer.width = Math.max(1, width);
      viewer.height = Math.max(1, height);
      svg.setAttribute('width', String(viewer.width));
      svg.setAttribute('height', String(viewer.height));
      svg.style.maxWidth = 'none';
      svg.style.maxHeight = 'none';
      svg.style.display = 'block';
      fit();
    } catch (e) {
      close();
    }
  }

  window.openMermaidViewer = open;
  window.closeMermaidViewer = close;
  window.isMermaidViewerOpen = function () { return !!viewer; };
})();
