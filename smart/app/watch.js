// The channel that is on, one at a time, with its sources. One that shows nothing gives way to the next by itself.
(function (K) {
  'use strict';
  var SLOW = 12000, KEPT = 200;                            // how long a source may show nothing; of how many channels the source that played is kept
  var host = null, video = null, on = null, last = null, before = null, late = 0, heard = [], turn = 0;
  // on: { id, channel, scope, q, list, sources, source, tried, state, said, seen }

  function tell() { var n = K.watch.now(); heard.forEach(function (fn) { fn(n); }); }
  function says(state, said) { if (!on) return; on.state = state; on.said = said || ''; K.platform.stayAwake(state === 'playing' || state === 'loading'); tell(); }
  function drop() { if (video) { try { video.destroy(); } catch (e) { /* it was gone already */ } video = null; } }
  function shut() { turn++; clearTimeout(late); drop(); }

  /** Begins what is in on.sources[on.source]. */
  function begin() {
    var mine = ++turn;
    function slow() { clearTimeout(late); late = setTimeout(function () { failed(mine); }, SLOW); }
    drop(); says('loading'); slow();
    try {
      video = K.platform.video(host);
      video.onstate(function (state) {
        if (mine !== turn || !on) return;
        if (state === 'error' || state === 'ended') return failed(mine);           // a live one that ends has broken off
        if (state === 'playing') { clearTimeout(late); on.tried = 0; good(); if (!on.seen) { on.seen = true; K.catalog.seen(on.id); } }
        // one that stands still after it played gives way too
        if (state === 'loading' && on.state !== 'loading') slow();
        if (state !== on.state) says(state);
      });
      video.play(on.sources[on.source].url, { live: true });
    } catch (e) { setTimeout(function () { failed(mine); }, 0); }
  }
  /** The next source by itself, until each had its turn. */
  function failed(mine) {
    if (mine !== turn || !on) return;
    clearTimeout(late); turn++;
    if (++on.tried < on.sources.length) { on.source = (on.source + 1) % on.sources.length; return begin(); }
    drop(); says('error', K.tx('این شبکه الان پخش نمی‌شود', 'This channel is not playing right now'));
  }
  /** The source that played is where this channel begins the next time; the first one needs no note. */
  function good() {
    var all = K.store.get('good', []).filter(function (g) { return g[0] !== on.id; }), url = on.sources[on.source].url, was = K.store.get('good', []).length;
    if (on.source) all.unshift([on.id, url]);
    if (on.source || all.length !== was) K.store.set('good', all.slice(0, KEPT));
  }

  function tune(c, scope, q, list) {
    if (last && last.id !== c.id) before = last;
    last = { id: c.id, scope: scope, q: q }; shut();
    var some = c.sources.slice(), dash = function (s) { return /\.mpd(\?|$)/i.test(s.url); }, start = 0;
    // DASH is Tizen's to play; elsewhere it is the last thing to try
    if (K.platform.kind !== 'tizen') some = some.filter(function (s) { return !dash(s); }).concat(some.filter(dash));
    K.store.get('good', []).forEach(function (g) { if (g[0] === c.id) some.forEach(function (s, i) { if (s.url === g[1]) start = i; }); });
    on = { id: c.id, channel: c, scope: scope, q: q, list: list, sources: some, source: start, tried: 0, state: 'loading', said: '' };
    if (some.length) begin(); else says('error', K.tx('این شبکه نشانی ندارد', 'This channel has no address'));
  }
  /** What is in the way, in both languages. */
  function no(fa, en) { var e = new Error(en); e.fa = fa; e.en = en; return Promise.reject(e); }
  function step(by) {
    var ids = on.list, i = ids.indexOf(on.id), n = ids.length;
    for (var k = 1; k < n; k++) { var c = K.catalog.get(ids[((i + by * k) % n + n) % n]); if (c && c.id !== on.id) { tune(c, on.scope, on.q, ids); return Promise.resolve(); } }
    return no('شبکه‌ی دیگری در این فهرست نیست', 'There is no other channel in this list');
  }

  K.watch = {
    bind: function (element) { host = element; },
    on: function (fn) { heard.push(fn); },
    /** [scope] and [q]: the list it was chosen from, whose next one is then the next one here. */
    channel: function (id, scope, q) {
      return K.catalog.load().then(function () {
        var c = K.catalog.get(id), ids; scope = scope || ''; q = q || '';
        if (!c) return no('این شبکه دیگر در فهرست نیست', 'This channel is no longer in the list');
        ids = K.catalog.list(scope, q).map(function (x) { return x.id; });
        if (ids.indexOf(id) < 0) { scope = c.mine ? 'mine' : ''; q = ''; ids = K.catalog.list(scope, '').map(function (x) { return x.id; }); }
        tune(c, scope, q, ids);
      });
    },
    do: function (what) {
      if (what === 'stop') { if (on) { shut(); on = null; K.platform.stayAwake(false); tell(); } return Promise.resolve(); }
      if (what === 'last') return before ? K.watch.channel(before.id, before.scope, before.q) : no('هنوز شبکه‌ای عوض نشده', 'The channel has not been changed yet');
      if (!on) return no('الان چیزی پخش نمی‌شود', 'Nothing is playing right now');
      if (what === 'toggle') what = on.state === 'paused' || on.state === 'error' ? 'play' : 'pause';
      if (what === 'play') {
        // one that gave up is begun again
        if (on.state === 'error') { on.tried = 0; if (on.sources.length) begin(); } else if (video && on.state === 'paused') { video.resume(); says('playing'); }
      } else if (what === 'pause') { if (video && on.state === 'playing') { video.pause(); says('paused'); } } else if (what === 'next' || what === 'prev') return step(what === 'next' ? 1 : -1);
      else if (what === 'source') {
        if (on.sources.length < 2) return no('این شبکه منبع دیگری ندارد', 'This channel has no other source');
        on.source = (on.source + 1) % on.sources.length; on.tried = 0; begin();
      }
      return Promise.resolve();
    },
    now: function () {
      return on && { id: on.id, state: on.state, title: K.catalog.name(on.channel), channel: on.channel, scope: on.scope, q: on.q, sources: on.sources.length, source: on.source + 1, quality: (on.sources[on.source] || {}).quality || '', said: on.said };
    }
  };
})(window.Kashi = window.Kashi || {});
