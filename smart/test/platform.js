'use strict';
// What Kashi Live says to a Samsung and to an LG TV, against made-up ones: keys, the network, the player through its states.
//   node smart/test/platform.js
const fs = require('fs'), path = require('path'), vm = require('vm');
const smart = path.join(__dirname, '..');
let failed = 0;
const check = (what, ok, more = '') => { console.log(`${ok ? 'pass' : 'FAIL'}  ${what}  ${ok ? '' : more}`.trim()); if (!ok) failed++; };
const same = (what, is, wanted) => check(what, JSON.stringify(is) === JSON.stringify(wanted), `${JSON.stringify(is)} is not ${JSON.stringify(wanted)}`);
const nap = (ms = 5) => new Promise((r) => setTimeout(r, ms));

class Target {
  constructor() { this.heard = {}; }
  addEventListener(n, f) { (this.heard[n] ||= []).push(f); }
  removeEventListener(n, f) { this.heard[n] = (this.heard[n] || []).filter((x) => x !== f); }
  fire(n, e = {}) { for (const f of [...(this.heard[n] || [])]) f(e); }
}
class Element extends Target {
  constructor(tag) {
    super(); this.tagName = tag.toUpperCase(); this.style = {}; this.kids = []; this.at = {}; this.currentTime = 0; this.duration = NaN; this.did = [];
    this.classList = { all: new Set(), add: (c) => this.classList.all.add(c), remove: (c) => this.classList.all.delete(c) };
  }
  get firstChild() { return this.kids[0]; }
  appendChild(c) { c.parentNode = this; this.kids.push(c); }
  removeChild(c) { c.parentNode = null; this.kids = this.kids.filter((x) => x !== c); }
  setAttribute(k, v) { this.at[k] = v; }
  removeAttribute(k) { delete this.at[k]; if (k === 'src') delete this.src; }
  getBoundingClientRect() { return this.rect || { left: 0, top: 0, width: 1280, height: 720 }; }
  play() { this.did.push('play'); return this.refuses ? Promise.reject(this.refuses) : Promise.resolve(); }
  pause() { this.did.push('pause'); }
  load() { this.did.push('load'); }
}

/** The page of one TV, with what [more] gives it. */
function page(more = {}) {
  const document = new Target();
  Object.assign(document, { hidden: false, readyState: 'loading', written: '', documentElement: new Element('html'), createElement: (t) => new Element(t), write(s) { this.written += s; } });
  document.documentElement.clientWidth = 1280;
  const w = { document, navigator: { onLine: true }, setTimeout, clearTimeout, Promise, console, JSON, Math, close() { w.closed = true; }, ...more };
  w.window = w; vm.createContext(w);
  for (const f of ['platform-tizen', 'platform-webos', 'platform-browser', 'platform']) vm.runInContext(fs.readFileSync(path.join(smart, 'app', f + '.js'), 'utf8'), w, { filename: f + '.js' });
  w.see = (yes) => { document.hidden = !yes; document.fire('visibilitychange'); };
  return w;
}
const keys = (p, codes) => codes.map((keyCode) => p.keyOf({ keyCode, target: { tagName: 'BODY' } }));

