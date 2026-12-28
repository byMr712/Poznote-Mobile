(function () {
  'use strict';

  window.POZNOTE_CONFIG = window.POZNOTE_CONFIG || {};
  window.POZNOTE_CONFIG.attachmentLinksAsCards = false;

  var content = document.getElementById('content');

  function renderMath() {
    if (typeof katex === 'undefined') return;
    document.querySelectorAll('[data-math]').forEach(function (node) {
      var value = node.getAttribute('data-math') || '';
      if (!value) return;
      try {
        katex.render(value, node, {
          throwOnError: false,
          displayMode: node.classList.contains('math-block') || node.classList.contains('math-display')
        });
      } catch (e) {}
    });
  }

  function renderMermaid(themeName) {
    if (typeof mermaid === 'undefined') return;
    var nodes = document.querySelectorAll('.mermaid');
    if (!nodes.length) return;
    Array.prototype.forEach.call(nodes, function (node, index) {
      if (!node.getAttribute('data-mermaid-source')) {
        node.setAttribute('data-mermaid-source', node.textContent || '');
      }
      node.setAttribute('data-mermaid-index', String(index));
    });
    try {
      mermaid.initialize({
        startOnLoad: false,
        securityLevel: 'strict',
        theme: themeName === 'light' || themeName === 'sepia' ? 'default' : 'dark'
      });
      mermaid.run({ nodes: Array.prototype.slice.call(nodes) }).catch(function () {});
    } catch (e) {}
  }

  window.renderMarkdown = function (value, themeName, baseUrl, preserveScroll, codeLineNumbers, codeWordWrap) {
    var base = document.getElementById('base');
    if (base && baseUrl) base.href = baseUrl;
    var scrollY = preserveScroll ? (window.scrollY || document.documentElement.scrollTop || 0) : 0;
    document.documentElement.setAttribute('data-theme', themeName || 'light');
    try {
      content.innerHTML = window.parseMarkdown ? window.parseMarkdown(value || '') : escapeHtml(value || '');
    } catch (e) {
      content.innerHTML = '<pre>' + escapeHtml(value || '') + '</pre>';
    }
    renderMath();
    renderMermaid(themeName);
    applyCodeBlockAppearance(codeLineNumbers === true, codeWordWrap !== false);
    attachCopyButtons();
    document.querySelectorAll('a').forEach(function (a) {
      a.setAttribute('target', '_blank');
      a.setAttribute('rel', 'noopener');
    });
    document.querySelectorAll('input[type="checkbox"]').forEach(function (box) {
      box.addEventListener('change', function () {
        var li = box.closest('li');
        if (li) li.style.textDecoration = box.checked ? 'line-through' : '';
      });
    });
    window.scrollTo(0, scrollY);
  };

  // The account's code-block preferences, shared with the Poznote web UI:
  // line numbers and wrapping long lines. The parser emits plain <pre><code>,
  // so the gutter lines are built here and CSS numbers them.
  function applyCodeBlockAppearance(lineNumbers, wordWrap) {
    document.body.classList.toggle('code-block-line-numbers', lineNumbers);
    document.body.classList.toggle('code-block-no-wrap', !wordWrap);
    document.querySelectorAll('#content pre > code').forEach(function (code) {
      if (code.classList.contains('language-mermaid') ||
          code.classList.contains('lang-mermaid') ||
          code.classList.contains('mermaid')) {
        return;
      }
      // A bare block (no language label) holds text, not code: Poznote 7.1
      // gives it no line-number gutter even when the account setting is on.
      if (lineNumbers && !isUntaggedCodeBlock(code)) {
        enableCodeLineNumbers(code);
      } else {
        disableCodeLineNumbers(code);
      }
    });
  }

  function isUntaggedCodeBlock(code) {
    var pre = code.parentElement;
    var language = (code.getAttribute('data-language') ||
      (pre ? pre.getAttribute('data-language') : '') || '').trim();
    if (language) return false;
    return !/(?:^|\s)(?:language|lang)-\S+/.test(code.className || '');
  }

  // Split a code block into one document fragment per line while keeping the
  // inline markup (bold, italic, underline, highlight, colours) inside each
  // line. Text nodes are split at newlines; open elements are cloned on the
  // next line so a span that crosses a newline stays valid.
  function splitCodeElementIntoLines(code) {
    var lines = [];
    var current = document.createDocumentFragment();
    var openStack = [];

    function appendTarget() {
      return openStack.length ? openStack[openStack.length - 1] : current;
    }

    function newLine() {
      lines.push(current);
      current = document.createDocumentFragment();
      var previousChain = openStack;
      openStack = [];
      var parent = current;
      for (var i = 0; i < previousChain.length; i++) {
        var clone = previousChain[i].cloneNode(false);
        parent.appendChild(clone);
        openStack.push(clone);
        parent = clone;
      }
    }

    function walk(node) {
      if (node.nodeType === Node.TEXT_NODE) {
        var parts = (node.nodeValue || '').split('\n');
        for (var i = 0; i < parts.length; i++) {
          if (i > 0) newLine();
          if (parts[i]) appendTarget().appendChild(document.createTextNode(parts[i]));
        }
        return;
      }
      if (node.nodeType !== Node.ELEMENT_NODE) return;
      if (node.tagName === 'BR') {
        newLine();
        return;
      }
      var clone = node.cloneNode(false);
      appendTarget().appendChild(clone);
      openStack.push(clone);
      for (var child = node.firstChild; child; child = child.nextSibling) {
        walk(child);
      }
      openStack.pop();
    }

    for (var child = code.firstChild; child; child = child.nextSibling) {
      walk(child);
    }
    lines.push(current);
    return lines;
  }

  function enableCodeLineNumbers(code) {
    if (code.classList.contains('code-line-numbers')) return;
    var lines = splitCodeElementIntoLines(code);
    // A trailing newline yields a final empty fragment; don't number it.
    if (lines.length > 1 && !lines[lines.length - 1].hasChildNodes()) {
      lines.pop();
    }
    if (lines.length < 2) return;
    var wrapped = document.createDocumentFragment();
    lines.forEach(function (line) {
      var span = document.createElement('span');
      span.className = 'code-line';
      span.appendChild(line);
      // A newline inside the span keeps blank lines one row tall and makes
      // manual selection copy lossless (same structure as the web UI).
      span.appendChild(document.createTextNode('\n'));
      wrapped.appendChild(span);
    });
    code.textContent = '';
    code.appendChild(wrapped);
    code.classList.add('code-line-numbers');
    code.style.setProperty('--code-line-number-digits', Math.max(2, String(lines.length).length) + 'ch');
  }

  function disableCodeLineNumbers(code) {
    if (!code.classList.contains('code-line-numbers')) return;
    var lines = [];
    for (var child = code.firstChild; child; child = child.nextSibling) {
      if (child.nodeType === Node.ELEMENT_NODE && child.classList && child.classList.contains('code-line')) {
        lines.push(child);
      }
    }
    var fragment = document.createDocumentFragment();
    lines.forEach(function (line, index) {
      while (line.firstChild) fragment.appendChild(line.firstChild);
      if (index < lines.length - 1) fragment.appendChild(document.createTextNode('\n'));
    });
    code.textContent = '';
    code.appendChild(fragment);
    code.classList.remove('code-line-numbers');
    code.style.removeProperty('--code-line-number-digits');
  }

  function attachCopyButtons() {
    var icons = window.poznoteCodeBlockCopyIcons;
    if (!icons) return;
    document.querySelectorAll('#content pre').forEach(function (pre) {
      var code = pre.querySelector('code');
      if (!code) return;
      if (code.classList.contains('language-mermaid') ||
          code.classList.contains('lang-mermaid') ||
          code.classList.contains('mermaid')) {
        return;
      }
      if (pre.querySelector('.code-block-copy-btn')) return;
      var btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'code-block-copy-btn';
      btn.title = window.EditorI18n.t('copyCode');
      btn.setAttribute('aria-label', btn.title);
      btn.innerHTML = icons.copy;
      btn.addEventListener('click', function (event) {
        event.preventDefault();
        event.stopPropagation();
        var text = (code.textContent || '').replace(/\n$/, '');
        if (typeof window.poznoteCopyText === 'function' && window.poznoteCopyText(text)) {
          btn.classList.add('copied');
          btn.innerHTML = icons.check;
          clearTimeout(btn.__copyTimer);
          btn.__copyTimer = setTimeout(function () {
            btn.classList.remove('copied');
            btn.innerHTML = icons.copy;
          }, 1500);
        }
      });
      pre.appendChild(btn);
    });
  }

  function escapeHtml(text) {
    return String(text).replace(/[&<>"']/g, function (ch) {
      return ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[ch];
    });
  }

  function scrollingElement() {
    return document.scrollingElement || document.documentElement;
  }

  window.getScrollFraction = function () {
    var el = scrollingElement();
    var max = el.scrollHeight - el.clientHeight;
    return max > 0 ? Math.max(0, Math.min(1, el.scrollTop / max)) : 0;
  };

  window.setScrollFraction = function (fraction) {
    var value = Math.max(0, Math.min(1, Number(fraction) || 0));
    requestAnimationFrame(function () {
      requestAnimationFrame(function () {
        var el = scrollingElement();
        var max = el.scrollHeight - el.clientHeight;
        if (max > 0) el.scrollTop = value * max;
      });
    });
  };

  var scrollFrame = 0;
  window.addEventListener('scroll', function () {
    if (scrollFrame) return;
    scrollFrame = requestAnimationFrame(function () {
      scrollFrame = 0;
      if (window.Android && window.Android.onEditorScroll) {
        window.Android.onEditorScroll(window.getScrollFraction());
      }
    });
  }, { passive: true });
})();
