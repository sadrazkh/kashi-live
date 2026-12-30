'use strict';
// How the TVs find a channel, over the real catalogue: the same questions and answers as the Android app's (tools/cases.json, CatalogTest.kt),
// and what comes later from lineup-v1.
//   node smart/test/catalog.js
const fs = require('fs'), path = require('path'), vm = require('vm'), { channels, groups } = require('../build.js');
let failed = 0;
const check = (what, ok, more = '') => { console.log(`${ok ? 'pass' : 'FAIL'}  ${what}  ${ok ? '' : String(more).slice(0, 900)}`.trim()); if (!ok) failed++; };
const app = path.join(__dirname, '..', 'app'), data = JSON.stringify(channels());

/** A TV with [kept] in its memory. [net]: { address: text }; what is not in it is out of reach. */
function tv(kept = {}, net = {}) {
  const memory = Object.fromEntries(Object.entries(kept).map(([k, v]) => ['live.' + k, JSON.stringify(v)])), asked = [];
  const w = { localStorage: { getItem: (k) => memory[k] ?? null, setItem: (k, v) => { memory[k] = v; } }, setTimeout, clearTimeout, setInterval() {}, Promise, JSON, Math, Date, Uint8Array, Int32Array, DataView, unescape, encodeURIComponent, escape, decodeURIComponent,
    fetch: (u) => { asked.push(u); return u in net ? Promise.resolve({ ok: true, text: () => Promise.resolve(net[u]) }) : Promise.reject(new TypeError('out of reach')); } };
  w.window = w; vm.createContext(w);
  for (const f of ['words', 'store', 'platform', 'catalog', 'lineup']) vm.runInContext(fs.readFileSync(path.join(app, f + '.js'), 'utf8'), w, { filename: f + '.js' });
  w.Kashi.channels = JSON.parse(data);
  return { K: w.Kashi, memory, asked };
}
const ids = (all) => all.map((c) => c.id);
const LINEUP = 'https://raw.githubusercontent.com/sadrazkh/kashi-live/lineup-v1/';

