(function (K) {
  'use strict';
  // LG, webOS TV 4.0 and newer. The TV's own services are asked over its bus; only those LG documents for every app.
  var Bridge = window.WebOSServiceBridge || window.PalmServiceBridge, system = window.webOSSystem || window.PalmSystem;
  if (!Bridge) return;

  var held = [];                                           // a bridge that is collected never answers
  /** One question to a service of the TV. [each]: a subscription, told of every answer. */
  function luna(uri, args, each) {
    return K.within(6000, uri, function (ok, no) {
      var b = new Bridge(); held.push(b);
      function free() { if (!each) held.splice(held.indexOf(b), 1); }
      b.onservicecallback = function (said) {
        var o; try { o = JSON.parse(said); } catch (e) { o = {}; }
        var bad = o.returnValue === false || o.errorCode;
        if (each && !bad) each(o);
        free();
        if (bad) no(o); else ok(o);
      };
      b.call(uri, JSON.stringify(args || {}));
    });
  }

  // 33 and 34 are the channel keys; LG's list of keys leaves them out
  var KEYS = { 37: 'left', 38: 'up', 39: 'right', 40: 'down', 13: 'ok', 461: 'back', 415: 'play', 19: 'pause', 413: 'stop', 417: 'next', 412: 'prev', 10252: 'toggle',
    403: 'red', 404: 'green', 405: 'yellow', 406: 'blue', 33: 'chup', 34: 'chdown', 457: 'info', 458: 'guide' };
  var about = {}, net = null;

  (K.platforms = K.platforms || {}).webos = {
    kind: 'webos',
    name: function () { return ['LG', about.modelName, 'webOS TV', about.sdkVersion].filter(Boolean).join(' '); },
    ready: function () {
      luna('luna://com.palm.connectionmanager/getStatus', { subscribe: true }, function (o) { if (typeof o.isInternetConnectionAvailable === 'boolean') net = o.isInternetConnectionAvailable; }).catch(function () {});
      return luna('luna://com.webos.service.tv.systemproperty/getSystemInfo', { keys: ['modelName', 'sdkVersion'] }).then(function (o) { about = o; }, function () {});
    },
    keyOf: function (e) { return KEYS[e.keyCode] || K.digitOf(e.keyCode); },
    /** From webOS TV 6 the TV asks first; an older one shows its own home. */
    exit: function () { if (system && system.platformBack) system.platformBack(); else window.close(); },
    online: function () { return net === null ? navigator.onLine !== false : net; },
    video: function (host) { return K.videoTag(host, { release: true }); },
    /** webOS has no such word for apps; its screensaver keeps away from a video that fills the screen by itself. */
    stayAwake: function () {}
  };
})(window.Kashi = window.Kashi || {});
