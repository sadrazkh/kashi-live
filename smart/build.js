'use strict';
// Makes Kashi Live for Samsung and LG TVs out of smart/ and the Android app's own channels, categories and fonts:
//   node smart/build.js <folder>
// <folder>/tizen is what goes into the .wgt (wgt.js), <folder>/webos into the .ipk (ares-package). Node 22.13 or newer, for its own SQLite.
const fs = require('fs'), path = require('path');
const ROOT = path.join(__dirname, '..'), MAIN = path.join(ROOT, 'app/src/main');
const IDS = { tizen: 'KashiLive1.live', webos: 'ir.kashi.live' };

/** The Android app's version is this one's too. */
function version() {
  const m = /^\s*versionName\s+'([^']+)'/m.exec(fs.readFileSync(path.join(ROOT, 'app/build.gradle'), 'utf8')); if (!m) throw new Error('app/build.gradle has no versionName');
  return m[1];
}
/** Both stores take three numbers and nothing else: of 0.5.0-beta.1 they get 0.5.0. Tizen's end at 255.255.65535. */
function numbers(name) {
  const m = /^(\d+)\.(\d+)\.(\d+)(-|$)/.exec(name); if (!m) throw new Error(`${name} is no version`);
  const n = m.slice(1, 4).map(Number);
  if (n[0] > 255 || n[1] > 255 || n[2] > 65535) throw new Error(`a Samsung TV takes no version ${name}: 255.255.65535 is the last one`);
  return n.join('.');
}

/** The categories as ChannelGroups.kt has them, so that they are kept in one place: { ids: { name: [channel] }, more: [[name, Persian, English]] }. */
function groups(kotlin = fs.readFileSync(path.join(MAIN, 'java/ir/kashi/live/ChannelGroups.kt'), 'utf8')) {
  const ids = {}, labels = new Map(), quoted = (s) => [...s.matchAll(/"([^"]+)"/g)].map((m) => m[1]);
  for (const [, name, body] of kotlin.matchAll(/"(\w+)"\s+to\s+setOf\(([^)]*)\)/g)) ids[name] = quoted(body);
  for (const [, name, held] of kotlin.matchAll(/"(\w+)"\s+to\s+(\w+)\s*[,)\n]/g)) {
    const m = new RegExp(`val\\s+${held}\\s*=\\s*setOf\\(([^)]*)\\)`).exec(kotlin); if (m) ids[name] = quoted(m[1]);
  }
  const said = (val) => {
    const m = new RegExp(`val\\s+${val}\\s+get\\(\\)\\s*=\\s*linkedMapOf\\(([\\s\\S]*?)\\)\\s*\\n(?=\\s*(?:val|//|fun|private|\\n))`).exec(kotlin); if (!m) throw new Error(`ChannelGroups.kt has no ${val}`);
    return [...m[1].matchAll(/"(\w+)"\s+to\s+liveText\(\s*"([^"]*)"\s*,\s*"([^"]*)"\s*\)/g)].map((x) => x.slice(1, 4));
  };
  const known = Object.fromEntries([...said('sourceFilters'), ...said('availability')].map((g) => [g[0], g]));
  for (const g of [known.arrivals, known.persianFamily, ...['sportLabels', 'moreSports', 'specialties', 'regions', 'cartoons', 'docs'].flatMap(said)]) { if (!g) throw new Error('ChannelGroups.kt has no arrivals or persianFamily'); labels.set(g[0], g); }
  ids.arrivals = fs.readFileSync(path.join(MAIN, 'assets/arrivals.txt'), 'utf8').split(/\s+/).filter(Boolean);
  if (Object.keys(ids).length < 30 || labels.size < 30) throw new Error(`only ${Object.keys(ids).length} lists and ${labels.size} categories were found in ChannelGroups.kt: it is written another way now`);
  return { ids, more: [...labels.values()] };
}