(async () => {
  const { K } = tv(); await K.catalog.load(); const find = (q, scope) => K.catalog.list(scope || '', q);
  const cases = JSON.parse(fs.readFileSync(path.join(__dirname, '../../tools/cases.json'), 'utf8')), bad = cases.filter((c) => (find(c.query)[0] || {}).id !== c.expected_channel_id);
  check(`${cases.length} questions of tools/cases.json have their answer`, cases.length > 20 && !bad.length, JSON.stringify(bad.map((c) => [c.query, c.expected_channel_id, (find(c.query)[0] || {}).id])));
  const all = (q, scope, fits) => { const f = find(q, scope); check(`${q} ${scope}`, f.length && f.every(fits), JSON.stringify(ids(f.filter((c) => !fits(c))).slice(0, 5)) + f.length); };
  const is = (c, lang, cat) => c.langs.includes(lang) && c.cats.includes(cat);
  all('ورزشی فارسی', '', (c) => is(c, 'fas', 'sports')); all('اخبار انگلیسی', '', (c) => is(c, 'eng', 'news')); all('ترکیه ورزشی', '', (c) => c.country === 'TR' && c.cats.includes('sports'));
  all('خبری ایران', '', (c) => c.country === 'IR' && c.cats.includes('news')); all('Persian news', '', (c) => is(c, 'fas', 'news')); all('بریتانیا', '', (c) => c.country === 'UK'); all('English', 'country:uk', (c) => c.country === 'UK' && c.langs.includes('eng'));
  check('a name comes before the country in it', find('ایران')[0].id === 'IranInternational.uk' && !find('Iran International', 'country:IR').length && !find('خبری ایران', 'country:UK').length);
  check('nothing, for what is nothing', !find("%'_").length && !find('France 29 Arabic').some((c) => c.id === 'France24.fr'));
  check('all, the first ones first', find('').length === JSON.parse(data).channels.length && find('')[0].priority >= find('')[1].priority);

  const kinds = K.catalog.groups('fa').concat(K.catalog.more()).filter((g) => !['favorites', 'recent', 'mine'].includes(g.id)), bare = kinds.filter((g) => !find('', g.id).length);
  check(`none of the ${kinds.length} categories is empty`, kinds.length > 50 && !bare.length, JSON.stringify(bare));
  const lists = groups().ids; check('a list of ChannelGroups.kt is that list', find('', 'gem').length === lists.gem.length && find('', 'arrivals').length === new Set(lists.arrivals).size, [find('', 'gem').length, find('', 'arrivals').length]);
  check('Persian, Dari and Tajik in one', find('', 'persianFamily').length > find('', 'fas').length);
  const nameless = K.catalog.countries().filter((c) => K.catalog.land(c) === c); check('every country has a name', !nameless.length, nameless);
  check('what a card says', K.catalog.about(K.catalog.get('IRIB3.ir')) === 'فارسی · ایران · ورزشی', K.catalog.about(K.catalog.get('IRIB3.ir')));
  K.setLang('en'); check('and in English', K.catalog.about(K.catalog.get('IRIB3.ir')) === 'Persian · Iran · Sports' && K.catalog.name(K.catalog.get('IRIB3.ir')) === 'IRIB 3');

  // what is published later
  const rows = [{ id: 'TotallyNew.ir', name: 'Totally New', fa: 'کاملاً تازه', country: 'IR', cats: 'news', url: 'https://ib.abntv.live/hls/gemnew.m3u8' }, { id: 'Neu.de', name: 'Neu', fa: 'نوی آلمان', country: 'DE', cats: 'music', lang: 'deu', url: 'https://x.amagi.tv/playlist.m3u8' },
    { id: 'Bad.ir', name: 'Bad', fa: 'بد', country: 'IR', cats: 'news', url: 'http://plain.example/a.m3u8' }, { id: 'IRIB3.ir', name: 'IRIB 3', fa: 'شبکه سه', country: 'IR', cats: 'sports', url: 'https://elsewhere.example/hls/a.m3u8' }];
  const one = K.catalog.list('fas', '').find((c) => c.sources.length === 1), links = [{ id: one.id, url: 'https://cp13.adabmedia.com/hls/new/stream.m3u8' }, { id: 'Nobody.ir', url: 'https://cp13.adabmedia.com/hls/no/stream.m3u8' }];
  const was = K.catalog.get('IRIB3.ir').sources.length;
  check('new channels are taken', K.catalog.add(rows, links) === true && !!K.catalog.get('TotallyNew.ir') && !!K.catalog.get('Neu.de'));
  check('one without https is not, nor a strange address for a channel that is there', !K.catalog.get('Bad.ir') && K.catalog.get('IRIB3.ir').sources.length === was);
  check('they are found, by any word of theirs', ['Totally New', 'کاملا تازه', 'تازه'].every((q) => ids(find(q)).includes('TotallyNew.ir')) && ids(find('', 'arrivals')).includes('TotallyNew.ir') && ids(find('', 'deu')).includes('Neu.de'));
  check('and one more source where there was one', one.sources.length === 2 && one.sources[1].url === links[0].url);
  check('the same again changes nothing', K.catalog.add(rows, links) === false && ids(find('', '')).filter((x) => x === 'TotallyNew.ir').length === 1);

  const net = { [LINEUP + 'channels.json']: JSON.stringify(rows), [LINEUP + 'links.json']: JSON.stringify(links) }, late = tv({}, net);
  check('the TV asks for them', await late.K.lineup.check() === true && !!late.K.catalog.get('TotallyNew.ir') && late.asked.length === 2);
  check('and not again on the same day', await late.K.lineup.check() === false && late.asked.length === 2);
  check('but when the viewer wants it', await late.K.lineup.check(true) === false && late.asked.length === 4);
  const next = tv({ lineup: JSON.parse(late.memory['live.lineup']) }); await next.K.catalog.load(); check('it has them the next time, without the net', !!next.K.catalog.get('TotallyNew.ir'));
  const off = tv({ lineup: { at: 5, next: 0, rows, links } }); check('out of reach it keeps what it had', await off.K.lineup.check().then(() => false, () => true) && JSON.parse(off.memory['live.lineup']).rows.length === rows.length);
  const wild = tv({}, { [LINEUP + 'channels.json']: '{"no":"list"}', [LINEUP + 'links.json']: '[]' }); check('what is no list is not taken', await wild.K.lineup.check().then(() => false, () => true) && !wild.K.store.get('lineup', {}).rows);
  const ahead = tv({ lineup: { next: Date.now() + 1e12 } }, net); check('a clock that was wrong does not stop it for years', await ahead.K.lineup.check() === true);

  const mine = tv({}, { 'http://home.example/my.m3u': '#EXTM3U\n#EXTINF:-1 group-title="خانه",کانال من\nhttp://home.example/1.m3u8\n#EXTINF:-1,Two\nhttps://home.example/2.ts\n', 'http://home.example/no': '<html>' }), M = mine.K;
  check('the viewer’s own list', await M.lineup.own('http://home.example/my.m3u') === 2 && M.catalog.groups('fa').some((g) => g.id === 'mine') && M.catalog.list('mine', '').length === 2 && M.catalog.list('', 'کانال من')[0].mine && M.lineup.ownUrl() === 'http://home.example/my.m3u');
  check('a page that is none leaves it as it was', await M.lineup.own('http://home.example/no').then(() => false, () => true) && M.catalog.list('mine', '').length === 2);
  M.lineup.forget(); check('and it goes again', !M.catalog.list('mine', '').length && !M.lineup.ownUrl());
  const f = tv({ favourites: ['IRIB3.ir', 'gone.xx'] }).K; await f.catalog.load(); f.catalog.toggleFavourite('BBCPersian.uk', true); check('favourites, in the order they came', ids(f.catalog.list('favorites', '')).join() === 'IRIB3.ir,BBCPersian.uk', ids(f.catalog.list('favorites', '')));

  console.log(failed ? `${failed} failed` : 'all passed'); process.exit(failed ? 1 : 0);
})().catch((e) => { console.error(e); process.exit(1); });
