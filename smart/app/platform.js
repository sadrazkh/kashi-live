(function (K) {
  'use strict';
  // Which TV this is. Each platform-*.js has left its own in K.platforms; what they share is here.
  var P = K.platforms = K.platforms || {};

  /** [f](ok, no) with an end to it: a TV that never answers must not keep the page waiting. */
  K.within = function (ms, what, f) {
    return new Promise(function (ok, no) {
      var late = setTimeout(function () { no(new Error(what + ': no answer')); }, ms);
      function done(g) { return function (v) { clearTimeout(late); g(v); }; }
      var fail = done(function (e) { no(e instanceof Error ? e : new Error(what + ': ' + ((e && (e.errorText || e.message || e.name)) || e))); });
      try { f(done(ok), fail); } catch (e) { fail(e); }
    });
  };

  K.platform = P.tizen || P.webos || P.browser;
})(window.Kashi = window.Kashi || {});
