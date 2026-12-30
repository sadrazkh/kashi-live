// The TV's two languages, Persian first, its English beside it.
(function (K) {
  'use strict';
  var ALL = ['fa', 'en'], heard = [];
  function kept() { try { return JSON.parse(localStorage.getItem('live.lang')); } catch (e) { return null; } }      // before store.js is there
  var now = ALL.indexOf(kept()) < 0 ? 'fa' : kept();
  function dress() {
    if (typeof document === 'undefined') return;
    document.documentElement.lang = now; document.documentElement.dir = now === 'en' ? 'ltr' : 'rtl';
  }

  K.lang = function () { return now; };
  /** Another language for the TV: kept, and told to who asked for it with K.onLang. */
  K.setLang = function (l) {
    if (ALL.indexOf(l) < 0 || l === now) return;
    now = l; K.store.set('lang', l); dress();
    heard.forEach(function (fn) { fn(l); });
  };
  K.onLang = function (fn) { heard.push(fn); };
  K.txIn = function (lang, fa, en) { return lang === 'en' ? en : fa; };
  K.tx = function (fa, en) { return K.txIn(now, fa, en); };
  /** Numbers as they are read in that language. */
  K.digits = function (s, lang) { return (lang || now) === 'en' ? String(s) : String(s).replace(/\d/g, function (d) { return '۰۱۲۳۴۵۶۷۸۹'.charAt(d); }); };
  dress();
})(window.Kashi = window.Kashi || {});
