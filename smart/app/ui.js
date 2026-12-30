// What is seen on the TV, and what the remote stands on. Every press comes in by K.ui.key.
(function (K) {
  'use strict';
  var tx = K.tx, num = K.digits;
  function id(name) { return document.getElementById(name); }

  /** el('div.row', {onok, ...}, children): "f" among its classes is a place the remote can stand on. */
  function el(what, more) {
    var parts = what.split('.'), e = document.createElement(parts[0]);
    if (parts.length > 1) e.className = parts.slice(1).join(' ');
    Object.keys(more || {}).forEach(function (k) { if (more[k] !== undefined) e[k] = more[k]; });
    for (var i = 2; i < arguments.length; i++) add(e, arguments[i]);
    return e;
  }
  function add(e, child) {
    if (Array.isArray(child)) child.forEach(function (c) { add(e, c); });
    else if (child !== null && child !== undefined && child !== false) e.appendChild(typeof child === 'object' ? child : document.createTextNode(child));
  }
  function empty(e) { while (e.firstChild) e.removeChild(e.firstChild); return e; }
  function button(label, onok, name) { return el('div.f.button', { onok: onok, name: name || label }, label); }
  function drawing(kind, svg) { return el('span.' + kind, { innerHTML: svg }).firstChild; }
  function logo() {
    var box = el('div.logo');
    box.innerHTML = '<svg viewBox="8 -4 84 84" width="100%" height="100%"><path fill="#ffbf66" d="M25 22h42q10 0 10 10v32q0 10-10 10H25q-10 0-10-10V32q0-10 10-10"/><path fill="#291d33" d="M38 33l22 15-22 15z"/><circle cx="74" cy="21" r="11" fill="#ff686a" stroke="#251c35" stroke-width="4"/></svg>';
    return box;
  }

  // ---- layers: the page, and what lies over it. The last one has the keys.
  var layers = [], page = null;
  /** l: { root, key(name) → used, back(), on: the place the remote stands on, closed() } */
  function top() { return layers[layers.length - 1] || page; }
  function open(l) { id('layers').appendChild(l.root); layers.push(l); if (!l.on) stand(first(l.root), l); return l; }
  function close(l) {
    var i = layers.indexOf(l); if (i < 0) return;
    layers.splice(i, 1); l.root.parentNode.removeChild(l.root);
    if (l.closed) l.closed();
  }

  // ---- where the remote stands
  function places(root) { return Array.prototype.filter.call(root.querySelectorAll('.f'), function (e) { return e.offsetWidth > 0; }); }
  function first(root) { return root.querySelector('.f[data-first]') || places(root)[0] || null; }
  function stand(e, l) {
    l = l || top(); if (!l) return;
    if (l.on && l.on !== e) l.on.classList.remove('on');
    l.on = e || null;
    if (e) e.classList.add('on');
  }
  /** The nearest place that way: what lies straight ahead before what lies aside. */
  function next(way, l) {
    var on = l.on.getBoundingClientRect(), best = null, least = Infinity, flat = way === 'left' || way === 'right';
    places(l.root).forEach(function (e) {
      if (e === l.on) return;
      var r = e.getBoundingClientRect(), ahead = way === 'left' ? on.left - r.right : way === 'right' ? r.left - on.right : way === 'up' ? on.top - r.bottom : r.top - on.bottom;
      if (ahead < -4) return;
      var aside = flat ? Math.max(0, r.top - on.bottom, on.top - r.bottom) : Math.max(0, r.left - on.right, on.left - r.right);
      var middle = flat ? Math.abs(r.top + r.height / 2 - on.top - on.height / 2) : Math.abs(r.left + r.width / 2 - on.left - on.width / 2);
      var cost = Math.max(0, ahead) + aside * 4 + middle * .3;
      if (cost < least) { least = cost; best = e; }
    });
    return best;
  }

  /**
   * A list of which only what is seen is in the page: of: { items, columns, height and space (rem), kind, draw(item, i, row), onok(item, i), onmove(item, i), empty() }.
   * It is one place for the remote, and moves within itself.
   */
  function list(of) {
    var box = el('div.f.window', { name: of.name }), bar = el('i.bar'), at = 0, from = 0, items = [], cols = of.columns || 1, fits = 1, edge = of.edge || 0;
    function row(i) { return Math.floor(i / cols); }
    function draw() {
      var rem = parseFloat(document.documentElement.style.fontSize) || 10, wide = box.clientWidth / rem - 2 * edge - (cols > 1 ? 1.6 : 0), each = (wide - of.space * (cols - 1)) / cols, rows, high;
      fits = Math.max(1, Math.floor((box.clientHeight / rem - 2 * edge + of.space) / (of.height + of.space)));
      // what is left over goes into the rows, so that the last one ends where the list does
      high = (box.clientHeight / rem - 2 * edge + of.space) / fits;
      rows = Math.ceil(items.length / cols);
      at = Math.max(0, Math.min(at, items.length - 1));
      from = Math.max(0, Math.min(from, rows - fits));
      if (row(at) < from) from = row(at); else if (row(at) >= from + fits) from = row(at) - fits + 1;
      empty(box);
      for (var i = from * cols; i < Math.min(items.length, (from + fits) * cols); i++) (function (i) {
        var e = el('div.item.' + of.kind + (i === at ? '.here' : '') + (of.chosen && of.chosen(items[i]) ? '.chosen' : '')), aside = edge + (i % cols) * (each + of.space) + 'rem';
        e.style.height = high - of.space + 'rem'; e.style.width = each + 'rem'; e.style.top = edge + (row(i) - from) * high + 'rem'; e.at = i;
        if (K.lang() === 'en') e.style.left = aside; else e.style.right = aside;
        of.draw(items[i], i, e); box.appendChild(e);
      })(i);
      if (rows > fits) { var part = Math.max(4, 100 * fits / rows); bar.style.height = part + '%'; bar.style.top = (100 - part) * from / (rows - fits) + '%'; box.appendChild(bar); }
      if (!items.length && of.empty) box.appendChild(el('div.nothing', {}, of.empty()));
    }
    function move(to) {
      to = Math.max(0, Math.min(items.length - 1, to));
      if (to === at) return false;
      at = to; draw(); if (of.onmove) of.onmove(items[at], at);
      return true;
    }
    box.key = function (name) {
      if (name === 'up') return at - cols >= 0 && move(at - cols);
      if (name === 'down') return row(at) < row(items.length - 1) && move(at + cols);
      if (name === 'chup') { move(at - fits * cols); return true; }
      if (name === 'chdown') { move(at + fits * cols); return true; }
      if (cols > 1 && (name === 'left' || name === 'right')) {
        var on = (name === 'right') === (K.lang() === 'en');                       // onward in the way it is read
        return on ? at % cols < cols - 1 && move(at + 1) : at % cols > 0 && move(at - 1);
      }
      return false;
    };
    box.onok = function () { if (items[at] !== undefined) of.onok(items[at], at); };
    box.point = function (e) { if (e.at !== at) { at = e.at; draw(); } };
    box.draw = draw;
    box.at = function () { return at; };
    box.here = function () { return items[at]; };
    box.set = function (all, to) { items = all; at = to > 0 ? to : 0; from = Math.max(0, row(at) - 1); draw(); };
    return box;
  }

  // ---- one sentence at the foot of the TV
  var toasting = 0;
  function toast(text) {
    var t = id('toast'); t.textContent = text; t.dir = 'auto'; t.hidden = false;
    clearTimeout(toasting); toasting = setTimeout(function () { t.hidden = true; }, 4500);
  }
  /** What was in the way, in the TV's language where it was said for people. */
  function sorry(e) { toast(e && e.fa ? tx(e.fa, e.en) : tx('نشد. یک بار دیگر امتحان کن.', 'That didn’t work. Try again.')); }

  /** answers: [[label, what it does]], the first is the one OK presses. */
  function ask(title, text, answers) {
    var l = { root: null };
    l.root = el('div.layer.shade', {}, el('div.page', {}, el('div.box', {}, el('h1', {}, title), text && el('p', {}, text),
      el('div.buttons', {}, answers.map(function (a) { return button(a[0], function () { close(l); a[1](); }); })))));
    l.back = function () { close(l); };
    return open(l);
  }

  // ---- writing
  var KEYS = {
    fa: ['ضصثقفغعهخحجچ', 'شسیبلاتنمکگ', 'ظطزرذدپوژآئ'],
    en: ['qwertyuiop', 'asdfghjkl', 'zxcvbnm.-_'], more: ['@:/?=&%#+', '!,;~*()$|', '"\'<>[]{}']
  };
  var board = null;
  /** of: { title, text, hint, latin, live(text), done(text) } */
  function write(of) {
    var l = { text: of.text || '' }, set = of.latin || K.lang() === 'en' ? 'en' : 'fa', big = false;
    var field = el('div.written', { dir: of.latin ? 'ltr' : 'auto' }), keys = el('div.all');
    function draw() {
      empty(field); add(field, l.text || el('span.soft', {}, of.hint || ''));
      if (l.text) field.appendChild(el('i')); else field.insertBefore(el('i'), field.firstChild);
      if (of.latin) field.scrollLeft = 1e6;
    }
    l.write = function (text) { l.text = text.slice(0, 500); draw(); if (of.live) of.live(l.text); };
    l.type = function (c) { l.write(l.text + c); };
    function done() { close(l); of.done(l.text); }
    function key(label, fn, kind) { return el('div.f.key' + (kind ? '.' + kind : ''), { onok: fn, name: 'key ' + label }, label); }
    function lay(again) {
      var stay = again && l.on ? l.on.name : undefined;
      empty(keys);
      keys.dir = set === 'fa' ? 'rtl' : 'ltr';
      ['1234567890'].concat(KEYS[set]).forEach(function (row, y) {
        var line = el('div.keys', {}, row.split('').map(function (c) { c = big ? c.toUpperCase() : c; return key(set === 'fa' ? num(c, 'fa') : c, function () { l.type(c); }); }));
        if (y === 1) line.firstChild.dataset.first = '1';                       // letters come before numbers
        keys.appendChild(line);
      });
      keys.appendChild(el('div.keys', {},
        key(set === 'fa' ? 'English' : 'فارسی', function () { set = set === 'fa' ? 'en' : 'fa'; big = false; lay(true); }, 'wide'),
        set !== 'fa' && key('ABC', function () { set = 'en'; big = !big; lay(true); }, 'wide'),
        key('@#/', function () { set = set === 'more' ? 'en' : 'more'; big = false; lay(true); }, 'wide'),
        key(tx('فاصله', 'Space'), function () { l.type(' '); }, 'space'),
        key(tx('پاک', 'Delete'), function () { l.write(l.text.slice(0, -1)); }, 'wide'),
        key(tx('همه پاک', 'Clear'), function () { l.write(''); }, 'wide'),
        key(tx('تأیید', 'Done'), done, 'wide')));
      // the key that was pressed may be another one now, or gone
      if (again) { l.on = null; stand(places(keys).filter(function (e) { return e.name === stay; })[0] || first(keys), l); }
    }
    l.root = el('div.layer', {}, el('div.page', {}, el('div.board', {}, of.title && el('div.asked', {}, of.title), field, keys)));
    // Back leaves a search with what was found, and an address as it was
    l.back = function () { close(l); if (of.live) of.done(l.text); };
    l.enter = done;
    l.closed = function () { board = null; };
    lay(); draw(); board = l;
    return open(l);
  }

  // ---- the pages: the channels, the picture over them, the settings
  var where = '', leavePage = null, ways = {}, scope = '', words = '', last = '';     // last: the channel to stand on in the list

  function go(name) {
    if (name === where) return;
    if (where === 'player' && K.watch.now()) { K.watch.do('stop'); if (where !== 'player') return; }        // which comes back here by watched()
    place(name);
  }
  function place(name) {
    var old = leavePage, l;
    leavePage = null; if (old) old();
    layers.slice().forEach(close);
    where = name;
    document.documentElement.classList.toggle('playing', name === 'player');
    l = ways[name](); page = l;
    empty(id('stage')); id('stage').appendChild(l.root);
    if (l.shown) l.shown();
    if (!l.on) stand(first(l.root), l);
  }
  /** The same page anew, with the remote where it stood. */
  function again() {
    if (where === 'player') return;
    var name = page && page.on && page.on.name;
    place(where);
    places(page.root).some(function (e) { if (e.name !== name) return false; stand(e, page); return true; });
  }
  function leave() {
    ask(tx('از کاشی لایو بیرون می‌روی؟', 'Leave Kashi Live?'), '', [[tx('می‌مانم', 'Stay'), function () {}], [tx('بیرون می‌روم', 'Leave'), function () { K.platform.exit(); }]]);
  }

  // ---- the channels
  function favourite(c) { return K.catalog.isFavourite(c); }
  function star(c) { K.catalog.toggleFavourite(c, !favourite(c)); toast(favourite(c) ? tx('به علاقه‌مندی‌ها اضافه شد', 'Added to favorites') : tx('از علاقه‌مندی‌ها برداشته شد', 'Removed from favorites')); }
  function many(n) { return num(String(n).replace(/\B(?=(\d{3})+$)/g, tx('٬', ','))); }
  var TINTS = ['#90e6c6', '#ffd39b', '#c6bcff', '#f0b6d6', '#acdafe', '#ccdba5'];
  /** A channel's sign and its colour, as the Android app draws them. */
  function badge(c) {
    var parts = c.name.split(' ').filter(Boolean), sum = 0, i, text;
    for (i = 0; i < c.id.length; i++) sum = sum * 31 + c.id.charCodeAt(i) | 0;
    if (/^IRIB /.test(c.name)) text = num(c.name.slice(5, 7)); else if ((parts[0] || '').length === 3) text = parts[0]; else text = parts.length > 1 ? parts.slice(0, 3).map(function (p) { return p.charAt(0); }).join('') : c.name.slice(0, 2);
    var b = el('span.badge', {}, text.toUpperCase()); b.style.background = TINTS[(sum % 6 + 6) % 6];
    return b;
  }
  /** What the side shows: the kinds, or with [>more] and [>lands] the lists behind them. */
  function sideOf(which) {
    var back = { id: '<', label: tx('برگشت به دسته‌ها', 'Back to groups') };
    if (which === '>more') return [back].concat(K.catalog.more());
    if (which === '>lands') return [back].concat(K.catalog.countries().map(function (c) { return { id: 'country:' + c, label: K.catalog.land(c) }; }).sort(function (a, b) { return a.label.localeCompare(b.label, K.lang()); }));
    return K.catalog.groups(K.lang()).concat({ id: '>more', label: tx('دسته‌های بیشتر', 'More categories') }, { id: '>lands', label: tx('کشورها', 'Countries') });
  }

  ways.live = function () {
    var loaded = false, inside = '', timer = 0, kinds = [], main, side, search, sought = el('span.cut'), title = el('h1.cut'), count = el('span');
    function named() { return ['', '>more', '>lands'].reduce(function (found, w) { return found || (sideOf(w).filter(function (g) { return g.id === scope; })[0] || {}).label; }, ''); }
    /** [stay]: the remote stands on what was on, or where it stood. */
    function fill(stay) {
      if (!loaded) return;
      var all = K.catalog.list(scope, words), at = stay ? main.at() : 0;
      if (stay && last) { all.some(function (c, i) { if (c.id !== last) return false; at = i; return true; }); last = ''; }
      main.set(all, at);
      title.textContent = words ? tx('جست‌وجو: ', 'Search: ') + words : named();
      count.textContent = many(all.length) + tx(' شبکه', all.length === 1 ? ' channel' : ' channels');
      sought.textContent = words || tx('نام شبکه یا عبارتی مثل «اخبار فارسی»', 'A channel, or words like “Persian news”'); sought.classList.toggle('soft', !words);
    }
    function choose(to) { if (to !== scope) { scope = to; fill(); side.draw(); } }
    /** [to]: the row to stand on; without it the one that is chosen. */
    function sides(to) {
      kinds = sideOf(inside);
      if (to === undefined) { to = 0; kinds.forEach(function (g, i) { if (g.id === scope) to = i; }); }
      side.set(kinds, to);
    }
    function outside(to) { var from = inside; inside = ''; sides(); if (to) kinds.forEach(function (g, i) { if (g.id === from) side.set(kinds, i); }); }
    side = list({
      name: 'groups', kind: 'group', height: 5.8, space: .4, edge: 1.4, chosen: function (g) { return g.id === scope; },
      draw: function (g, i, e) { add(e, el('span.cut', { dir: 'auto' }, g.label)); },
      onmove: function (g) { clearTimeout(timer); if (!/^[<>]/.test(g.id)) timer = setTimeout(function () { choose(g.id); }, 350); },
      onok: function (g) {
        clearTimeout(timer);
        if (g.id === '<') return outside(true);
        if (g.id.charAt(0) === '>') { inside = g.id; return sides(0); }
        choose(g.id); if (main.here()) stand(main);
      }
    });
    main = list({
      name: 'channels', kind: 'channel', columns: 2, height: 13.4, space: 1.8, empty: function () {
        if (!loaded) return tx('دارم شبکه‌ها را می‌آورم…', 'Getting the channels…');
        if (words) return tx('شبکه‌ای پیدا نشد', 'No channel found');
        if (scope === 'favorites') return tx('هنوز شبکه‌ای در علاقه‌مندی‌ها نیست. روی یک شبکه دکمه‌ی زرد را بزن، یا هنگام پخش «علاقه‌مندی» را.', 'No favorites yet. Press the yellow button on a channel, or “Favorite” while it plays.');
        if (scope === 'recent') return tx('شبکه‌هایی که تماشا می‌کنی اینجا می‌آیند.', 'Channels you watch will appear here.');
        return tx('شبکه‌ای پیدا نشد', 'No channel found');
      },
      draw: function (c, i, e) {
        add(e, [badge(c), el('div.what', {}, el('b.cut', { dir: 'auto' }, K.catalog.name(c)), el('span.cut', {}, K.catalog.about(c))),
          el('span.tail', {}, favourite(c.id) && el('i', {}, '★ '), num((c.sources[0] || {}).quality || ''))]);
      },
      onok: function (c) { K.watch.channel(c.id, scope, words).catch(sorry); }
    });
    search = el('div.f.search', { name: 'search', onok: function () {
      var late = 0;
      function seek(t) { clearTimeout(late); if (t.trim() !== words) { words = t.trim(); fill(); } }
      write({ text: words, hint: tx('نام شبکه، زبان، کشور یا موضوع', 'A channel, language, country or subject'),
        live: function (t) { clearTimeout(late); late = setTimeout(function () { seek(t); }, 300); },
        done: function (t) { seek(t); if (main.here()) stand(main, page); } });
    } }, drawing('x', '<svg viewBox="0 0 20 20" fill="none" stroke="#ffbf66" stroke-width="2" stroke-linecap="round"><circle cx="8" cy="8" r="6"/><path d="M13 13l5 5"/></svg>'), sought);
    var root = el('div.page.live', {},
      el('div.head', {}, el('div.name', {}, logo(), tx('کاشی لایو', 'Kashi Live')), search, button(tx('تنظیمات', 'Settings'), function () { go('settings'); }, 'settings')),
      el('div.side', {}, side), el('div.bar-over', {}, title, count), el('div.main', {}, main));
    leavePage = function () { clearTimeout(timer); };
    return {
      root: root,
      shown: function () {
        main.set([]); stand(search, page);
        K.catalog.load().then(function () {
          if (page.root !== root) return;
          loaded = true;
          // it opens where its list is
          ['>more', '>lands'].forEach(function (w) { if (scope && sideOf(w).some(function (g) { return g.id === scope; }) && !sideOf('').some(function (g) { return g.id === scope; })) inside = w; });
          sides(); fill(true); stand(main.here() ? main : side, page);
          if (!K.platform.online()) toast(tx('تلویزیون به اینترنت وصل نیست', 'The TV is not connected to the internet'));
        }).catch(function () { loaded = true; if (page.root === root) main.set([]); toast(tx('فهرست شبکه‌ها باز نشد', 'The list of channels did not open')); });
      },
      /** Channels came while it was open. */
      fresh: function () { if (loaded) { var c = main.here(); last = c ? c.id : ''; fill(true); sides(side.at()); } },
      key: function (name) {
        var c = page.on === main && main.here();
        if (name === 'yellow' && c) { star(c.id); if (scope === 'favorites') fill(true); else main.draw(); if (!main.here()) stand(side, page); return true; }
        return false;
      },
      // what was looked for goes first, then the kind, then the app
      back: function () {
        if (words) { words = ''; return fill(); }
        if (scope || inside) { clearTimeout(timer); inside = ''; scope = ''; sides(); fill(); return stand(main.here() ? main : side, page); }
        leave();
      }
    };
  };

  // ---- the picture
  ways.player = function () {
    var over = el('div.over'), wait = el('div.wait'), title = el('h1.cut', { dir: 'auto' }), facts = el('div.facts'), buttons = el('div.buttons');
    var root = el('div.page', {}, over, wait), hide = 0, drawn = '', up = false, was = '', l;
    add(over, [title, facts, buttons]);
    function act(name) { return function () { K.watch.do(name).catch(sorry); peek(up); }; }
    function draw(n) {
      var stopped = n.state === 'paused' || n.state === 'error', wants = [n.id, stopped, n.sources, favourite(n.id)].join();
      title.textContent = n.title;
      add(empty(facts), [el('span', {}, K.catalog.about(n.channel)), n.quality && el('span', {}, num(n.quality)), n.sources > 1 && el('span', {}, tx('منبع ' + num(n.source) + ' از ' + num(n.sources), 'Source ' + n.source + ' of ' + n.sources)),
        el('span', {}, { loading: tx('دارد می‌آید', 'Loading'), playing: tx('زنده', 'Live'), paused: tx('نگه داشته شده', 'Paused'), error: tx('پخش نشد', 'Not playing') }[n.state])]);
      wait.hidden = n.state === 'playing' || n.state === 'paused';
      wait.textContent = n.said || tx('«' + n.title + '» دارد می‌آید…', 'Loading “' + n.title + '”…');
      if (wants === drawn) return;
      drawn = wants;
      var name = l && l.on && l.on.name;
      add(empty(buttons), [button(stopped ? tx('پخش', 'Play') : tx('مکث', 'Pause'), act('toggle'), 'toggle'), n.sources > 1 && button(tx('منبع دیگر', 'Other source'), act('source'), 'source'),
        button(favourite(n.id) ? tx('برداشتن از علاقه‌مندی‌ها', 'Remove favorite') : tx('علاقه‌مندی', 'Favorite'), liked, 'star'), button(tx('شبکه‌ی قبلی', 'Last channel'), act('last'), 'last'), button(tx('فهرست', 'List'), function () { go('live'); }, 'close')]);
      if (l && up) { l.on = null; stand(places(buttons).filter(function (e) { return e.name === name; })[0] || first(buttons), l); }
    }
    function liked() { var n = K.watch.now(); if (n) { star(n.id); draw(n); } peek(up); }
    /** Shows what is on; [withButtons]: with the buttons, which the arrows then go through. */
    function peek(withButtons) {
      up = !!withButtons; over.classList.remove('away'); buttons.hidden = !up;
      if (up && l && (!l.on || !root.contains(l.on))) { l.on = null; stand(first(buttons), l); }
      clearTimeout(hide);
      hide = setTimeout(function rest() { var n = K.watch.now(); if (n && n.state === 'paused') { hide = setTimeout(rest, 3000); return; } over.classList.add('away'); up = false; }, up ? 8000 : 4500);
    }
    leavePage = function () { clearTimeout(hide); };
    l = {
      root: root, on: null,
      shown: function () { var n = K.watch.now(); draw(n); was = n.id + n.state; peek(false); },
      seen: function (n) { draw(n); if (n.id + n.state !== was) { was = n.id + n.state; peek(up); } },
      key: function (name) {
        if (!K.watch.now()) return false;
        if (name === 'yellow') { liked(); return true; }
        if (name === 'up' || name === 'chup') { up = false; act('next')(); return true; }
        if (name === 'down' || name === 'chdown') { up = false; act('prev')(); return true; }
        if (!up && /^(ok|left|right|info)$/.test(name)) { stand(null, l); peek(true); return true; }
        if (up) peek(true);
        return false;
      },
      back: function () { if (up) { clearTimeout(hide); up = false; over.classList.add('away'); } else go('live'); }
    };
    return l;
  };
  /** The player comes and goes with what is on, whoever began it. */
  function watched(n) {
    if (n) { last = n.id; if (where !== 'player') place('player'); else page.seen(n); } else if (where === 'player') place('live');
  }

  // ---- settings
  function setting(label, value, onok, name) { return el('div.f.setting', { onok: onok, name: name }, el('b', {}, label), el('span.cut.value', { dir: 'auto' }, value)); }
  function own() {
    write({ title: tx('نشانی فهرست خودت (M3U)', 'The address of your own list (M3U)'), latin: true, text: K.lineup.ownUrl(), hint: 'https://…', done: function (t) {
      var url = t.trim();
      if (!url) { K.lineup.forget(); if (scope === 'mine') scope = ''; return again(); }
      if (!/^https?:\/\/[^\s\/]+\S*$/i.test(url)) return toast(tx('این نشانی درست نیست', 'This address is not right'));
      toast(tx('دارم فهرست را می‌گیرم…', 'Getting the list…'));
      K.lineup.own(url).then(function (n) { again(); toast(tx(many(n) + ' شبکه آمد؛ در «فهرست من» هستند.', many(n) + ' channels, under “My list”.')); }, function () { toast(tx('از این نشانی فهرستی نیامد', 'No list came from this address')); });
    } });
  }
  function news() {
    toast(tx('دارم نگاه می‌کنم…', 'Looking…'));
    K.lineup.check(true).then(function (came) { again(); toast(came ? tx('فهرست شبکه‌ها تازه شد', 'The channels were updated') : tx('شبکه‌ی تازه‌ای نیامده', 'There is nothing new')); }, function () { toast(tx('به نشانی فهرست نرسیدم. فهرست همراه برنامه سر جایش است.', 'The update was out of reach. The channels of the app are still here.')); });
  }
  function day(at) {
    if (!at) return tx('هنوز نه', 'Not yet');
    var hours = Math.floor((Date.now() - at) / 36e5);
    return hours < 1 ? tx('همین حالا', 'Just now') : hours < 48 ? tx(num(hours) + ' ساعت پیش', hours + ' h ago') : tx(num(Math.floor(hours / 24)) + ' روز پیش', Math.floor(hours / 24) + ' days ago');
  }
  ways.settings = function () {
    return { root: el('div.page.settings', {}, el('h1', {}, tx('تنظیمات', 'Settings')),
      setting(tx('زبان', 'Language'), K.lang() === 'en' ? 'English' : 'فارسی', function () { K.setLang(K.lang() === 'en' ? 'fa' : 'en'); }, 'language'),
      setting(tx('فهرست شبکه‌های خودت', 'Your own channel list'), K.lineup.ownUrl() || tx('ندارد', 'None'), own, 'own'),
      setting(tx('شبکه‌های تازه', 'New channels'), day(K.lineup.at()), news, 'news'),
      setting(tx('درباره', 'About'), tx('کاشی لایو ', 'Kashi Live ') + num(K.version || '') + ' · ' + K.platform.name(), function () { ask(tx('کاشی لایو ', 'Kashi Live ') + num(K.version || ''), K.platform.name(), [[tx('بستن', 'Close'), function () {}]]); }, 'about'),
      setting(tx('برگشت به شبکه‌ها', 'Back to the channels'), '', function () { go('live'); }, 'back')), back: function () { go('live'); } };
  };

  // ---- the one way in
  /** One press of the remote. True: it was of use here. */
  function key(name) {
    var l = top(), e;
    if (!l) return false;
    if (name === 'enter') { if (board) { board.enter(); return true; } name = 'ok'; }
    if (l.type && /^\d$/.test(name)) { l.type(name); return true; }
    if (l.key && l.key(name)) return true;
    if (name === 'back') { l.back(); return true; }
    if (/^(play|pause|toggle|stop|next|prev)$/.test(name)) {
      if (!K.watch.now()) return false;
      if (name === 'stop') go('live'); else K.watch.do(name === 'play' && K.watch.now().state === 'playing' ? 'toggle' : name).catch(sorry);
      return true;
    }
    if (l.on && !l.root.contains(l.on)) l.on = null;
    if (!l.on) { stand(first(l.root), l); return !!l.on; }
    if (l.on.key && l.on.key(name)) return true;
    if (name === 'ok') { l.on.onok(); return true; }
    if (/^(up|down|left|right)$/.test(name)) { e = next(name, l); if (e) stand(e, l); return !!e; }
    return false;
  }

  /** The pointer of LG's remote, and a mouse: → { f: the place under it, item: the row of a list }. */
  function pointed(e) {
    var l = top(), at = e.target, item = null;
    while (at && at.classList && !at.classList.contains('f')) { if (at.at !== undefined) item = at; at = at.parentNode; }
    return at && at.classList && l && l.root.contains(at) ? { f: at, item: item } : null;
  }
  function pointer() {
    var waved = 0;
    document.addEventListener('mousemove', function (e) {
      var p = pointed(e);
      if (p) { if (p.f !== top().on) stand(p.f); if (p.f.point && p.item) p.f.point(p.item); return; }
      if (where !== 'player' || layers.length || (!e.movementX && !e.movementY) || Date.now() - waved < 1500) return;
      waved = Date.now(); key('info');
    });
    document.addEventListener('click', function (e) {
      var p = pointed(e);
      if (!p) { if (where === 'player' && !layers.length) key('info'); return; }
      if (p.f.point && !p.item) return;                                              // beside the rows of a list
      stand(p.f); if (p.item) p.f.point(p.item);
      p.f.onok();
    });
    document.addEventListener('wheel', function (e) { if (top().on && top().on.point) key(e.deltaY > 0 ? 'down' : 'up'); });
  }

  K.ui = {
    /** Once, when the platform is ready. */
    start: function () {
      function dress() { document.title = tx('کاشی لایو', 'Kashi Live'); }
      dress(); pointer();
      K.watch.bind(id('screen')); K.watch.on(watched);
      K.onLang(function () { dress(); again(); });
      K.lineup.came = function () { if (where === 'live') page.fresh(); };
      addEventListener('resize', function () { if (where === 'live') Array.prototype.forEach.call(page.root.querySelectorAll('.window'), function (w) { w.draw(); }); });
      place('live');
    },
    key: key, go: go, screen: function () { return where; },
    /** Whether something is being written, and a letter of a keyboard that is plugged in. */
    writing: function () { return !!board; },
    type: function (c) { if (board) board[c === '\b' ? 'write' : 'type'](c === '\b' ? board.text.slice(0, -1) : c); }
  };
})(window.Kashi = window.Kashi || {});
