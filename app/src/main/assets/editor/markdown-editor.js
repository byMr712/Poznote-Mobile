(function () {
  'use strict';

  var api = window.PoznoteMarkdownCodeMirror;
  var host = null;
  var lastValue = '';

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
    attachScrollListener();
    setTimeout(function () { api.focus(host); attachScrollListener(); }, 80);
  };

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

  window.applyFormat = function (action) {
    if (!host || !api) return;
    switch (action) {
      case 'bold': api.wrapSelection(host, '**', '**'); break;
      case 'italic': api.wrapSelection(host, '*', '*'); break;
      case 'strikethrough': api.wrapSelection(host, '~~', '~~'); break;
      case 'inline-code': api.wrapSelection(host, '`', '`'); break;
      case 'h1': toggleHeading(1); break;
      case 'h2': toggleHeading(2); break;
      case 'list': togglePrefix('- '); break;
      case 'ordered-list': togglePrefix('1. '); break;
      case 'checklist': togglePrefix('- [ ] '); break;
      case 'quote': togglePrefix('> '); break;
      case 'code-block': api.wrapSelection(host, '```\n', '\n```'); break;
      case 'link': api.replaceRange(host, api.getSelectionOffsets(host).start, api.getSelectionOffsets(host).end, '[' + window.EditorI18n.t('linkText') + '](https://)'); break;
      case 'undo': api.undo(host); break;
      case 'redo': api.redo(host); break;
      default: break;
    }
    notify();
  };

  window.insertImage = function (url, alt) {
    if (!host || !api) return;
    var selection = api.getSelectionOffsets(host) || { start: 0, end: 0 };
    api.replaceRange(host, selection.start, selection.end, '![' + (alt || '') + '](' + url + ')');
    notify();
  };

  window.insertText = function (text) {
    if (!host || !api) return;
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
