(function () {
  'use strict';

  var HOLD_MS = 750;
  var TABLE_HOLD_MS = 1000;
  var MOVE_PX = 12;
  var attached = new WeakSet();
  var framesMarked = new WeakSet();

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
    ' }' +
    '.poznnote-object-longpress {' +
    ' outline: 2px solid var(--accent, #007db8);' +
    ' outline-offset: 3px;' +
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

  function objectsEnabled() {
    return !!(window.Android &&
      typeof window.Android.supportsMarkdownObjects === 'function' &&
      window.Android.supportsMarkdownObjects());
  }

  function containerIndex(element) {
    return Array.prototype.indexOf.call(
      document.querySelectorAll('.excalidraw-container'),
      element
    );
  }

  function notify(index) {
    try {
      if (window.Android && typeof window.Android.onExcalidrawLongPress === 'function') {
        window.Android.onExcalidrawLongPress(index);
      }
    } catch (e) { /* the page also runs in a plain browser preview */ }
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
    } catch (e) { /* the page also runs in a plain browser preview */ }
  }

  function notifyMermaid(node) {
    clearSelection();
    var nodes = document.querySelectorAll('.mermaid');
    var index = Array.prototype.indexOf.call(nodes, node);
    var source = node.getAttribute('data-mermaid-source') || node.textContent || '';
    try {
      if (window.Android && typeof window.Android.onMermaidLongPress === 'function') {
        window.Android.onMermaidLongPress(index, source);
      }
    } catch (e) { /* the page also runs in a plain browser preview */ }
  }

  function notifyObject(kind, payload) {
    try {
      if (window.Android && typeof window.Android.onObjectLongPress === 'function') {
        window.Android.onObjectLongPress(kind, payload);
      }
    } catch (e) { /* ignore */ }
  }

  function tapObject(kind, payload) {
    try {
      if (window.Android && typeof window.Android.onObjectTap === 'function') {
        window.Android.onObjectTap(kind, payload);
        return true;
      }
    } catch (e) { /* ignore */ }
    return false;
  }

  function parseNoteId(href) {
    var match = /[?&]note=(\d+)/.exec(href || '');
    return match ? match[1] : '';
  }

  function tablePayload(table) {
    var rows = [];
    var aligns = [];
    var bodyRows = table.querySelectorAll('tr');
    for (var r = 0; r < bodyRows.length; r += 1) {
      var cells = [];
      var rowCells = bodyRows[r].querySelectorAll('th,td');
      for (var c = 0; c < rowCells.length; c += 1) {
        cells.push(rowCells[c].textContent || '');
        if (r === 0) {
          var computed = window.getComputedStyle(rowCells[c]).textAlign;
          var align = '';
          if (computed === 'center') align = 'center';
          else if (computed === 'right' || computed === 'end') align = 'right';
          else if (computed === 'left' || computed === 'start') align = 'left';
          aligns.push(align);
        }
      }
      rows.push(cells);
    }
    return JSON.stringify({ rows: rows, aligns: aligns });
  }

  function objectInfo(target) {
    if (!objectsEnabled() || !target || target.nodeType !== 1 || !target.closest) return null;
    var root = target.closest('.cm-editor, .markdown-body, #content');
    if (!root) return null;
    if (target.closest('pre, code, .cm-live-code-block')) return null;

    // An embedded note is one read-only object: a table or a diagram inside
    // it opens the note, not the host note's tools. A link keeps its target.
    var embedded = target.closest('.note-embed-body');
    if (embedded) {
      var embedLink = target.closest('a[href]');
      if (embedLink) {
        var embedHref = embedLink.getAttribute('href') || '';
        if (/attachments\//i.test(embedHref)) return { kind: 'attachment', element: embedLink };
        return { kind: 'link', element: embedLink };
      }
      var embed = embedded.closest('.note-embed');
      return embed ? { kind: 'note', element: embed } : null;
    }

    var table = target.closest('table');
    if (table) return { kind: 'table', element: table };
    var mermaid = target.closest('.mermaid');
    if (mermaid) return { kind: 'mermaid', element: mermaid };
    var excal = target.closest('.excalidraw-container');
    if (excal) return { kind: 'excalidraw', element: excal };

    var task = target.closest('.tasklist-embed');
    if (task) return { kind: 'tasklist', element: task };
    var note = target.closest('.note-embed');
    if (note) return { kind: 'note', element: note };

    var imageWrap = target.closest('.cm-live-image-wrap');
    if (imageWrap) return { kind: 'image', element: imageWrap };
    if (target.tagName === 'IMG' && !target.closest('.excalidraw-container')) {
      return { kind: 'image', element: target };
    }

    var mediaWrap = target.closest('.cm-live-media');
    if (mediaWrap) {
      var media = mediaWrap.querySelector('iframe, audio, video');
      if (media) return { kind: 'media', element: mediaWrap, media: media };
    }
    if (target.tagName === 'IFRAME' || target.tagName === 'AUDIO' || target.tagName === 'VIDEO') {
      return { kind: 'media', element: target, media: target };
    }

    var attachment = target.closest('.cm-live-attachment-card, .attachment-card-line, .attachment-card-line-off');
    if (attachment) return { kind: 'attachment', element: attachment };
    if (target.closest('a.attachment-card')) {
      return { kind: 'attachment', element: target.closest('a.attachment-card') };
    }

    var anchor = target.closest('a[href]');
    if (anchor) {
      var href = anchor.getAttribute('href') || '';
      if (/attachments\//i.test(href)) return { kind: 'attachment', element: anchor };
      return { kind: 'link', element: anchor };
    }
    return null;
  }

  function imagePayload(el) {
    var img = el.tagName === 'IMG' ? el : el.querySelector('img');
    return JSON.stringify({
      src: img ? (img.getAttribute('src') || '') : '',
      alt: img ? (img.getAttribute('alt') || '') : ''
    });
  }

  function attachmentPayload(el) {
    var anchor = el.tagName === 'A' ? el : el.querySelector('a[href]');
    return JSON.stringify({
      href: anchor ? (anchor.getAttribute('href') || '') : '',
      name: anchor ? (anchor.textContent || '').trim() : ''
    });
  }

  function mediaPayload(el) {
    var media = el;
    if (el.tagName !== 'IFRAME' && el.tagName !== 'AUDIO' && el.tagName !== 'VIDEO') {
      media = el.querySelector('iframe, audio, video') || el;
    }
    return JSON.stringify({
      tag: (media.tagName || '').toLowerCase(),
      src: media.getAttribute ? (media.getAttribute('src') || '') : ''
    });
  }

  function notePayload(el) {
    var anchor = el.querySelector('a[href]');
    var href = anchor ? (anchor.getAttribute('href') || '') : '';
    var id = el.getAttribute('data-note-embed') || parseNoteId(href);
    var title = anchor ? (anchor.textContent || '').trim() : (el.getAttribute('data-note-title') || '');
    return JSON.stringify({ id: id, href: href, title: title });
  }

  function taskPayload(el) {
    var anchor = el.querySelector('a[href]');
    var href = anchor ? (anchor.getAttribute('href') || '') : '';
    var id = el.getAttribute('data-task-embed') || parseNoteId(href);
    var title = anchor ? (anchor.textContent || '').trim() : '';
    return JSON.stringify({ id: id, href: href, title: title });
  }

  function objectPayload(info) {
    switch (info.kind) {
      case 'image': return imagePayload(info.element);
      case 'attachment': return attachmentPayload(info.element);
      case 'media': return mediaPayload(info.media || info.element);
      case 'note': return notePayload(info.element);
      case 'tasklist': return taskPayload(info.element);
      case 'link': return JSON.stringify({
        href: info.element.getAttribute('href') || '',
        text: (info.element.textContent || '').trim()
      });
      default: return '{}';
    }
  }

  // --- per element handlers, for the rendered preview ----------------------

  function attach(element) {
    if (!element || attached.has(element)) return;
    if (element.closest && element.closest('.cm-editor')) return;
    attached.add(element);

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
      }
      cancel();
    });

    element.addEventListener('touchcancel', cancel);

    element.addEventListener('contextmenu', function (event) {
      event.preventDefault();
      cancel();
      fired = true;
      notify(containerIndex(element));
    });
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

  // --- hold and tap on the editor's drawn blocks and objects ---------------

  var tracking = null;

  function clearHoldClass() {
    if (!tracking) return;
    var element = tracking.info.element;
    if (!element || !element.classList) return;
    element.classList.remove('poznnote-longpress');
    element.classList.remove('poznnote-table-longpress');
    element.classList.remove('poznnote-mermaid-longpress');
    element.classList.remove('poznnote-object-longpress');
  }

  function holdClassFor(info) {
    if (info.kind === 'table') return 'poznnote-table-longpress';
    if (info.kind === 'mermaid') return 'poznnote-mermaid-longpress';
    if (info.kind === 'excalidraw') return 'poznnote-longpress';
    return 'poznnote-object-longpress';
  }

  function objectLongPress(info) {
    if (info.kind === 'table') notifyTable(info.element);
    else if (info.kind === 'mermaid') notifyMermaid(info.element);
    else if (info.kind === 'excalidraw') notify(containerIndex(info.element));
    else notifyObject(info.kind, objectPayload(info));
  }

  function startTracking(info, x, y) {
    stopTracking();
    tracking = { info: info, x: x, y: y, moved: false, fired: false, timer: null };
    // A link is opened by a tap and edited by a hold; no menu of its own.
    if (info.kind === 'link') return;
    if (info.kind === 'media' && info.media && info.media.tagName === 'IFRAME') return;
    var delay = info.kind === 'table' ? TABLE_HOLD_MS : HOLD_MS;
    tracking.timer = setTimeout(function () {
      if (!tracking) return;
      tracking.timer = null;
      tracking.fired = true;
      clearSelection();
      clearHoldClass();
      objectLongPress(tracking.info);
    }, delay);
    clearHoldClass();
    if (info.element && info.element.classList) {
      info.element.classList.add(holdClassFor(info));
    }
  }

  function stopTracking() {
    if (tracking && tracking.timer) clearTimeout(tracking.timer);
    clearHoldClass();
    tracking = null;
  }

  function isTapObject(info) {
    return info.kind === 'image' || info.kind === 'attachment' ||
      info.kind === 'note' || info.kind === 'tasklist' || info.kind === 'link';
  }

  document.addEventListener('touchstart', function (event) {
    if (event.touches.length !== 1) {
      stopTracking();
      return;
    }
    var info = objectInfo(event.target);
    if (!info) {
      stopTracking();
      return;
    }
    if ((info.kind === 'table' || info.kind === 'mermaid' || info.kind === 'excalidraw') &&
        !event.target.closest('.cm-editor')) {
      stopTracking();
      return;
    }
    startTracking(info, event.touches[0].clientX, event.touches[0].clientY);
  }, { capture: true, passive: true });

  document.addEventListener('touchmove', function (event) {
    if (!tracking || event.touches.length !== 1) return;
    var dx = event.touches[0].clientX - tracking.x;
    var dy = event.touches[0].clientY - tracking.y;
    if (Math.abs(dx) > MOVE_PX || Math.abs(dy) > MOVE_PX) {
      tracking.moved = true;
      if (tracking.timer) {
        clearTimeout(tracking.timer);
        tracking.timer = null;
      }
      clearHoldClass();
    }
  }, { capture: true, passive: true });

  document.addEventListener('touchend', function (event) {
    if (!tracking) return;
    var info = tracking.info;
    var fired = tracking.fired;
    var moved = tracking.moved;
    if (tracking.timer) clearTimeout(tracking.timer);
    stopTracking();
    if (fired) {
      event.preventDefault();
      event.stopPropagation();
      return;
    }
    if (!moved && isTapObject(info)) {
      if (tapObject(info.kind, objectPayload(info))) {
        event.preventDefault();
        event.stopPropagation();
      }
    }
  }, { capture: true });

  document.addEventListener('touchcancel', stopTracking, { capture: true });

  // A held finger on a drawn block makes the browser open its context menu
  // (text selection) after about half a second; take that as the hold.
  document.addEventListener('contextmenu', function (event) {
    var info = objectInfo(event.target);
    if (!info || info.kind === 'link') return;
    if ((info.kind === 'table' || info.kind === 'mermaid' || info.kind === 'excalidraw') &&
        !event.target.closest('.cm-editor')) return;
    event.preventDefault();
    event.stopPropagation();
    if (tracking && tracking.timer) clearTimeout(tracking.timer);
    stopTracking();
    objectLongPress(info);
  }, { capture: true });

  // --- an "open" button on embeds, whose frames swallow touch events ------

  function attachEmbedButton(frame) {
    if (!objectsEnabled() || !frame || framesMarked.has(frame)) return;
    var wrapper = frame.closest('.cm-live-media') || frame.parentElement;
    if (!wrapper) return;
    framesMarked.add(frame);
    if (window.getComputedStyle(wrapper).position === 'static') {
      wrapper.style.position = 'relative';
    }
    var button = document.createElement('button');
    button.type = 'button';
    button.className = 'poznnote-embed-open';
    button.setAttribute('contenteditable', 'false');
    button.setAttribute('aria-label', 'Open in browser');
    button.textContent = '\u2197';
    button.addEventListener('touchstart', function (event) {
      event.stopPropagation();
    }, { passive: true });
    button.addEventListener('click', function (event) {
      event.preventDefault();
      event.stopPropagation();
      tapObject('media', mediaPayload(frame));
    });
    wrapper.appendChild(button);
  }

  function scan() {
    var nodes = document.querySelectorAll('.excalidraw-container');
    for (var i = 0; i < nodes.length; i += 1) attach(nodes[i]);
    var tables = document.querySelectorAll('table');
    for (var t = 0; t < tables.length; t += 1) attachTable(tables[t]);
    var diagrams = document.querySelectorAll('.mermaid');
    for (var d = 0; d < diagrams.length; d += 1) attachMermaid(diagrams[d]);
    var frames = document.querySelectorAll('iframe');
    for (var f = 0; f < frames.length; f += 1) attachEmbedButton(frames[f]);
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
