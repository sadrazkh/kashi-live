'use strict';
// The pages of the TVs in a real Chrome, driven as a remote drives them, over the real channels and with a pretended picture.
//   node smart/test/ui.js [folder for pictures]
const fs = require('fs'), http = require('http'), path = require('path'), { channels } = require('../build.js');
const { port, browser, check, done, sleep } = require('./chrome.js');
const app = path.join(__dirname, '../app'), fonts = path.join(__dirname, '../../app/src/main/res/font'), pictures = process.argv[2] ? path.resolve(process.argv[2]) : '';
if (pictures) fs.mkdirSync(pictures, { recursive: true });

const made = { '/version.js': `(window.Kashi = window.Kashi || {}).version = '1.2.3';`, '/channels.js': `Kashi.channels = ${JSON.stringify(channels())};`, '/my.m3u': '#EXTM3U\n#EXTINF:-1 group-title="خانه",کانال من\nhttp://home.example/1.m3u8\n#EXTINF:-1,Two\nhttps://home.example/2.ts\n' };
const TYPES = { html: 'text/html', js: 'text/javascript', css: 'text/css', ttf: 'font/ttf' };
const server = http.createServer((req, res) => {
  const name = new URL(req.url, 'http://x').pathname, file = name.startsWith('/fonts/') ? path.join(fonts, name.slice(7)) : path.join(app, name === '/' ? 'index.html' : name);
  const body = made[name] || (fs.existsSync(file) && fs.statSync(file).isFile() ? fs.readFileSync(file) : null);
  res.writeHead(body ? 200 : 404, { 'Content-Type': (TYPES[file.split('.').pop()] || 'text/plain') + '; charset=utf-8', 'Cache-Control': 'no-store' }); res.end(body || '');
});

/** Before the page's own script: nothing goes out of this machine, and what is published later is this. */
const NET = `(() => { const real = window.fetch; window.later = [{ id: 'TotallyNew.ir', name: 'Totally New', fa: 'کاملاً تازه', country: 'IR', cats: 'news', url: 'https://ib.abntv.live/hls/gemnew.m3u8' }]; window.published = { 'channels.json': [], 'links.json': [] };
  window.fetch = (u, o) => { if (String(u).startsWith(location.origin)) return real(u, o); const f = published[String(u).split('/').pop()]; return f ? Promise.resolve(new Response(JSON.stringify(f))) : Promise.reject(new TypeError('out of reach')); }; })()`;
/** The picture is pretended: it plays at once, or says what it is told to. An address in window.broken does not play. */
const PICTURE = `(() => { const K = Kashi; window.shows = null; window.broken = [];
  K.platform.video = (host) => { let say = () => {}; const face = document.createElement('div'); face.style.cssText = 'position:absolute;left:0;top:0;width:100%;height:100%;background:linear-gradient(135deg,#355c7d,#c06c84)'; host.appendChild(face);
    const v = window.shows = { url: '', play(url) { v.url = url; setTimeout(() => say(broken.includes(url) || broken === 'all' ? 'error' : 'playing'), 30); }, say: (s) => say(s), pause() {}, resume() {}, stop() {}, onstate(f) { say = f; }, destroy() { say = () => {}; face.remove(); } };
    return v; };
  K.platform.exit = () => { window.left = true; }; })(); 1`;
/** What is painted over the whole of the picture, or under it. */
const PAINTED = `(() => { const host = document.getElementById('screen'), all = [];
  for (let e = host; e; e = e.parentElement) all.push(e);
  for (const e of document.querySelectorAll('#stage, #stage *, #layers *')) { const r = e.getBoundingClientRect(); if (r.width >= innerWidth * .9 && r.height >= innerHeight * .9) all.push(e); }
  return all.filter((e) => { const s = getComputedStyle(e); return !/^(transparent|rgba\\(\\d+, \\d+, \\d+, 0\\))$/.test(s.backgroundColor) || s.backgroundImage !== 'none'; }).map((e) => e.tagName + '#' + e.id + '.' + e.className).join(' '); })()`;

