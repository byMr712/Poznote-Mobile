(function () {
  'use strict';
  var lang = new URLSearchParams(window.location.search).get('lang') || 'en';
  var translations = {
    en: {
      placeholder: 'Start writing…',
      loadError: 'Could not load the Markdown editor.',
      linkText: 'link',
      newTask: 'New item',
      zoomOut: 'Zoom out',
      zoomReset: 'Reset zoom',
      zoomIn: 'Zoom in',
      close: 'Close',
      loading: 'Loading editor…',
      excalidrawOpenError: 'Could not open Excalidraw: ',
      excalidrawNotReady: 'The editor is not ready yet',
      excalidrawSaveError: 'Could not pass the diagram: ',
      excalidrawExportError: 'Could not export the diagram: ',
      excalidrawLocalSaveError: 'Save error: ',
      toggleDetails: 'Details',
      copyCode: 'Copy code',
      copiedCode: 'Copied'
    },
    ru: {
      placeholder: 'Начни писать…',
      loadError: 'Не удалось загрузить редактор Markdown.',
      linkText: 'ссылка',
      newTask: 'Новый пункт',
      zoomOut: 'Уменьшить',
      zoomReset: 'Сбросить масштаб',
      zoomIn: 'Увеличить',
      close: 'Закрыть',
      loading: 'Загрузка редактора…',
      excalidrawOpenError: 'Не удалось открыть Excalidraw: ',
      excalidrawNotReady: 'Редактор ещё не готов',
      excalidrawSaveError: 'Не удалось передать схему: ',
      excalidrawExportError: 'Не удалось экспортировать схему: ',
      excalidrawLocalSaveError: 'Ошибка сохранения: ',
      toggleDetails: 'Подробности',
      copyCode: 'Копировать код',
      copiedCode: 'Скопировано'
    }
  };
  var current = translations[lang] || translations.en;
  document.documentElement.lang = lang;
  window.EditorI18n = {
    lang: lang,
    t: function (key) {
      return current[key] || translations.en[key] || key;
    }
  };
  var upstreamKeys = {
    'editor.toggle_details': 'toggleDetails'
  };
  // Upstream CodeMirror/parser read window.t; bridge only the keys we ship.
  if (typeof window.t !== 'function') {
    window.t = function (key, params, fallback) {
      var mapped = upstreamKeys[key];
      if (mapped) return window.EditorI18n.t(mapped);
      return fallback !== undefined ? fallback : key;
    };
  }
  window.poznoteCodeBlockCopyIcons = window.poznoteCodeBlockCopyIcons || {
    copy: '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"></rect><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"></path></svg>',
    check: '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"></polyline></svg>'
  };
  window.poznoteCopyText = function (text) {
    var value = String(text == null ? '' : text);
    if (window.Android && typeof window.Android.copyText === 'function') {
      window.Android.copyText(value);
      return true;
    }
    if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
      navigator.clipboard.writeText(value).catch(function () {});
      return true;
    }
    try {
      var ta = document.createElement('textarea');
      ta.value = value;
      ta.style.position = 'fixed';
      ta.style.opacity = '0';
      document.body.appendChild(ta);
      ta.select();
      document.execCommand('copy');
      ta.remove();
      return true;
    } catch (e) {
      return false;
    }
  };
})();