function samsung() {
  const said = [];
  const tizen = {
    application: { getCurrentApplication: () => ({ exit() { said.push(['exit']); } }) },
    tvinputdevice: {
      getSupportedKeys: () => (['MediaPlayPause', 'MediaPlay', 'ChannelUp', 'VolumeUp', 'Info', '1']).map((name) => ({ name })),
      registerKeyBatch(k) { said.push(['keys', k]); }, registerKey(k) { said.push(['key', k]); }
    },
    systeminfo: { getCapability: () => '6.0' }
  };
  const av = {
    state: 'NONE', did: [], time: 0, long: 60000,
    getState() { return this.state; },
    open(u) { if (this.bad) throw { name: 'InvalidAccessError' }; if (this.state !== 'NONE') throw { name: 'InvalidStateError' }; this.did.push(['open', u]); this.state = 'IDLE'; },
    setListener(l) { this.l = l; }, setDisplayRect(...r) { this.rect = r; }, setDisplayMethod(m) { this.method = m; },
    prepareAsync(ok, no) { this.ok = () => { this.state = 'READY'; ok(); }; this.no = no; },
    play() { if (!/READY|PLAYING|PAUSED/.test(this.state)) throw { name: 'InvalidStateError' }; this.did.push(['play']); this.state = 'PLAYING'; },
    pause() { if (!/PLAYING|PAUSED/.test(this.state)) throw { name: 'InvalidStateError' }; this.did.push(['pause']); this.state = 'PAUSED'; },
    stop() { this.state = this.state === 'NONE' ? 'NONE' : 'IDLE'; }, close() { this.did.push(['close']); this.state = 'NONE'; },
    seekTo(ms) { this.did.push(['seek', ms]); this.time = ms; }, getCurrentTime() { return this.time; }, getDuration() { return this.long; },
    suspend() { if (this.state === 'IDLE' || this.state === 'NONE') throw { name: 'InvalidStateError' }; this.did.push(['suspend']); this.was = this.state; },
    restore(...a) { if (this.lost) throw { name: 'InvalidAccessError' }; this.did.push(['restore', ...a]); this.state = this.was; }
  };
  const webapis = { avplay: av, saver: [], network: { isConnectedToGateway: () => false }, productinfo: { getRealModel: () => 'UE55' },
    appcommon: { AppCommonScreenSaverState: { SCREEN_SAVER_OFF: 0, SCREEN_SAVER_ON: 1 }, setScreenSaver: (s) => webapis.saver.push(s) } };
  return { tizen, webapis, said, av };
}

function lg({ answers = {} } = {}) {
  const said = [];
  class PalmServiceBridge {
    call(uri, args) {
      const a = JSON.parse(args), what = uri.replace('luna://', ''); said.push([what, a]);
      const r = answers[what.split('/').pop()];
      const o = typeof r === 'function' ? r(a) : r;
      if (o !== null) setTimeout(() => this.onservicecallback(JSON.stringify(o || { returnValue: true })));
    }
  }
  return { PalmServiceBridge, PalmSystem: { platformBack() { said.push(['back']); } }, said };
}

async function onSamsung() {
  const tv = samsung();
  const w = page(tv), p = w.Kashi.platform;
  same('Samsung is told from the others', p.kind, 'tizen');
  same('the TV’s own script is not loaded twice', w.document.written, '');
  check('and is written into the page where it is missing', page({ tizen: tv.tizen }).document.written.includes('src="$WEBAPIS/webapis/webapis.js"'));
  await p.ready();
  same('only the keys this remote has are taken, and never the volume', tv.said, [['keys', ['MediaPlayPause', 'MediaPlay', 'ChannelUp', 'Info', '1']]]);
  same('what the TV is called', p.name(), 'Samsung UE55 Tizen 6.0');
  same('its keys', keys(p, [37, 38, 39, 40, 13, 10009, 10252, 415, 19, 413, 417, 412, 427, 428, 447, 403, 404, 405, 406, 457, 458, 48, 57, 10182]),
    ['left', 'up', 'right', 'down', 'ok', 'back', 'toggle', 'play', 'pause', 'stop', 'next', 'prev', 'chup', 'chdown', '', 'red', 'green', 'yellow', 'blue', 'info', 'guide', '0', '9', '']);
  same('the network, by the TV', p.online(), false);
  p.exit(); same('exit', tv.said.pop(), ['exit']);
}

