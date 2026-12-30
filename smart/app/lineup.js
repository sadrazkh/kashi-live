// What changes after this app was put on the TV: the reviewed channels that the Android app takes too (branch lineup-v1, docs/LINEUP22.md),
// and the viewer's own list anew. Once a day, and quietly: a TV that is not let there keeps what it has.
(function (K) {
  'use strict';
  var FROM = 'https://raw.githubusercontent.com/sadrazkh/kashi-live/lineup-v1/', HOUR = 36e5, DAY = 24 * HOUR, MOST = 65536, OWN_MOST = 4e6;

  function text(url, most) {
    return K.within(20000, url, function (ok, no) {
      fetch(url, { cache: 'no-store' }).then(function (r) { if (!r.ok) throw new Error(url + ': ' + r.status); return r.text(); })
        .then(function (t) { if (t.length > most) throw new Error(url + ' is too long'); return t; }).then(ok, no);
    });
  }
  function rows(file) { return text(FROM + file, MOST).then(function (t) { var o = JSON.parse(t); if (!Array.isArray(o)) throw new Error(file + ' is no list'); return o; }); }
  /** A time that is further off than it was ever set was set by a clock that was wrong. */
  function due(next, now) { return !(next > now && next - now <= DAY); }

  K.lineup = {
    /** → whether channels came that were not there. [now]: asked for by the viewer, so not only once a day. */
    check: function (now) {
      var was = K.store.get('lineup', {}), at = Date.now();
      if (!now && !due(was.next, at)) return Promise.resolve(false);
      K.store.set('lineup', { at: was.at, next: at + HOUR, rows: was.rows, links: was.links });
      return Promise.all([rows('channels.json'), rows('links.json'), K.catalog.load()]).then(function (o) {
        K.store.set('lineup', { at: at, next: at + DAY, rows: o[0], links: o[1] });
        var came = K.catalog.add(o[0], o[1]); if (came) K.lineup.came();
        return came;
      });
    },
    /** Told when channels came by themselves (ui.js). */
    came: function () {},
    /** The day it was last asked, or 0. */
    at: function () { return K.store.get('lineup', {}).at || 0; },

    /** The viewer's own list from its address. → how many channels it has. */
    own: function (url) {
      return text(url, OWN_MOST).then(function (t) {
        if (t.indexOf('#EXTINF') < 0) throw new Error('no list');
        return K.catalog.load().then(function () { var n = K.catalog.setMine(t); K.store.set('own', { url: url, next: Date.now() + DAY }); return n; });
      });
    },
    ownUrl: function () { return K.store.get('own', {}).url || ''; },
    forget: function () { K.store.set('own', {}); K.catalog.setMine(''); },

    start: function () {
      function turn() {
        var own = K.store.get('own', {});
        K.lineup.check().catch(function () {}).then(function () { if (own.url && due(own.next, Date.now())) return K.lineup.own(own.url); }).catch(function () {});
      }
      setTimeout(turn, 4000); setInterval(turn, HOUR);
    }
  };
})(window.Kashi = window.Kashi || {});