(async () => {
  await new Promise((r) => server.listen(port(8571), '127.0.0.1', r));
  const chrome = await browser(port(9571), pictures), url = `http://127.0.0.1:${port(8571)}/`;
  const tv = await chrome.page(1920, 1080, 1, false, url, NET);
  const press = async (...names) => { for (const n of names) { await tv.js(`Kashi.ui.key(${JSON.stringify(n)})`); await sleep(25); } };
  const TOP = `(document.querySelector('#layers > :last-child') || document.querySelector('#stage'))`, Q = JSON.stringify;
  const at = (name) => tv.js(`${TOP}.querySelector('.f.on')?.name === ${Q(name)}`), on = () => tv.js(`${TOP}.querySelector('.f.on')?.name || ''`), where = () => tv.js('Kashi.ui.screen()'), all = () => tv.js('document.body.innerText');
  const sees = (text) => tv.sees(`document.body.innerText.includes(${Q(text)})`, 3), title = () => tv.js(`document.querySelector('h1').textContent`), here = () => tv.js(`document.querySelector('.channel.here')?.innerText || ''`), row = () => tv.js(`document.querySelector('.window[class*=f]') && [...document.querySelectorAll('.window')].find((w) => w.name === 'channels').at()`);
  const now = (what) => tv.js(`Kashi.watch.now()?.${what}`), group = (id) => tv.js(`(() => { const w = [...document.querySelectorAll('.window')].find((x) => x.name === 'groups'); return w.here().id === ${Q(id)}; })()`);
  /** Goes down the side until it stands on that one. */
  const down = async (id) => { for (let i = 0; i < 200 && !await group(id); i++) await tv.js(`Kashi.ui.key('down')`); return group(id); };
  try {
    await tv.js(PICTURE);
    check('it opens on the channels, right to left', await where() === 'live' && await tv.js('document.documentElement.dir') === 'rtl' && await tv.sees(`document.querySelector('.channel')`, 6), await all());
    check('and stands on the first of them', await at('channels') && await row() === 0 && await title() === 'همهٔ شبکه‌ها', [await on(), await title()]);
    const total = await tv.js(`Kashi.catalog.list('', '').length`); check('of thousands only what is seen is in the page', total > 5000 && await tv.js(`document.querySelectorAll('.channel').length`) === 10, await tv.js(`document.querySelectorAll('.channel').length`));
    await sleep(300); await tv.shot('live.png');
    check('nothing runs out of the page, or over its neighbour', await tv.js(`(() => { const r = [...document.querySelectorAll('.f, .item')].filter((e) => e.offsetWidth).map((e) => e.getBoundingClientRect()); const c = [...document.querySelectorAll('.channel')].map((e) => e.getBoundingClientRect());
      return r.every((a) => a.left >= 0 && a.top >= 0 && a.right <= innerWidth && a.bottom <= innerHeight) && c.every((a, i) => c.every((b, j) => i === j || a.right <= b.left + 1 || b.right <= a.left + 1 || a.bottom <= b.top + 1 || b.bottom <= a.top + 1)); })()`));
    const apart = `(() => { const b = document.querySelector('.badge').getBoundingClientRect(), n = document.querySelector('.what').getBoundingClientRect(); return Math.round(Math.max(b.left - n.right, n.left - b.right)); })()`;
    check('the sign and the name stand apart', await tv.js(apart) >= 20, await tv.js(apart));
    await press('left'); check('left is the next one in Persian', await row() === 1); await press('down'); check('down the one under it', await row() === 3); await press('right', 'up'); check('and back', await row() === 0);
    await press('left', 'yellow'); check('yellow keeps a favourite', await tv.js(`Kashi.store.get('favourites', []).length`) === 1 && /★/.test(await here()), await here());
    await press('right', 'right'); check('right of the first column are the groups', await at('groups') && await group(''), await on());
    await press('down'); check('a group shows by itself', await tv.sees(`document.querySelector('h1').textContent === 'علاقه‌مندی‌ها' && document.querySelectorAll('.channel').length === 1`, 3), await all());
    await press('ok'); check('OK goes to its channels', await at('channels')); await press('right');
    check('every group can be reached', await down('>lands')); await press('ok'); check('the countries are behind the last one', await sees('برگشت به دسته‌ها')); await sleep(200); await tv.shot('countries.png');
    check('one of them', await down('country:TR') && await tv.sees(`document.querySelector('h1').textContent === 'ترکیه' && document.querySelectorAll('.channel').length === 10`, 3), await title());
    await press('ok'); check('its channels are of there', /ترکیه/.test(await here()), await here());
    await press('back'); check('Back is all channels again', await title() === 'همهٔ شبکه‌ها' && await at('channels') && await tv.js(`!document.body.innerText.includes('برگشت به دسته‌ها')`), await title());
    await press('right'); check('more categories', await down('>more')); await press('ok'); check('are behind it', await sees('حیات وحش') || await down('wild')); await down('gone'); await sleep(450); await tv.shot('more.png');
    await press('back');

    await press('up'); check('up leaves the list for the search', await at('search'), await on());
    await press('ok'); await sleep(200); await tv.shot('keyboard.png');
    await tv.js(`for (const c of 'خبر') [...document.querySelectorAll('.key')].find((k) => k.textContent === c).onok()`);
    check('what is written is looked for', await tv.sees(`document.querySelector('h1').textContent.includes('خبر') && [...document.querySelectorAll('.channel')].some((c) => c.innerText.includes('شبکه خبر'))`, 4), await all());
    await tv.js(`Kashi.ui.type('\\b'); Kashi.ui.type('\\b'); Kashi.ui.type('\\b'); for (const c of 'bbc fa') Kashi.ui.type(c)`); await press('enter');
    check('a keyboard that is plugged in writes too, and Enter goes to the results', !await tv.js('Kashi.ui.writing()') && await at('channels') && /BBC|بی‌بی‌سی/.test(await here()), await here()); await tv.shot('search.png');
    await press('back'); check('Back lets go of the search first', await where() === 'live' && await title() === 'همهٔ شبکه‌ها');

    const urls = await tv.js(`(() => { const all = Kashi.catalog.list('', ''), i = all.findIndex((c, n) => n > 1 && n < 60 && c.sources.length > 1); window.many = i; return all[i].sources.map((s) => s.url); })()`);
    await tv.js(`(() => { for (let i = 0; i < many; i++) Kashi.ui.key(i % 2 ? 'x' : 'x'); const w = [...document.querySelectorAll('.window')].find((x) => x.name === 'channels'); w.set(Kashi.catalog.list('', ''), many); })()`);
    const was = await tv.js(`Kashi.catalog.list('', '')[many].id`); await tv.js(`broken = [${Q(urls[0])}]`); await press('ok');
    check('a channel opens the player, and a source that is broken gives way', await tv.sees(`Kashi.ui.screen() === 'player' && Kashi.watch.now().state === 'playing' && Kashi.watch.now().source === 2`, 3), await all());
    check('the picture is seen through the page', await tv.js(`getComputedStyle(document.getElementById('stage')).backgroundColor`) === 'rgba(0, 0, 0, 0)'); await sleep(200); await tv.shot('player.png');
    await tv.js(`document.documentElement.classList.add('video-under')`); const painted = await tv.js(PAINTED); check('nothing is painted before a picture that lies behind the page', painted === '', painted); await tv.js(`document.documentElement.classList.remove('video-under')`);
    await press('up'); check('up is the next channel', await tv.sees(`Kashi.watch.now().id === Kashi.catalog.list('', '')[many + 1].id`, 2)); await press('down'); check('down the one before', await tv.sees(`Kashi.watch.now().id === ${Q(was)}`, 2));
    check('which begins with the source that played', await now('source') === 2 && await tv.sees(`Kashi.watch.now().state === 'playing'`, 2), await now('source'));
    await press('ok'); check('OK shows the buttons', await at('toggle') && await tv.js(`!document.querySelector('.buttons').hidden`)); await sleep(300); await tv.shot('buttons.png');
    await press('ok'); check('OK again holds it', await now('state') === 'paused'); await press('ok'); check('and goes on', await now('state') === 'playing');
    await tv.js('broken = []'); await press('left', 'ok'); check('another source', await now('source') !== 2, await now('source'));
    await press('left', 'ok'); check('a favourite from here', (await tv.js(`Kashi.store.get('favourites', [])`)).includes(was)); await press('left', 'ok');
    check('the last channel', await tv.sees(`Kashi.watch.now().id !== ${Q(was)}`, 2)); await press('up'); await press('down');
    await tv.js(`broken = 'all'; Kashi.watch.do('next')`); check('one that does not play says so', await sees('این شبکه الان پخش نمی‌شود') && await now('state') === 'error'); await tv.js('broken = []'); await press('play'); check('and is tried again', await tv.sees(`Kashi.watch.now().state === 'playing'`, 2));
    const id = await now('id'); await press('ok', 'back'); check('Back puts the buttons away', await where() === 'player'); await press('back');
    check('and then goes back to the list, on that channel', await where() === 'live' && await tv.js('Kashi.watch.now()') === null && await tv.sees(`[...document.querySelectorAll('.window')].find((w) => w.name === 'channels').here()?.id === ${Q(id)}`, 2) && await at('channels'), await here());
    check('what was seen is kept', (await tv.js(`Kashi.catalog.list('recent', '')[0].id`)) === id);
    await tv.js(`Kashi.ui.key('ok')`); await tv.sees(`Kashi.ui.screen() === 'player'`, 2); await press('stop'); check('stop leaves the picture', await where() === 'live');

    await press('up'); for (let i = 0; i < 12 && !await at('search'); i++) await press('up'); await press('left'); check('the settings are beside the search', await at('settings'), await on()); await press('ok');
    check('they open', await where() === 'settings' && await sees('درباره')); await sleep(200); await tv.shot('settings.png');
    await press('down', 'ok'); await tv.js(`for (const c of ${Q(url + 'my.m3u')}) Kashi.ui.type(c)`); await press('enter'); check('the viewer’s own list', await sees('۲ شبکه آمد') && await tv.js(`Kashi.catalog.list('mine', '').length`) === 2, await all());
    await tv.js(`published['channels.json'] = later`); await press('down', 'ok'); check('new channels, when they are asked for', await sees('فهرست شبکه‌ها تازه شد') && await tv.js(`!!Kashi.catalog.get('TotallyNew.ir')`), await all());
    await tv.js(`document.getElementById('toast').hidden = true`); await press('up', 'up', 'ok'); check('English runs the other way', await tv.js(`document.documentElement.dir`) === 'ltr' && await sees('Settings') && await at('language'), await on()); await sleep(200); await tv.shot('settings-en.png');
    await press('back'); check('Back is the list', await where() === 'live' && await tv.sees(`document.querySelector('.channel')`, 2)); await sleep(200); await tv.shot('live-en.png');
    check('in English too', await tv.js(apart) >= 20, await tv.js(apart));
    const left = (await tv.js(`document.querySelector('#stage').innerText`)).match(/[\u0600-\u06ff][^\n]*/g); check('nothing is left in the other language', !left, left);
    await press('right'); check('right is the next one in English', await tv.js(`[...document.querySelectorAll('.window')].find((w) => w.name === 'channels').at() % 2`) === 1);
    await press('back'); check('Back at the list asks', await sees('Leave Kashi Live?')); await tv.shot('leave.png'); await press('ok'); check('to stay is the first answer', !await tv.js('!!window.left') && await tv.js(`document.getElementById('layers').children.length`) === 0);
    await press('back', 'right', 'ok'); check('and the other one leaves', await tv.js('window.left') === true);

    await tv.js(`(() => { const e = new KeyboardEvent('keydown', { key: 'ArrowUp', cancelable: true }); Object.defineProperty(e, 'keyCode', { value: 38 }); for (let i = 0; i < 9; i++) document.dispatchEvent(e); })()`); check('the remote’s keys come in by the same way', await at('search'), await on());
    // LG's pointer
    await tv.js(`(() => { const c = document.querySelectorAll('.channel')[4]; c.dispatchEvent(new MouseEvent('mousemove', { bubbles: true, movementX: 3 })); })()`); check('a pointer stands on what is under it', await at('channels') && await tv.js(`document.querySelectorAll('.channel')[4].classList.contains('here')`));
    const aim = await tv.js(`[...document.querySelectorAll('.window')].find((w) => w.name === 'channels').here().id`); await tv.js(`document.querySelectorAll('.channel')[4].querySelector('b').dispatchEvent(new MouseEvent('click', { bubbles: true }))`); check('and a click opens it', await tv.sees(`Kashi.watch.now()?.id === ${Q(aim)}`, 2));

    const small = await chrome.page(1280, 720, 1, false, url, NET); await small.sees(`document.querySelector('.channel')`, 6); await sleep(200); await small.shot('live-720.png');
    await tv.js(`Kashi.ui.go('live')`); await tv.sees(`document.querySelector('.channel')`, 2); const wide = (p) => p.js(`document.querySelector('.channel').getBoundingClientRect().width / innerWidth`);
    check('at 720p it is the same page, smaller', Math.abs(await wide(small) - await wide(tv)) < .003 && await small.js(`document.querySelectorAll('.channel').length`) === 10, `${await wide(small)} ${await wide(tv)}`);
  } catch (e) { check('the test came to its end', false, e.stack); }
  done('Smart TV pages', () => { chrome.close(); server.close(); server.closeAllConnections(); });
})();