async function samsungPlays() {
  const tv = samsung(), w = page(tv), { av } = tv, p = w.Kashi.platform, host = new Element('div'), seen = [], html = w.document.documentElement.classList.all;
  host.rect = { left: 0, top: 0, width: 640, height: 360 };
  const v = p.video(host); v.onstate((s, d) => seen.push(d ? `${s}:${d}` : s));
  v.play('http://x/a.m3u8', { live: true, start: 5000 });
  check('AVPlay has its place in the page, and the page is told to let it through', host.kids[0]?.type === 'application/avplayer' && html.has('video-under'));
  same('its picture is measured in 1920 by 1080', av.rect, [0, 0, 960, 540]);
  av.l.onbufferingstart(); av.ok(); av.l.onbufferingcomplete();
  same('live: loading, playing', seen.splice(0), ['loading', 'playing']);
  check('a live channel is not wound to a place', !av.did.some((d) => d[0] === 'seek'));
  same('and has no length', v.length(), 0);
  same('the screensaver is off while it plays', tv.webapis.saver.at(-1), 0);
  v.pause(); same('and on in a pause', tv.webapis.saver.at(-1), 1);
  v.resume(); same('pause and on again', seen.splice(0), ['paused', 'playing']);
  av.l.onbufferingstart(); av.l.onbufferingcomplete(); same('it waits for the net, and goes on', seen.splice(0), ['loading', 'playing']);

  av.did.length = 0; w.see(false); w.see(true);
  same('a live one behind another app is let go of, and asked for anew by its address', av.did, [['suspend'], ['restore', 'http://x/a.m3u8']]);
  same('and plays', seen.splice(0), ['playing']);
  av.lost = true; av.did.length = 0; w.see(false); w.see(true);
  check('one that cannot be restored begins again', av.did.some((d) => d[0] === 'open') && seen.splice(0).join() === 'loading'); av.lost = false;
  const old = av.l; v.play('http://x/film.mp4', { start: 9000 });
  same('a film begins where it was left', av.did.at(-1), ['seek', 9000]);
  old.onerror('PLAYER_ERROR_CONNECTION_FAILED'); av.ok();
  same('the end of the one before is not this one’s', seen.splice(0), ['loading', 'playing']);
  same('where it is, and how long', [v.at(), v.length()], [9000, 60000]);
  v.seek(99999999); same('not past its end', av.time, 59000);
  v.pause(); av.did.length = 0; w.see(false); same('hidden, its place is remembered', v.at(), 59000);
  av.was = 'PLAYING'; w.see(true);
  same('and a paused film comes back paused', [av.did.map((d) => d[0]), seen.splice(0)], [['suspend', 'restore', 'pause'], ['paused', 'paused']]);
  av.l.onstreamcompleted(); same('its end', [seen.splice(0), av.state, html.size, host.kids.length], [['ended'], 'NONE', 0, 0]);
  v.play('http://x/b.m3u8'); av.no({ name: 'NotSupportedError' }); same('an error in the beginning', seen.splice(0), ['loading', 'error:NotSupportedError']);
  v.play('http://x/b.m3u8'); av.ok(); av.l.onerror('PLAYER_ERROR_CONNECTION_FAILED'); same('and later', seen.splice(0), ['loading', 'playing', 'error:PLAYER_ERROR_CONNECTION_FAILED']);
  av.bad = true; v.play('nonsense'); same('an address it does not take', seen.splice(0), ['loading', 'error:InvalidAccessError']); av.bad = false;
  v.play('http://x/b.m3u8'); w.see(false); av.ok?.(); w.see(true); av.ok();
  same('hidden before it began: it begins when it is seen again', seen.splice(0), ['loading', 'loading', 'playing']);
  p.stayAwake(true); v.stop(); same('stopped, and still kept awake', [av.state, tv.webapis.saver.at(-1)], ['NONE', 0]);
  p.stayAwake(false); same('and no more', tv.webapis.saver.at(-1), 1);
  v.destroy(); same('nothing is left listening', w.document.heard.visibilitychange.length, 0);
}

