(function () {
  'use strict';

  var api = window.PoznoteMarkdownCodeMirror;
  var host = null;
  var lastValue = '';
  var noteContext = { id: '', title: '' };

  function notify() {
    if (!host || !api) return;
    var value = api.getValue(host);
    if (value === lastValue) return;
    lastValue = value;
    if (window.Android && window.Android.onContentChanged) {
      window.Android.onContentChanged(value);
    }
  }

  window.initEditor = function (value, themeName, readOnly, baseUrl) {
    var base = document.getElementById('base');
    if (base && baseUrl) base.href = baseUrl;
    if (!api) {
      document.getElementById('host').innerHTML =
        '<pre style="padding:16px;color:#b91c1c">' + window.EditorI18n.t('loadError') + '</pre>';
      return;
    }
    document.documentElement.setAttribute('data-theme', themeName || 'light');
    host = document.getElementById('host');
    host.innerHTML = '';
    lastValue = value || '';
    api.createEditor(host, {
      value: value || '',
      readOnly: !!readOnly,
      livePreview: true,
      lineWrapping: true,
      placeholder: window.EditorI18n.t('placeholder')
    });
    host.addEventListener('input', notify);
    host.addEventListener('markdown-selection-change', function () {});
    attachCodeCopyHandler(host);
    attachAfterBlockTapHandler(host);
    attachCaretVisibilityFix(host);
    attachScrollListener();
    setTimeout(function () { api.focus(host); attachScrollListener(); }, 80);
  };

  // Ensure the editor keeps focus and CodeMirror's blinking caret stays visible
  // and normally sized next to contenteditable="false" widgets (images, diagrams, embeds, math).
  function attachCaretVisibilityFix(container) {
    if (!container || container.__poznoteCaretFixBound) return;
    container.__poznoteCaretFixBound = true;
    var ensureCursorVisible = function () {
      if (!host || !api) return;
      var content = container.querySelector('.cm-content');
      if (!content || content.getAttribute('contenteditable') === 'false') return;
      var layer = container.querySelector('.cm-cursorLayer');
      if (!layer) return;
      var cursor = layer.querySelector('.cm-cursor-primary');
      if (!cursor) return;
      var h = parseFloat(cursor.style.height) || cursor.getBoundingClientRect().height;
      var top = parseFloat(cursor.style.top) || 0;
      if (!h || h < 8) {
        cursor.style.height = '20px';
      } else if (h > 34) {
        // When next to a tall image/widget, clamp the caret to a normal text line at its bottom.
        cursor.style.top = (top + h - 22) + 'px';
        cursor.style.height = '22px';
      }
      // Restart blink so the caret is immediately visible after moving it.
      layer.style.animationName = 'none';
      void layer.offsetWidth;
      layer.style.animationName = '';
    };
    container.addEventListener('markdown-selection-change', function () {
      requestAnimationFrame(ensureCursorVisible);
    });
    container.addEventListener('click', function (event) {
      var target = event.target;
      if (!target || !target.closest) return;
      if (target.closest('button, a, input, textarea, select, .cm-live-cell-editing, .cm-live-code-copy')) return;
      var content = container.querySelector('.cm-content');
      if (!content || content.getAttribute('contenteditable') === 'false') return;
      requestAnimationFrame(function () {
        if (document.activeElement !== content && !target.closest('input, textarea')) {
          try { content.focus({ preventScroll: true }); } catch (e) {}
        }
        ensureCursorVisible();
      });
    });
  }

  function fencedCodeTextAt(pos) {
    if (!host || !api) return '';
    var value = api.getValue(host) || '';
    var lines = value.split('\n');
    var offset = 0;
    var targetLine = 0;
    for (var i = 0; i < lines.length; i++) {
      var lineEnd = offset + lines[i].length;
      if (pos <= lineEnd || i === lines.length - 1) {
        targetLine = i;
        break;
      }
      offset = lineEnd + 1;
    }
    var fenceRe = /^\s*(`{3,}|~{3,})/;
    var openIndex = targetLine;
    while (openIndex >= 0 && !fenceRe.test(lines[openIndex])) openIndex--;
    if (openIndex < 0) return '';
    var marker = fenceRe.exec(lines[openIndex])[1];
    var closeRe = new RegExp('^\\s*' + marker.charAt(0) + '{' + marker.length + ',}\\s*$');
    var closeIndex = openIndex + 1;
    while (closeIndex < lines.length && !closeRe.test(lines[closeIndex])) closeIndex++;
    return lines.slice(openIndex + 1, closeIndex).join('\n');
  }

  function flashCopyButton(btn) {
    var icons = window.poznoteCodeBlockCopyIcons;
    if (!icons || !btn) return;
    btn.classList.add('copied');
    btn.innerHTML = icons.check;
    clearTimeout(btn.__copyTimer);
    btn.__copyTimer = setTimeout(function () {
      btn.classList.remove('copied');
      btn.innerHTML = icons.copy;
    }, 1500);
  }

  function attachCodeCopyHandler(container) {
    if (!container || container.__poznoteCopyBound) return;
    container.__poznoteCopyBound = true;
    var handleCopy = function (event) {
      var btn = event.target && event.target.closest ? event.target.closest('.cm-live-code-copy') : null;
      if (!btn) return;
      event.preventDefault();
      event.stopPropagation();
      if (event.type === 'mousedown') return;
      var line = btn.closest('.cm-line');
      var rect = (line || btn).getBoundingClientRect();
      var pos = api.getPosAtCoords(host, rect.left + 2, rect.top + 2);
      var code = pos != null ? fencedCodeTextAt(pos) : '';
      if (typeof window.poznoteCopyText === 'function' && window.poznoteCopyText(code)) {
        flashCopyButton(btn);
        showEditorToast(window.EditorI18n.t('copiedCode'));
      }
    };
    container.addEventListener('mousedown', handleCopy, true);
    container.addEventListener('click', handleCopy, true);
  }

  function isObjectTailLine(text) {
    var s = String(text || '').trim();
    if (!s) return false;
    return /^(`{3,}|~{3,})$/.test(s) ||
      /^!\[[^\]]*\]\([^)]*\)(?:\{[^}]*\})?$/.test(s) ||
      /^\[[^\]]*\]\([^)]*\/attachments\/[^)]*\)$/i.test(s) ||
      /<\/(?:div|details|table|pre|video|audio|iframe)>\s*$/i.test(s) ||
      /^\|.*\|$/.test(s) ||
      /^\^[A-Za-z0-9-]{1,64}$/.test(s) ||
      /^\$\$$/.test(s);
  }

  // Allow placing the caret after any trailing block/object (code block, image,
  // diagram, table, toggle, embed, math) by tapping below it.
  function attachAfterBlockTapHandler(container) {
    if (!container || container.__poznoteAfterCodeBound) return;
    container.__poznoteAfterCodeBound = true;
    container.addEventListener('click', function (event) {
      if (!host || !api || event.defaultPrevented) return;
      if (event.target && event.target.closest && event.target.closest('.cm-live-code-copy')) return;
      var value = api.getValue(host) || '';
      if (!value) return;
      var content = container.querySelector('.cm-content');
      if (!content) return;
      var lines = content.querySelectorAll('.cm-line');
      if (!lines.length) return;
      var lastRect = lines[lines.length - 1].getBoundingClientRect();
      if (event.clientY <= lastRect.bottom + 4) return;
      var textLines = value.split('\n');
      var lastText = textLines[textLines.length - 1] || '';
      if (isObjectTailLine(lastText)) {
        var end = value.length;
        api.replaceRange(host, end, end, '\n');
        api.setSelection(host, end + 1, end + 1);
        notify();
      } else {
        api.setSelection(host, value.length, value.length);
      }
      api.focus(host);
    });
  }

  // The note a block reference is copied from: its id makes the reference
  // survive a rename, its title is the label the reader sees.
  window.setNoteContext = function (noteId, title) {
    noteContext.id = noteId == null ? '' : String(noteId);
    noteContext.title = title == null ? '' : String(title);
    if (host && noteContext.id) host.setAttribute('data-note-id', noteContext.id);
  };

  function showEditorToast(text) {
    var toast = document.createElement('div');
    toast.className = 'poznnote-editor-toast';
    toast.textContent = text;
    document.body.appendChild(toast);
    setTimeout(function () {
      toast.classList.add('is-leaving');
      setTimeout(function () { toast.remove(); }, 220);
    }, 2400);
  }
  window.poznoteShowToast = showEditorToast;

  function scrollContainer() {
    return host ? host.querySelector('.cm-scroller') : null;
  }

  function attachScrollListener() {
    var scroller = scrollContainer();
    if (!scroller || scroller.__poznoteScrollBound) return;
    scroller.__poznoteScrollBound = true;
    var frame = 0;
    scroller.addEventListener('scroll', function () {
      if (frame) return;
      frame = requestAnimationFrame(function () {
        frame = 0;
        if (window.Android && window.Android.onEditorScroll) {
          window.Android.onEditorScroll(window.getScrollFraction());
        }
      });
    }, { passive: true });
  }

  window.getScrollFraction = function () {
    var scroller = scrollContainer();
    if (!scroller) return 0;
    var max = scroller.scrollHeight - scroller.clientHeight;
    return max > 0 ? Math.max(0, Math.min(1, scroller.scrollTop / max)) : 0;
  };

  window.setScrollFraction = function (fraction) {
    var value = Math.max(0, Math.min(1, Number(fraction) || 0));
    requestAnimationFrame(function () {
      requestAnimationFrame(function () {
        var scroller = scrollContainer();
        if (!scroller) return;
        var max = scroller.scrollHeight - scroller.clientHeight;
        if (max > 0) scroller.scrollTop = value * max;
        attachScrollListener();
      });
    });
  };

  window.setReadOnly = function (readOnly) {
    if (host && api) {
      api.setReadOnly(host, !!readOnly);
      if (!readOnly) setTimeout(function () { api.focus(host); }, 60);
    }
  };

  window.setTheme = function (themeName) {
    document.documentElement.setAttribute('data-theme', themeName || 'light');
  };

  window.getContent = function () {
    return host && api ? api.getValue(host) : '';
  };

  window.setContent = function (value) {
    if (!host || !api) return;
    lastValue = value || '';
    api.setValue(host, value || '', { preserveSelection: false });
  };

  window.focusEditor = function () {
    if (host && api) api.focus(host);
  };

  function selectionBlock() {
    var selection = api.getSelectionOffsets(host) || { start: 0, end: 0 };
    var value = api.getValue(host) || '';
    var start = Math.max(0, Math.min(selection.start, value.length));
    var end = Math.max(start, Math.min(selection.end, value.length));
    var first = api.getLineAt(host, start);
    var lastAt = end > start ? end - 1 : end;
    var last = api.getLineAt(host, Math.max(first.from, Math.min(lastAt, value.length)));
    return { value: value, start: start, end: end, first: first, last: last };
  }

  function replaceBlock(range, text, firstDelta) {
    api.replaceRange(host, range.first.from, range.last.to, text);
    if (range.start === range.end) {
      var limit = range.first.from + text.length;
      var caret = Math.max(range.first.from, Math.min(limit, range.start + firstDelta));
      api.setSelection(host, caret, caret);
    } else {
      api.setSelection(host, range.first.from, range.first.from + text.length);
    }
  }

  function toggleHeading(level) {
    // Same heading level removes it; another level replaces it.
    var range = selectionBlock();
    var block = range.value.slice(range.first.from, range.last.to);
    var lines = block.split('\n');
    var marker = /^([ \t]{0,3})(#{1,6})([ \t]+)/;
    var target = new Array(level + 1).join('#') + ' ';
    var hasText = false;
    var allTarget = true;
    lines.forEach(function (line) {
      if (!line.trim()) return;
      hasText = true;
      var match = marker.exec(line);
      if (!match || match[2].length !== level) allTarget = false;
    });
    allTarget = hasText && allTarget;
    var changed = false;
    var firstDelta = 0;
    var next = lines.map(function (line, index) {
      if (!line.trim() && lines.length > 1) return line;
      var match = marker.exec(line);
      var replacement;
      if (allTarget) {
        if (!match) return line;
        replacement = match[1] + line.slice(match[0].length);
      } else if (match) {
        replacement = match[1] + target + line.slice(match[0].length);
      } else {
        replacement = target + line;
      }
      if (replacement !== line) {
        changed = true;
        if (index === 0) firstDelta = replacement.length - line.length;
      }
      return replacement;
    });
    if (changed) replaceBlock(range, next.join('\n'), firstDelta);
  }

  // The list marker CodeMirror's own grammar reads on a line, so "M. Dupont"
  // is text and not a lettered item. Same in the web editor (Poznote 7.4).
  function listItemsFor(range, lines) {
    var items = {};
    if (!api.getListItemAt) return items;
    var position = range.first.from;
    for (var index = 0; index < lines.length; index++) {
      items[index] = api.getListItemAt(host, position);
      position += lines[index].length + 1;
    }
    return items;
  }

  function stripLineMarkers(line, item) {
    var body = item ? line.slice(item.prefixLength) : line.trimStart();
    return body
      .replace(/^#{1,6}\s+/, '')
      .replace(/^[-*+]\s+\[[ xX]\]\s*/, '')
      .replace(/^\[[ xX]\]\s+/, '')
      .replace(/^[-*+]\s+/, '')
      .replace(/^\d{1,9}(?:\.\d+)*[.)]\s+/, '');
  }

  function isTaskLine(line) {
    return /^[ \t]*[-*+]\s+\[[ xX]\]\s+/.test(line);
  }

  function alphaMarker(index) {
    return String.fromCharCode(96 + Math.min(index, 26)) + '. ';
  }

  function romanMarker(index) {
    var n = index;
    var values = [1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1];
    var letters = ['m', 'cm', 'd', 'cd', 'c', 'xc', 'l', 'xl', 'x', 'ix', 'v', 'iv', 'i'];
    var value = '';
    for (var i = 0; i < values.length; i++) {
      while (n >= values[i]) {
        value += letters[i];
        n -= values[i];
      }
    }
    return value + '. ';
  }

  function toggleList(kind) {
    var range = selectionBlock();
    var block = range.value.slice(range.first.from, range.last.to);
    var lines = block.split('\n');
    var items = listItemsFor(range, lines);
    var hasText = false;
    var all = true;
    lines.forEach(function (line, index) {
      if (!line.trim()) return;
      hasText = true;
      var item = items[index];
      var matches = false;
      if (item) {
        if (kind === 'ul') matches = item.type === 'bullet' && !isTaskLine(line);
        else if (kind === 'ol') matches = item.type === 'number';
        else matches = item.type === 'bullet' && isTaskLine(line);
      }
      if (!matches) all = false;
    });

    var changed = false;
    var firstDelta = 0;
    var number = 0;
    var next = lines.map(function (line, index) {
      if (!line.trim() && lines.length > 1) return line;
      var indent = (line.match(/^[ \t]*/) || [''])[0];
      var replacement;
      if (lines.length === 1 && !line.trim()) {
        // The caret on an empty line starts the list there.
        replacement = (kind === 'ul' ? '- ' : kind === 'ol' ? '1. ' : '- [ ] ');
      } else if (hasText && all) {
        replacement = indent + stripLineMarkers(line, items[index]);
      } else {
        number++;
        var marker = kind === 'ul' ? '- ' : kind === 'ol' ? number + '. ' : '- [ ] ';
        replacement = indent + marker + stripLineMarkers(line, items[index]);
      }
      if (replacement !== line) {
        changed = true;
        if (index === 0) firstDelta = replacement.length - line.length;
      }
      return replacement;
    });
    if (changed) replaceBlock(range, next.join('\n'), firstDelta);
  }

  function toggleNumberedKind(kind) {
    var range = selectionBlock();
    var block = range.value.slice(range.first.from, range.last.to);
    var lines = block.split('\n');
    var items = listItemsFor(range, lines);
    var wanted = kind === 'lettered' ? /alpha$/ : /roman$/;
    var hasText = false;
    var all = true;
    lines.forEach(function (line, index) {
      if (!line.trim()) return;
      hasText = true;
      if (!items[index] || !wanted.test(items[index].type)) all = false;
    });

    if (lines.length === 1 && !lines[0].trim()) {
      replaceBlock(range, kind === 'lettered' ? 'a. ' : 'i. ', kind === 'lettered' ? 3 : 3);
      return;
    }

    var changed = false;
    var firstDelta = 0;
    var next;
    if (hasText && all) {
      next = lines.map(function (line, index) {
        if (!line.trim() && lines.length > 1) return line;
        var indent = (line.match(/^[ \t]*/) || [''])[0];
        return indent + stripLineMarkers(line, items[index]);
      });
    } else {
      var delim = '.';
      for (var d = 0; d < lines.length; d++) {
        var item = items[d];
        var markerMatch = item ? /([.)])$/.exec(item.marker) : /^\s*\d{1,9}([.)])\s/.exec(lines[d]);
        if (markerMatch) { delim = markerMatch[1]; break; }
      }
      var counters = [];
      next = lines.map(function (line, index) {
        if (!line.trim() && lines.length > 1) return line;
        var indent = (line.match(/^[ \t]*/) || [''])[0];
        counters = counters.filter(function (counter) { return counter.indent.length <= indent.length; });
        var counter = null;
        for (var c = 0; c < counters.length; c++) {
          if (counters[c].indent === indent) { counter = counters[c]; break; }
        }
        if (!counter) {
          counter = { indent: indent, value: 0 };
          counters.push(counter);
        }
        counter.value++;
        var marker = (kind === 'lettered' ? alphaMarker(counter.value) : romanMarker(counter.value)).replace(/\. $/, delim + ' ');
        return indent + marker + stripLineMarkers(line, items[index]);
      });
    }
    next.forEach(function (line, index) {
      if (line !== lines[index]) {
        changed = true;
        if (index === 0) firstDelta = line.length - lines[index].length;
      }
    });
    if (changed) replaceBlock(range, next.join('\n'), firstDelta);
  }

  function togglePrefix(prefix) {
    // Same prefix twice removes it from the selected lines.
    var range = selectionBlock();
    var block = range.value.slice(range.first.from, range.last.to);
    var lines = block.split('\n');
    var hasText = false;
    var all = true;
    lines.forEach(function (line) {
      if (!line.trim()) return;
      hasText = true;
      if (line.indexOf(prefix) !== 0) all = false;
    });
    all = hasText && all;
    var changed = false;
    var firstDelta = 0;
    var next = lines.map(function (line, index) {
      if (!line.trim() && lines.length > 1) return line;
      var replacement;
      if (all) {
        if (line.indexOf(prefix) !== 0) return line;
        replacement = line.slice(prefix.length);
      } else if (line.indexOf(prefix) === 0) {
        return line;
      } else {
        replacement = prefix + line;
      }
      if (replacement !== line) {
        changed = true;
        if (index === 0) firstDelta = replacement.length - line.length;
      }
      return replacement;
    });
    if (changed) replaceBlock(range, next.join('\n'), firstDelta);
  }

  function escapeAttribute(value) {
    return String(value).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  function copyText(text) {
    if (navigator.clipboard && navigator.clipboard.writeText && window.isSecureContext) {
      navigator.clipboard.writeText(text).catch(function () {});
      return;
    }
    var area = document.createElement('textarea');
    area.value = text;
    area.setAttribute('readonly', '');
    area.style.position = 'fixed';
    area.style.top = '-1000px';
    area.style.opacity = '0';
    document.body.appendChild(area);
    area.select();
    try { document.execCommand('copy'); } catch (e) { /* the id is in the note anyway */ }
    area.remove();
  }

  // Poznote 7.3: give the block under the caret " ^id" (or a "^id" line under
  // a table, a code block or a quote), then hand the embed line to Android
  // for the clipboard. The web version's js/note-embed.js does the same work
  // for its slash menu; its pure helpers are used here.
  window.copyBlockReference = function () {
    if (!host || !api || typeof window.poznoteBlockReferenceTarget !== 'function') return;
    var selection = api.getSelectionOffsets(host) || { start: 0, end: 0 };
    var source = api.getValue(host) || '';
    var offset = Math.min(selection.start, selection.end);
    var target = window.poznoteBlockReferenceTarget(source, offset);
    if (target.error) {
      showEditorToast(target.error === 'heading'
        ? 'Заголовок встраивается разделом: используйте встраивание заметки'
        : 'Поставьте курсор в абзац, пункт списка, таблицу, блок кода или цитату');
      return;
    }

    var id = target.id;
    if (!id) {
      id = window.poznoteNewBlockId(source);
      var lines = source.split('\n');
      var lineStart = 0;
      for (var i = 0; i < target.line; i++) lineStart += lines[i].length + 1;
      var text = lines[target.line];
      var lineEnd = lineStart + text.length;
      var from;
      var insert;
      if (target.mode === 'end') {
        from = lineStart + text.replace(/[ \t]+$/, '').length;
        insert = ' ^' + id;
      } else {
        from = lineEnd;
        var nextLine = target.line + 1 < lines.length ? lines[target.line + 1] : null;
        insert = '\n\n^' + id + (nextLine !== null && nextLine.trim() !== '' ? '\n' : '');
      }
      var kept = typeof api.replaceRangeKeepSelection === 'function'
        && api.replaceRangeKeepSelection(host, from, lineEnd, insert);
      if (!kept) api.replaceRange(host, from, lineEnd, insert);
    }

    var noteId = noteContext.id || host.getAttribute('data-note-id') || '';
    if (!/^\d+$/.test(noteId)) return;
    var label = (noteContext.title || 'Заметка') + ' › ^' + id;
    var marker = '<div class="note-embed" data-note-embed="' + escapeAttribute(noteId) + '" data-section="^' + escapeAttribute(id) + '">'
      + '<a class="note-embed-link" href="index.php?note=' + encodeURIComponent(noteId) + '">' + escapeAttribute(label) + '</a></div>';
    if (window.Android && typeof window.Android.onBlockReference === 'function') {
      window.Android.onBlockReference(marker);
    } else {
      copyText(marker);
      showEditorToast('Ссылка на блок скопирована');
    }
  };

  window.applyFormat = function (action) {
    if (!host || !api) return;
    switch (action) {
      case 'bold': api.wrapSelection(host, '**', '**'); break;
      case 'italic': api.wrapSelection(host, '*', '*'); break;
      case 'strikethrough': api.wrapSelection(host, '~~', '~~'); break;
      case 'inline-code': api.wrapSelection(host, '`', '`'); break;
      case 'h1': toggleHeading(1); break;
      case 'h2': toggleHeading(2); break;
      case 'list': toggleList('ul'); break;
      case 'ordered-list': toggleList('ol'); break;
      case 'lettered-list': toggleNumberedKind('lettered'); break;
      case 'roman-list': toggleNumberedKind('roman'); break;
      case 'checklist': toggleList('task'); break;
      case 'quote': togglePrefix('> '); break;
      case 'block-reference': window.copyBlockReference(); break;
      case 'code-block': api.wrapSelection(host, '```\n', '\n```'); break;
      case 'link': api.replaceRange(host, api.getSelectionOffsets(host).start, api.getSelectionOffsets(host).end, '[' + window.EditorI18n.t('linkText') + '](https://)'); break;
      case 'undo': api.undo(host); break;
      case 'redo': api.redo(host); break;
      default: break;
    }
    notify();
  };

  function insertBlockText(text) {
    if (!host || !api) return;
    var selection = api.getSelectionOffsets(host) || { start: 0, end: 0 };
    var value = api.getValue(host) || '';
    var before = value.slice(0, selection.start);
    var prefix = before.length && before.charAt(before.length - 1) !== '\n' ? '\n' : '';
    var block = prefix + text + '\n';
    api.replaceRange(host, selection.start, selection.end, block);
    var caret = selection.start + block.length;
    api.setSelection(host, caret, caret);
    api.focus(host);
    notify();
  }

  function isObjectSnippet(text) {
    var s = String(text || '').trim();
    if (!s) return false;
    return /^!\[/.test(s) ||
      /^<(?:div|table|pre|video|audio|iframe|details)\b/i.test(s) ||
      /^\[[^\]]*\]\([^)]*\/attachments\//i.test(s) ||
      /^(`{3,}|~{3,})/.test(s) ||
      (s.indexOf('\n') !== -1 && /^\|/.test(s));
  }

  window.insertImage = function (url, alt) {
    insertBlockText('![' + (alt || '') + '](' + url + ')');
  };

  window.insertText = function (text) {
    if (!host || !api) return;
    if (isObjectSnippet(text)) {
      insertBlockText(text);
      return;
    }
    var selection = api.getSelectionOffsets(host) || { start: 0, end: 0 };
    api.replaceRange(host, selection.start, selection.end, text);
    notify();
  };

  window.insertInlineCode = function () {
    if (!host || !api) return;
    api.wrapSelection(host, '`', '`');
    notify();
  };

  window.insertCodeBlock = function (language) {
    if (!host || !api) return;
    var lang = (language || '').replace(/[^A-Za-z0-9_+.#-]/g, '');
    var selection = api.getSelectionOffsets(host) || { start: 0, end: 0 };
    var value = api.getValue(host) || '';
    var before = value.slice(0, selection.start);
    var prefix = before.length && before.charAt(before.length - 1) !== '\n' ? '\n' : '';
    var block = prefix + '```' + lang + '\n\n```\n\n';
    api.replaceRange(host, selection.start, selection.end, block);
    var caret = selection.start + block.length;
    api.setSelection(host, caret, caret);
    notify();
  };
})();