/** The catalogue as catalog.js reads it: the words of a channel by its place in the list, not by its id. */
function channels(file = path.join(MAIN, 'assets/catalog.db')) {
  let sqlite; try { sqlite = require('node:sqlite'); } catch (e) { throw new Error(`Node 22.13 or newer is needed for the channels, and this is ${process.version}`); }
  const db = new sqlite.DatabaseSync(file, { readOnly: true });
  try {
    const of = new Map(), at = new Map(), terms = new Map();
    for (const s of db.prepare('SELECT id, url, quality, lang, feed FROM stream ORDER BY id, rank').all()) { if (!of.has(s.id)) of.set(s.id, []); of.get(s.id).push([s.url, s.quality, s.lang, s.feed]); }
    // BackupSources.kt: up to five sources, each beside the one it stands in for
    for (const line of fs.readFileSync(path.join(MAIN, 'assets/backups.tsv'), 'utf8').split('\n')) {
      const [id, anchor, feed, lang, quality, url] = line.trim().split('\t'), some = of.get(id);
      if (url && some && some.length < 5 && some.some((s) => s[0] === anchor && s[3] === feed && s[2] === lang) && !some.some((s) => s[0] === url)) some.push([url, quality, lang, feed]);
    }
    const all = db.prepare('SELECT id, name, fa, country, langs, cats, priority FROM channel ORDER BY id').all()
      .map((c, i) => { at.set(c.id, i); return [c.id, c.name, c.fa, c.country, c.langs, c.cats, c.priority, of.get(c.id) || []]; });
    for (const t of db.prepare('SELECT k, kind, id FROM term ORDER BY k, kind, id').all()) {
      const key = t.kind + t.k; if (!at.has(t.id)) continue;
      if (!terms.has(key)) terms.set(key, [t.k, t.kind, []]);
      terms.get(key)[2].push(at.get(t.id));
    }
    if (all.length < 1000 || !terms.size) throw new Error(`only ${all.length} channels in ${file}`);
    return { v: 1, channels: all, terms: [...terms.values()], ...groups() };
  } finally { db.close(); }
}

// JSON may hold two line ends that a script of ES2015 may not
const script = (o) => JSON.stringify(o).replace(/\u2028/g, '\\u2028').replace(/\u2029/g, '\\u2029');
const put = (text, before, after, where) => { if (text.split(before).length !== 2) throw new Error(`${where} has no single ${before}`); return text.replace(before, () => after); };

function build(out, name = version()) {
  if (fs.existsSync(out) && fs.readdirSync(out).length) throw new Error(`${out} is not empty`);          // what an older build left there would go along
  const n = numbers(name), own = (...p) => path.join(__dirname, ...p), copy = (from, to) => fs.cpSync(from, to, { recursive: true, filter: (f) => !path.basename(f).startsWith('.') });
  const list = `(window.Kashi = window.Kashi || {}).channels = ${script(channels())};\n`, about = `(window.Kashi = window.Kashi || {}).version = ${script(name)};\n`;
  for (const kind of ['tizen', 'webos']) {
    const dir = path.join(out, kind);
    copy(own('app'), dir); copy(own(kind), dir); fs.mkdirSync(path.join(dir, 'fonts'));
    for (const f of ['vazirmatn_500.ttf', 'vazirmatn_800.ttf']) fs.copyFileSync(path.join(MAIN, 'res/font', f), path.join(dir, 'fonts', f));
    fs.copyFileSync(path.join(MAIN, 'assets/OFL-Vazirmatn.txt'), path.join(dir, 'fonts/OFL.txt'));
    fs.writeFileSync(path.join(dir, 'version.js'), about); fs.writeFileSync(path.join(dir, 'channels.js'), list);
  }
  const config = path.join(out, 'tizen/config.xml'), info = path.join(out, 'webos/appinfo.json');
  fs.writeFileSync(config, put(fs.readFileSync(config, 'utf8'), 'version="0.0.0"', `version="${n}"`, 'config.xml'));
  fs.writeFileSync(info, JSON.stringify({ ...JSON.parse(fs.readFileSync(info, 'utf8')), version: n }, null, 2) + '\n');
  return { version: n, wrong: wrong(out) };
}