async function onLg() {
  const tv = lg({ answers: { getSystemInfo: { returnValue: true, modelName: 'OLED55', sdkVersion: '6.0' }, getStatus: { returnValue: true, isInternetConnectionAvailable: false } } });
  const w = page(tv), p = w.Kashi.platform;
  same('LG is told from the others', p.kind, 'webos');
  await p.ready(); await nap();
  same('what it is called', p.name(), 'LG OLED55 webOS TV 6.0');
  same('its network', p.online(), false);
  same('its keys', keys(p, [37, 13, 461, 415, 19, 413, 417, 412, 33, 34, 403, 406, 49, 10009]), ['left', 'ok', 'back', 'play', 'pause', 'stop', 'next', 'prev', 'chup', 'chdown', 'red', 'blue', '1', '']);
  p.exit(); same('exit is left to the TV', tv.said.pop(), ['back']);

  const host = new Element('div'), seen = [], v = p.video(host); v.onstate((s, d) => seen.push(d ? `${s}:${d}` : s));
  v.play('http://x/a.m3u8', { live: true }); let el = host.kids[0];
  same('a stream is given with its type', el.kids[0]?.type, 'application/vnd.apple.mpegurl');
  el.fire('loadedmetadata'); el.fire('playing'); el.fire('waiting'); el.fire('playing');
  same('<video> through its states', seen.splice(0), ['loading', 'playing', 'loading', 'playing']);
  el.kids[0].fire('error'); same('a stream that does not open', seen.splice(0), ['error:source']);
  v.play('http://x/f.mp4', { start: 7000 }); el.fire('playing'); el = host.kids[0]; el.duration = 100; el.fire('loadedmetadata'); el.fire('playing');
  same('a film from its place, and nothing from the one before', [seen.splice(0), v.at(), v.length(), host.kids.length], [['loading', 'playing'], 7000, 100000, 1]);
  v.seek(500000); same('not past its end', v.at(), 100000);
  el.currentTime = 42; w.see(false); same('hidden: the decoder is free, the place kept', [host.kids.length, v.at()], [0, 42000]);
  v.pause(); w.see(true); el = host.kids[0]; el.fire('loadedmetadata');
  same('and paused meanwhile, it comes back so', [el.currentTime, el.did, seen.splice(0)], [42, [], ['loading', 'paused']]);
  el.fire('ended'); el.error = { code: 3 }; el.fire('error'); same('end and error', seen.splice(0), ['ended', 'error:media 3']);
  v.destroy(); same('nothing is left', [host.kids.length, w.document.heard.visibilitychange.length], [0, 0]);
}

async function inBrowser() {
  const w = page(), p = w.Kashi.platform;
  same('a plain browser', p.kind, 'browser');
  same('its keys', keys(p, [27, 8, 13, 33, 49]), ['back', 'back', 'ok', 'chup', '1']);
  same('a letter taken back in a field is not "back"', p.keyOf({ keyCode: 8, target: { tagName: 'INPUT' } }), '');
}

function manifests() {
  const xml = fs.readFileSync(path.join(smart, 'tizen', 'config.xml'), 'utf8'), open = [];
  const plain = xml.replace(/<\?[^]*?\?>|<!--[^]*?-->/g, '');
  let well = !/&(?!amp;|lt;|gt;|quot;|apos;)/.test(plain);
  for (const [, end, name, , alone] of plain.matchAll(/<(\/?)([\w:-]+)((?:\s+[\w:-]+="[^"<]*")*)\s*(\/?)>/g)) { if (end) well = well && open.pop() === name; else if (!alone) open.push(name); }
  check('config.xml is well formed', well && !open.length && !/[<>]/.test(plain.replace(/<\/?[\w:-]+(?:\s+[\w:-]+="[^"<]*")*\s*\/?>/g, '')), open.join());
  const has = (s) => xml.includes(s);
  check('its ids', has('package="KashiLive1"') && has('<tizen:application id="KashiLive1.live"') && has('required_version="4.0"'));
  const wants = [...xml.matchAll(/privilege name="[^"]*\/([^"/]+)"/g)].map((m) => m[1]).sort();
  same('and no privilege but these public ones', wants, ['internet', 'network.public', 'productinfo', 'tv.inputdevice']);
  const json = (f) => JSON.parse(fs.readFileSync(path.join(smart, 'webos', f), 'utf8'));
  const app = json('appinfo.json'); same('webOS: its id', app.id, 'ir.kashi.live');
  check('it hears the back key itself', app.disableBackHistoryAPI === true && app.main === 'index.html');
  const size = (f) => { const b = fs.readFileSync(path.join(smart, f)); return b.toString('latin1', 1, 4) === 'PNG' && [b.readUInt32BE(16), b.readUInt32BE(20)]; };
  same('icons', [size('webos/' + app.icon), size('webos/' + app.largeIcon), size('tizen/icon.png')], [[80, 80], [130, 130], [512, 423]]);
}

(async () => {
  manifests(); await onSamsung(); await samsungPlays(); await onLg(); await inBrowser();
  console.log(failed ? `${failed} failed` : 'all passed'); process.exit(failed ? 1 : 0);
})().catch((e) => { console.error(e); process.exit(1); });
