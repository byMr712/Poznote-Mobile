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
      toggleDetails: 'Details'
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
      toggleDetails: 'Подробности'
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
})();
