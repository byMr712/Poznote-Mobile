(function () {
  'use strict';


  var HOLD_MS = 750;
  var TABLE_HOLD_MS = 1000;
  var MOVE_PX = 12;
  var attached = new WeakSet();

  var style = document.createElement('style');
  style.textContent =
    '.excalidraw-container.poznote-longpress {' +
    ' outline: 2px solid var(--accent, #007db8);' +
    ' outline-offset: 4px;' +
    ' border-radius: 8px;' +
    ' }' +
    'table.poznote-table-longpress {' +
    ' outline: 2px solid var(--accent, #007db8);' +
    ' outline-offset: 2px;' +
    ' }' +
    '.mermaid.poznote-mermaid-longpress {' +
    ' outline: 2px solid var(--accent, #007db8);' +
    ' outline-offset: 4px;' +
    ' border-radius: 8px;' +
    ' }';
  if (document.head) document.head.appendChild(style);

  function clearSelection() {
    try {
      var selection = window.getSelection && window.getSelection();
      if (selection) selection.removeAllRanges();
      if (document.activeElement && document.activeElement.blur) document.activeElement.blur();
    } catch (e) { /* ignore */ }
  }

  function containerIndex(element) {
    return Array.prototype.indexOf.call(
      document.querySelectorAll('.excalidraw-container'),
      element
    );
  }

  function notify(index) {
    clearSelection();
    try {
      if (window.Android && typeof window.Android.onExcalidrawLongPress === 'function') {
        window.Android.onExcalidrawLongPress(index);
      }
    } catch (e) {
      /* the page also runs in a plain browser preview */
    }
  }

  function attach(element) {
    if (!element || attached.has(element)) return;
    // CodeMirror's live preview draws widgets inside its editor; a document
    // level hold handler below covers those, where CodeMirror also handles
    // touch events.
    if (element.closest && element.closest('.cm-editor')) return;
    attached.add(element);
    element.setAttribute('data-poznote-longpress', '1');

    var timer = null;
    var startX = 0;
    var startY = 0;
    var fired = false;

    function cancel() {
      if (timer) {
        clearTimeout(timer);
        timer = null;
      }
      element.classList.remove('poznnote-longpress');
    }

    function begin(x, y) {
      cancel();
      fired = false;
      startX = x;
      startY = y;
      timer = setTimeout(function () {
        timer = null;
        fired = true;
        element.classList.remove('poznnote-longpress');
        notify(containerIndex(element));
      }, HOLD_MS);
      element.classList.add('poznnote-longpress');
    }

    element.addEventListener('touchstart', function (event) {
      if (event.touches.length !== 1) {
        cancel();
        return;
      }
      begin(event.touches[0].clientX, event.touches[0].clientY);
    }, { passive: true });

    element.addEventListener('touchmove', function (event) {
      if (!timer || event.touches.length !== 1) {
        cancel();
        return;
      }
      var dx = event.touches[0].clientX - startX;
      var dy = event.touches[0].clientY - startY;
      if (Math.abs(dx) > MOVE_PX || Math.abs(dy) > MOVE_PX) cancel();
    }, { passive: true });

    element.addEventListener('touchend', function (event) {
      if (fired) {
        event.preventDefault();
        event.stopPropagation();
        fired = false;
      }
      cancel();
    });

    element.addEventListener('touchcancel', cancel);

    element.addEventListener('pointerdown', function (event) {
      if (event.pointerType === 'touch') return;
      begin(event.clientX, event.clientY);
    });
    element.addEventListener('pointermove', function (event) {
      if (event.pointerType === 'touch' || !timer) return;
      var dx = event.clientX - startX;
      var dy = event.clientY - startY;
      if (Math.abs(dx) > MOVE_PX || Math.abs(dy) > MOVE_PX) cancel();
    });
    element.addEventListener('pointerup', cancel);
    element.addEventListener('pointercancel', cancel);
    element.addEventListener('pointerleave', cancel);

    element.addEventListener('contextmenu', function (event) {
      event.preventDefault();
      cancel();
      fired = true;
      notify(containerIndex(element));
    });
  }

  function tablePayload(table) {
    var rows = [];
    var aligns = [];
    for (var r = 0; r < table.rows.length; r += 1) {
      var row = table.rows[r];
      var cells = [];
      for (var c = 0; c < row.cells.length; c += 1) {
        var cell = row.cells[c];
        cells.push((cell.innerText || cell.textContent || '').replace(/\s+/g, ' ').trim());
        if (r === 0) {
          var align = cell.style.textAlign || '';
          if (!align && window.getComputedStyle) {
            var computed = window.getComputedStyle(cell).textAlign;
            if (computed === 'left' || computed === 'center' || computed === 'right') align = computed;
          }
          aligns.push(align);
        }
      }
      rows.push(cells);
    }
    return JSON.stringify({ rows: rows, aligns: aligns });
  }

  function notifyTable(table) {
    clearSelection();
    var tables = document.querySelectorAll('table');
    var index = Array.prototype.indexOf.call(tables, table);
    var startLine = parseInt(table.getAttribute('data-start-line') || '', 10);
    if (isNaN(startLine)) startLine = -1;
    try {
      if (window.Android && typeof window.Android.onTableLongPress === 'function') {
        window.Android.onTableLongPress(index, startLine, tablePayload(table));
      }
    } catch (e) {
      /* the page also runs in a plain browser preview */
    }
  }

  function attachTable(table) {
    if (!table || table.getAttribute('data-poznote-table-longpress') === '1') return;
    if (table.closest && table.closest('.cm-editor')) return;
    table.setAttribute('data-poznote-table-longpress', '1');

    var timer = null;
    var startX = 0;
    var startY = 0;
    var fired = false;

    function cancel() {
      if (timer) {
        clearTimeout(timer);
        timer = null;
      }
      table.classList.remove('poznnote-table-longpress');
    }

    function begin(x, y) {
      cancel();
      fired = false;
      startX = x;
      startY = y;
      timer = setTimeout(function () {
        timer = null;
        fired = true;
        table.classList.remove('poznnote-table-longpress');
        notifyTable(table);
      }, TABLE_HOLD_MS);
      table.classList.add('poznnote-table-longpress');
    }

    table.addEventListener('touchstart', function (event) {
      if (event.touches.length !== 1) {
        cancel();
        return;
      }
      begin(event.touches[0].clientX, event.touches[0].clientY);
    }, { passive: true });

    table.addEventListener('touchmove', function (event) {
      if (!timer || event.touches.length !== 1) {
        cancel();
        return;
      }
      var dx = event.touches[0].clientX - startX;
      var dy = event.touches[0].clientY - startY;
      if (Math.abs(dx) > MOVE_PX || Math.abs(dy) > MOVE_PX) cancel();
    }, { passive: true });

    table.addEventListener('touchend', function (event) {
      if (fired) {
        event.preventDefault();
        event.stopPropagation();
        fired = false;
      }
      cancel();
    });

    table.addEventListener('touchcancel', cancel);

    table.addEventListener('contextmenu', function (event) {
      event.preventDefault();
      cancel();
      fired = true;
      notifyTable(table);
    });
  }

  function notifyMermaid(node) {
    clearSelection();
    var source = node.getAttribute('data-mermaid-source') || '';
    if (!source) return;
    var index = parseInt(node.getAttribute('data-mermaid-index') || '-1', 10);
    if (isNaN(index) || index < 0) {
      index = Array.prototype.indexOf.call(document.querySelectorAll('.mermaid'), node);
    }
    try {
      if (window.Android && typeof window.Android.onMermaidLongPress === 'function') {
        window.Android.onMermaidLongPress(index, source);
      }
    } catch (e) {
      /* the page also runs in a plain browser preview */
    }
  }

  function attachMermaid(node) {
    if (!node || node.getAttribute('data-poznote-mermaid-longpress') === '1') return;
    if (!node.querySelector('svg')) return;
    if (node.closest && node.closest('.cm-editor')) return;
    node.setAttribute('data-poznote-mermaid-longpress', '1');

    var timer = null;
    var startX = 0;
    var startY = 0;
    var fired = false;

    function cancel() {
      if (timer) {
        clearTimeout(timer);
        timer = null;
      }
      node.classList.remove('poznnote-mermaid-longpress');
    }

    function begin(x, y) {
      cancel();
      fired = false;
      startX = x;
      startY = y;
      timer = setTimeout(function () {
        timer = null;
        fired = true;
        node.classList.remove('poznnote-mermaid-longpress');
        notifyMermaid(node);
      }, HOLD_MS);
      node.classList.add('poznnote-mermaid-longpress');
    }

    node.addEventListener('touchstart', function (event) {
      if (event.touches.length !== 1) {
        cancel();
        return;
      }
      begin(event.touches[0].clientX, event.touches[0].clientY);
    }, { passive: true });

    node.addEventListener('touchmove', function (event) {
      if (!timer || event.touches.length !== 1) {
        cancel();
        return;
      }
      var dx = event.touches[0].clientX - startX;
      var dy = event.touches[0].clientY - startY;
      if (Math.abs(dx) > MOVE_PX || Math.abs(dy) > MOVE_PX) cancel();
    }, { passive: true });

    node.addEventListener('touchend', function (event) {
      if (fired) {
        event.preventDefault();
        event.stopPropagation();
        fired = false;
      }
      cancel();
    });

    node.addEventListener('touchcancel', cancel);

    node.addEventListener('contextmenu', function (event) {
      event.preventDefault();
      cancel();
      fired = true;
      notifyMermaid(node);
    });
  }

  // Hold on a block drawn by CodeMirror's live preview. CodeMirror handles
  // touch events itself, so these listeners run first, in the capture phase,
  // and the page's own per-element handlers above skip the editor.
  var holdTimer = null;
  var holdTarget = null;
  var holdClass = '';
  var holdX = 0;
  var holdY = 0;
  var holdFired = false;

  function cancelHold() {
    if (holdTimer) {
      clearTimeout(holdTimer);
      holdTimer = null;
    }
    if (holdTarget && holdClass) holdTarget.classList.remove(holdClass);
    holdTarget = null;
    holdClass = '';
    holdFired = false;
  }

  function notifyBlock(target) {
    var tag = target.tagName ? target.tagName.toLowerCase() : '';
    if (tag === 'table') {
      notifyTable(target);
    } else if (target.classList && target.classList.contains('mermaid')) {
      notifyMermaid(target);
    } else {
      notify(containerIndex(target));
    }
  }

  function beginHold(target, x, y) {
    cancelHold();
    var tag = target.tagName ? target.tagName.toLowerCase() : '';
    var isTable = tag === 'table';
    var isMermaid = target.classList && target.classList.contains('mermaid');
    holdClass = isTable ? 'poznnote-table-longpress'
      : isMermaid ? 'poznnote-mermaid-longpress' : 'poznnote-longpress';
    holdX = x;
    holdY = y;
    holdTarget = target;
    target.classList.add(holdClass);
    holdTimer = setTimeout(function () {
      holdTimer = null;
      holdFired = true;
      target.classList.remove(holdClass);
      notifyBlock(target);
    }, isTable ? TABLE_HOLD_MS : HOLD_MS);
  }

  function holdTargetFrom(node) {
    if (!node || node.nodeType !== 1) return null;
    if (!node.closest || !node.closest('.cm-editor')) return null;
    return node.closest('table, .mermaid, .excalidraw-container');
  }

  document.addEventListener('touchstart', function (event) {
    if (event.touches.length !== 1) {
      cancelHold();
      return;
    }
    var target = holdTargetFrom(event.target);
    if (target) beginHold(target, event.touches[0].clientX, event.touches[0].clientY);
    else cancelHold();
  }, { capture: true, passive: true });

  document.addEventListener('touchmove', function (event) {
    if (!holdTimer || event.touches.length !== 1) return;
    var dx = event.touches[0].clientX - holdX;
    var dy = event.touches[0].clientY - holdY;
    if (Math.abs(dx) > MOVE_PX || Math.abs(dy) > MOVE_PX) cancelHold();
  }, { capture: true, passive: true });

  document.addEventListener('touchend', function (event) {
    if (holdFired) {
      event.preventDefault();
      event.stopPropagation();
    }
    cancelHold();
  }, { capture: true });

  document.addEventListener('touchcancel', cancelHold, { capture: true });

  // A held finger on a drawn block makes the browser open its context menu
  // (text selection) after about half a second; take that as the hold.
  document.addEventListener('contextmenu', function (event) {
    var target = holdTargetFrom(event.target);
    if (!target) return;
    event.preventDefault();
    event.stopPropagation();
    cancelHold();
    notifyBlock(target);
  }, { capture: true });

  function scan() {
    var nodes = document.querySelectorAll('.excalidraw-container');
    for (var i = 0; i < nodes.length; i += 1) attach(nodes[i]);
    var tables = document.querySelectorAll('table');
    for (var t = 0; t < tables.length; t += 1) attachTable(tables[t]);
    var diagrams = document.querySelectorAll('.mermaid');
    for (var d = 0; d < diagrams.length; d += 1) attachMermaid(diagrams[d]);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', scan);
  } else {
    scan();
  }

  var observer = new MutationObserver(function () {
    scan();
  });
  observer.observe(document.documentElement, { childList: true, subtree: true });
})();