/** What a TV would only say with a black page: a file that is asked for and not there, one that nobody asks for, and names that do not fit each other. */
function wrong(out) {
  const said = [], bare = (s) => s.replace(/<!--[\s\S]*?-->/g, '');
  for (const dir of ['tizen', 'webos']) {
    const at = path.join(out, dir), has = (f) => fs.existsSync(path.join(at, f)), text = (f) => fs.readFileSync(path.join(at, f), 'utf8');
    const asked = [...bare(text('index.html')).matchAll(/\b(?:src|href)="([^"#]+)"/g)].map((m) => m[1]);
    for (const f of asked) if (/^(https?:)?\/\//.test(f)) said.push(`${dir}: index.html loads ${f} from elsewhere`); else if (!has(f)) said.push(`${dir}: index.html asks for ${f}, which is not there`);
    const own = fs.readdirSync(at).filter((f) => /\.(css|js)$/.test(f) && f !== 'channels.js');
    for (const f of own) if (f.endsWith('.js') && !asked.includes(f)) said.push(`${dir}: nobody loads ${f}`);
    if (asked.find((f) => f.endsWith('.js')) !== 'version.js') said.push(`${dir}: version.js is not the first script`);
    for (const f of own.filter((x) => x.endsWith('.css'))) for (const [, a] of text(f).matchAll(/url\(["']?(?!data:)([^"')]+)["']?\)/g)) if (!has(a)) said.push(`${dir}: ${f} asks for ${a}, which is not there`);
  }
  const config = bare(fs.readFileSync(path.join(out, 'tizen/config.xml'), 'utf8')), app = JSON.parse(fs.readFileSync(path.join(out, 'webos/appinfo.json'), 'utf8'));
  const tag = (re, what) => { const m = re.exec(config); if (!m) said.push(`config.xml has no ${what}`); return m ? m[1] : ''; };
  const same = (what, is, wanted) => { if (is !== wanted) said.push(`${what} is ${is}, not ${wanted}`); };
  same('the application of config.xml', tag(/<tizen:application [^>]*\bid="([^"]*)"/, 'application'), IDS.tizen);
  same('its package', tag(/<tizen:application [^>]*\bpackage="([^"]*)"/, 'package'), IDS.tizen.split('.')[0]);
  same('its profile', tag(/<tizen:profile name="([^"]*)"/, 'profile'), 'tv-samsung');
  for (const f of [tag(/<content src="([^"]*)"/, 'content'), tag(/<icon src="([^"]*)"/, 'icon')]) if (f && !fs.existsSync(path.join(out, 'tizen', f))) said.push(`tizen/${f} is not there`);
  // an element left open is noticed by the TV alone, when it refuses the app
  const open = [];
  for (const [, end, name, , self] of config.replace(/<\?[\s\S]*?\?>/g, '').matchAll(/<(\/?)([\w:.-]+)((?:\s+[\w:.-]+="[^"<]*")*)\s*(\/?)>/g)) {
    if (end) { if (open.pop() !== name) said.push(`config.xml: </${name}> closes another element`); } else if (!self) open.push(name);
  }
  if (open.length) said.push(`config.xml: <${open.pop()}> is not closed`);
  same('the id of appinfo.json', app.id, IDS.webos);
  for (const f of [app.main, app.icon, app.largeIcon]) if (!fs.existsSync(path.join(out, 'webos', f))) said.push(`webos/${f} is not there`);
  return said;
}

module.exports = { build, version, numbers, groups, channels, wrong };
if (require.main === module) {
  const out = process.argv[2]; if (!out) { console.error('node smart/build.js <folder>'); process.exit(1); }
  try {
    const r = build(path.resolve(out)); for (const w of r.wrong) console.error('✗ ' + w);
    if (r.wrong.length) process.exitCode = 1; else console.log(`${out}: Kashi Live ${r.version} for Samsung and LG TVs`);
  } catch (e) { console.error('✗ ' + e.message); process.exitCode = 1; }
}
