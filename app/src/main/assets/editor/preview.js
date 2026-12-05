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
      if (lineNumbers) {
        enableCodeLineNumbers(code);
      } else {
        disableCodeLineNumbers(code);
      }
    });
  }

  function enableCodeLineNumbers(code) {
    if (code.classList.contains('code-line-numbers')) return;
    var text = code.textContent || '';
    if (text.charAt(text.length - 1) === '\n') text = text.slice(0, -1);
    var lines = text.split('\n');
    code.textContent = '';
    lines.forEach(function (line) {
      var span = document.createElement('span');
      span.className = 'code-line';
      // Keep empty lines as tall as the others.
      span.textContent = line.length ? line : '\u00A0';
      code.appendChild(span);
    });
    code.classList.add('code-line-numbers');
    code.style.setProperty('--code-line-number-digits', Math.max(2, String(lines.length).length) + 'ch');
  }

  function disableCodeLineNumbers(code) {
    if (!code.classList.contains('code-line-numbers')) return;
    var lines = [];
    code.querySelectorAll('.code-line').forEach(function (line) {
      lines.push(line.textContent === '\u00A0' ? '' : line.textContent);
    });
    code.textContent = lines.join('\n');
    code.classList.remove('code-line-numbers');
    code.style.removeProperty('--code-line-number-digits');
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
