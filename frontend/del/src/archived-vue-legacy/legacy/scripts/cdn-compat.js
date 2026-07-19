/**
 * cdn-compat.js — 浏览器 CDN 兼容补丁
 * 1. 抑制 Tailwind CDN production warning
 * 2. 修复 MutationObserver.observe 参数非 Node 的运行时错误
 * 3. echarts CDN 加载失败时提供 no-op stub，防止页面脚本崩溃
 * 必须在 Tailwind CDN 脚本之前加载。
 */
(function () {
  window.tailwind = window.tailwind || {};

  /* ---- 1. 抑制 Tailwind CDN production warning ---- */
  var originalWarn = console.warn;
  console.warn = function () {
    var msg = Array.prototype.join.call(arguments, ' ');
    if (msg.indexOf('cdn.tailwindcss.com') !== -1) return;
    if (msg.indexOf('should not be used in production') !== -1) return;
    originalWarn.apply(console, arguments);
  };

  /* ---- 2. 修复 MutationObserver.observe 参数错误 ---- */
  var OriginalMO = window.MutationObserver;
  if (OriginalMO) {
    function PatchedMutationObserver(callback) {
      var observer = new OriginalMO(callback);
      var originalObserve = observer.observe;
      observer.observe = function (target, options) {
        if (!target || typeof target.nodeType !== 'number') {
          return undefined;
        }
        return originalObserve.call(this, target, options);
      };
      return observer;
    }
    PatchedMutationObserver.prototype = OriginalMO.prototype;
    window.MutationObserver = PatchedMutationObserver;
  }

  /* ---- 3. echarts CDN 加载失败保护 ---- */
  function noop() {}

  function noopChart() {
    return {
      setOption: noop,
      resize: noop,
      dispose: noop,
      clear: noop,
      on: noop,
      off: noop,
      showLoading: noop,
      hideLoading: noop,
      getOption: function () { return {}; }
    };
  }

  function LinearGradient(x0, y0, x1, y1, colorStops, globalCoord) {
    return {
      type: 'linear',
      x: x0,
      y: y0,
      x2: x1,
      y2: y1,
      colorStops: colorStops || [],
      global: !!globalCoord
    };
  }

  function ensureEchartsFallback() {
    if (window.echarts) {
      window.echarts.graphic = window.echarts.graphic || {};
      window.echarts.graphic.LinearGradient = window.echarts.graphic.LinearGradient || LinearGradient;
      return;
    }

    window.echarts = {
      init: noopChart,
      dispose: noop,
      connect: noop,
      disconnect: noop,
      registerMap: noop,
      registerTheme: noop,
      getInstanceByDom: function () { return null; },
      getMap: function () { return null; },
      graphic: {
        LinearGradient: LinearGradient,
        clipPointsByRect: function () { return []; },
        clipRectByRect: function () { return null; }
      }
    };
  }

  ensureEchartsFallback();
  window.addEventListener('load', ensureEchartsFallback);
})();
