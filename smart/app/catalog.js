// Which channels there are, in what order, and how one is found: Catalog.kt and Query.kt over the list that build.js made of the
// catalogue (channels.js), so that an Android box and these TVs find the same. The lists of ChannelGroups.kt come along in it.
// What needs a guide of programmes is not here: these TVs have none yet.
(function (K) {
  'use strict';
  var MANY = 32, MINE_MOST = 4000;
  /** The kinds one chooses from, in the order of BrowseScreen.kt. */
  var GROUPS = [
    ['', 'همهٔ شبکه‌ها', 'All channels'], ['favorites', 'علاقه‌مندی‌ها', 'Favorites'], ['mine', 'فهرست من', 'My list'], ['recent', 'تازه دیده‌اید', 'Recently watched'],
    ['fas', 'فارسی', 'Persian'], ['eng', 'انگلیسی', 'English'], ['tur', 'ترکی', 'Turkish'], ['aze', 'آذری', 'Azerbaijani'],
    ['documentary', 'مستند', 'Documentary'], ['football', 'فوتبال', 'Football'],
    ['iran_movies', 'فیلم ایرانی', 'Iranian films'], ['iran_series', 'سریال ایرانی', 'Iranian series'],
    ['ara', 'عربی', 'Arabic'], ['news', 'خبری', 'News'], ['sports', 'ورزشی', 'Sports'], ['movies', 'فیلم', 'Movies'],
    ['series', 'سریال', 'Series'], ['music', 'موسیقی', 'Music'], ['kids', 'کودک', 'Kids'], ['education', 'آموزشی', 'Education'],
    ['gem', 'شبکه‌های جم', 'GEM TV'], ['persiana', 'پرشیانا', 'Persiana']
  ];
  /** Editorial lists go by the channels' ids, never by a title: { their name: { id: 1 } }. */
  var IDS = Object.create(null), MORE = [];
  var SPORT = {
    football: 'فوتبال|soccer|football|futbal|footbal',
    clubs: 'باشگاهها|باشگاههایفوتبال|footballclubs',
    iranball: 'فوتبالایران|فوتبالایرانی|iranianfootball',
    euroball: 'فوتبالاروپا|europeanfootball',
    billiards: 'بیلیارد|اسنوکر|billiards|snooker',
    olympic: 'المپیک|ورزشهایالمپیکی|olympic|olympicsports',
    motorbike: 'موتورسواری|motorcycling|motogp',
    formula: 'فرمولیک|فرمول1|formula1|formulaone',
    volleyball: 'والیبال|volleyball',
    basket: 'بسکتبال|basketball',
    baseball: 'بیسبال|baseball',
    wrestling: 'کشتیکج|prowrestling|wrestling',
    esports: 'ورزشالکترونیک|ورزشهایالکترونیک|esports',
    rugby: 'راگبی|rugby',
    motors: 'ورزشهایموتوری|موتوری|موتوراسپرت|motorsport|motorsports',
    combat: 'رزمی|combatsports',
    tennis: 'تنیس|tennis',
    hockey: 'هاکی|hockey',
    golf: 'گلف|golf',
    cricket: 'کریکت|cricket',
    sportsnews: 'خبرورزشی|اخبارورزشی|sportsnews'
  };
  var LANGUAGES = {
    tgk: 'تاجیکی|tajik|тоҷикӣ',
    prd: 'دری|dari',
    fas: 'فارسی|پارسی|persian|farsi|parsi|ایرانی',
    eng: 'انگلیسی|english',
    ara: 'عربی|arabic',
    tur: 'ترکی|turkish|ترکیاستانبولی|türkçe|turkce|torki',
    fra: 'فرانسوی|french',
    deu: 'آلمانی|german',
    rus: 'روسی|russian',
    spa: 'اسپانیایی|spanish',
    ita: 'ایتالیایی|italian',
    kur: 'کردی|kurdish',
    urd: 'اردو|urdu',
    hin: 'هندی|hindi',
    aze: 'آذری|آذربایجانی|azeri|azari|azərbaycan|azerbaijani|ترکیآذری',
    zho: 'چینی|chinese',
    por: 'پرتغالی|portuguese'
  };
  var CATEGORIES = {
    news: 'خبر|خبری|اخبار|news|akhbar|khabari',
    sports: 'ورزش|ورزشی|sport|sports|varzeshi|فوتبال|football|soccer|futbal|footbal',
    music: 'موسیقی|موزیک|music|آهنگ',
    movies: 'فیلم|سینمایی|movie|movies|film|cinema|فیلمسینمایی',
    series: 'سریال|series',
    kids: 'کودک|کودکان|kids|کارتون|cartoon|cartoons',
    documentary: 'مستند|documentary|documentaries',
    entertainment: 'سرگرمی|entertainment',
    education: 'آموزشی|education',
    general: 'عمومی|general',
    animation: 'انیمیشن|animation',
    culture: 'فرهنگی|culture',
    comedy: 'کمدی|طنز|comedy',
    religious: 'مذهبی|religious'
  };
  var LANDS = {
    UK: 'بریتانیا|انگلستان|انگلیس|britain|uk|greatbritain',
    US: 'آمریکا|امریکا|usa|america|ایالاتمتحده',
    TR: 'ترکیه|turkey|türkiye',
    AE: 'امارات|uae',
    IR: 'ایران|iran',
    SA: 'عربستان'
  };
  var STATIONS = [
    'aztv|آز تی وی|آذ تی وی|آذربایجان تی وی',
    'ictimaitv|اجتماعی آذربایجان|ایچتیمای|ایچتیمای تی وی|ictimai',
    'xezertv|خزر|خزر تی وی|khazar|khazartv|xəzər',
    'cbcsport|سی بی سی اسپورت|سی بی سی ورزش|cbc sports',
    'arb24|ای آر بی ۲۴|آر بی ۲۴|اربی24',
    'aspor|آ اسپور|آ اسپورت|a sport',
    'trtspor|تی آر تی ورزش|trt varzesh',
    'trtbelgesel|مستند ترکیه|تی آر تی مستند',
    'now|ناو ترکیه|ناو تی وی|now turkey|now tr',
    'eurosport|یورو اسپورت|یوروسپرت|یورو اسپرت',
    'eurosport1|یورو اسپورت ۱|یورو اسپرت ۱',
    'eurosport2|یورو اسپورت ۲|یورو اسپرت ۲',
    'nbatv|ان بی ای|ان بی ای تی وی',
    'f1channel|فرمول یک|فرمول ۱|formula 1|formula one|اف یک',
    'beinsportsxtra|بین اسپورت اکسترا|بی ان اسپورت اکسترا',
    'fifa+|فیفا پلاس|fifa plus',
    'realmadridtv|رئال مادرید|رئال مادرید تی وی',
    'realmadridtvenglish|رئال مادرید انگلیسی',
    'شبکه نسیم|nasim|nassim|nasimtv',
    'شبکه خبر|khabar|khabartv|iribkhabar',
    'شبکه ورزش|varzesh|varzesh tv|varzeshsima|iribvarzesh',
    'شبکه نمایش|namayesh|namaayesh',
    'شبکه تماشا|tamasha|tamaasha',
    'شبکه پویا|pooya|pouya|puya',
    'شبکه مستند|mostanad|mostanad tv',
    'ایران اینترنشنال|iranintel|iranint|iranintl|iraninternashnal|iraninternational|ایران انترنشنال|ایران اینترنشنال',
    'بی بی سی فارسی|bbcfarsi|bbcpersian|bibisifarsi|bbcparsi',
    'پرشیانا|persiana|persiyana|پرشیانا|پرشینا',
    'پرشیانا سینما|persianacinema|persianafilm|persianamovies',
    'ام بی سی پرشیا|mbcpersia|mbcfarsi|mbcparsi',
    'صدای آمریکا|sedayeamrika|sedayeamerica|voafarsi'
  ];
  /** The words of a card, as BrowseScreen.kt has them. */
  var SPOKEN = { prd: ['دری', 'Dari'], tgk: ['تاجیکی', 'Tajik'], fas: ['فارسی', 'Persian'], eng: ['انگلیسی', 'English'], ara: ['عربی', 'Arabic'], tur: ['ترکی', 'Turkish'], spa: ['اسپانیایی', 'Spanish'],
    hin: ['هندی', 'Hindi'], rus: ['روسی', 'Russian'], fra: ['فرانسوی', 'French'], ita: ['ایتالیایی', 'Italian'], por: ['پرتغالی', 'Portuguese'], deu: ['آلمانی', 'German'], zho: ['چینی', 'Chinese'], kur: ['کردی', 'Kurdish'],
    aze: ['آذری', 'Azerbaijani'], urd: ['اردو', 'Urdu'] };
  var SHOWN = { news: ['خبری', 'News'], sports: ['ورزشی', 'Sports'], movies: ['فیلم', 'Movies'], kids: ['کودک', 'Kids'], music: ['موسیقی', 'Music'], general: ['عمومی', 'General'], entertainment: ['سرگرمی', 'Entertainment'],
    culture: ['فرهنگی', 'Culture'], documentary: ['مستند', 'Documentary'] };
  /** Each country the catalogue has, in English and in Persian. */
  var LAND_NAMES = 'AD|Andorra|آندورا;AE|United Arab Emirates|امارات متحدهٔ عربی;AF|Afghanistan|افغانستان;AG|Antigua & Barbuda|آنتیگوا و باربودا;AL|Albania|آلبانی;AM|Armenia|ارمنستان;AO|Angola|آنگولا;AR|Argentina|آرژانتین;AT|Austria|اتریش;AU|Australia|استرالیا;AW|Aruba|آروبا;AZ|Azerbaijan|جمهوری آذربایجان;BA|Bosnia & Herzegovina|بوسنی و هرزگوین;BB|Barbados|باربادوس;BD|Bangladesh|بنگلادش;BE|Belgium|بلژیک;BF|Burkina Faso|بورکینافاسو;BG|Bulgaria|بلغارستان;BH|Bahrain|بحرین;BI|Burundi|بوروندی;BJ|Benin|بنین;BN|Brunei|برونئی;BO|Bolivia|بولیوی;BQ|Caribbean Netherlands|جزایر کارائیب هلند;BR|Brazil|برزیل;BS|Bahamas|باهاما;BY|Belarus|بلاروس;BZ|Belize|بلیز;CA|Canada|کانادا;CD|Congo - Kinshasa|کنگو - کینشاسا;CG|Congo - Brazzaville|کنگو - برازویل;CH|Switzerland|سوئیس;CI|Côte d’Ivoire|ساحل عاج;CL|Chile|شیلی;CM|Cameroon|کامرون;CN|China|چین;CO|Colombia|کلمبیا;CR|Costa Rica|کاستاریکا;CV|Cape Verde|کیپ‌ورد;CW|Curaçao|کوراسائو;CY|Cyprus|قبرس;CZ|Czechia|چک;DE|Germany|آلمان;DK|Denmark|دانمارک;DO|Dominican Republic|جمهوری دومینیکن;DZ|Algeria|الجزایر;EC|Ecuador|اکوادور;EE|Estonia|استونی;EG|Egypt|مصر;EH|Western Sahara|صحرای غربی;ER|Eritrea|اریتره;ES|Spain|اسپانیا;ET|Ethiopia|اتیوپی;FI|Finland|فنلاند;FR|France|فرانسه;GE|Georgia|گرجستان;GF|French Guiana|گویان فرانسه;GH|Ghana|غنا;GM|Gambia|گامبیا;GN|Guinea|گینه;GP|Guadeloupe|گوادلوپ;GQ|Equatorial Guinea|گینهٔ استوایی;GR|Greece|یونان;GT|Guatemala|گواتمالا;GU|Guam|گوام;GY|Guyana|گویان;HK|Hong Kong SAR China|هنگ‌کنگ، منطقهٔ ویژهٔ اداری چین;HN|Honduras|هندوراس;HR|Croatia|کرواسی;HT|Haiti|هائیتی;HU|Hungary|مجارستان;ID|Indonesia|اندونزی;IE|Ireland|ایرلند;IL|Israel|اسرائیل;IN|India|هند;IQ|Iraq|عراق;IR|Iran|ایران;IS|Iceland|ایسلند;IT|Italy|ایتالیا;JM|Jamaica|جامائیکا;JO|Jordan|اردن;JP|Japan|ژاپن;KE|Kenya|کنیا;KG|Kyrgyzstan|قرقیزستان;KH|Cambodia|کامبوج;KP|North Korea|کرهٔ شمالی;KR|South Korea|کرهٔ جنوبی;KW|Kuwait|کویت;KZ|Kazakhstan|قزاقستان;LA|Laos|لائوس;LB|Lebanon|لبنان;LC|St. Lucia|سنت لوسیا;LK|Sri Lanka|سری‌لانکا;LT|Lithuania|لیتوانی;LU|Luxembourg|لوکزامبورگ;LV|Latvia|لتونی;LY|Libya|لیبی;MA|Morocco|مراکش;MC|Monaco|موناکو;MD|Moldova|مولداوی;ME|Montenegro|مونته‌نگرو;MK|North Macedonia|مقدونیهٔ شمالی;ML|Mali|مالی;MM|Myanmar (Burma)|میانمار (برمه);MN|Mongolia|مغولستان;MO|Macao SAR China|ماکائو، منطقهٔ ویژهٔ اداری چین;MQ|Martinique|مارتینیک;MT|Malta|مالت;MV|Maldives|مالدیو;MW|Malawi|مالاوی;MX|Mexico|مکزیک;MY|Malaysia|مالزی;MZ|Mozambique|موزامبیک;NA|Namibia|نامیبیا;NE|Niger|نیجر;NG|Nigeria|نیجریه;NI|Nicaragua|نیکاراگوئه;NL|Netherlands|هلند;NO|Norway|نروژ;NP|Nepal|نپال;NZ|New Zealand|نیوزیلند;OM|Oman|عمان;PA|Panama|پاناما;PE|Peru|پرو;PG|Papua New Guinea|پاپوا گینهٔ نو;PH|Philippines|فیلیپین;PK|Pakistan|پاکستان;PL|Poland|لهستان;PR|Puerto Rico|پورتوریکو;PS|Palestinian Territories|سرزمین‌های فلسطینی;PT|Portugal|پرتغال;PY|Paraguay|پاراگوئه;QA|Qatar|قطر;RO|Romania|رومانی;RS|Serbia|صربستان;RU|Russia|روسیه;RW|Rwanda|رواندا;SA|Saudi Arabia|عربستان سعودی;SD|Sudan|سودان;SE|Sweden|سوئد;SG|Singapore|سنگاپور;SI|Slovenia|اسلوونی;SK|Slovakia|اسلواکی;SL|Sierra Leone|سیرالئون;SM|San Marino|سان‌مارینو;SN|Senegal|سنگال;SR|Suriname|سورینام;SV|El Salvador|السالوادور;SX|Sint Maarten|سنت مارتن;SY|Syria|سوریه;TD|Chad|چاد;TG|Togo|توگو;TH|Thailand|تایلند;TJ|Tajikistan|تاجیکستان;TM|Turkmenistan|ترکمنستان;TN|Tunisia|تونس;TR|Türkiye|ترکیه;TT|Trinidad & Tobago|ترینیداد و توباگو;TW|Taiwan|تایوان;TZ|Tanzania|تانزانیا;UA|Ukraine|اوکراین;UG|Uganda|اوگاندا;UK|United Kingdom|بریتانیا;US|United States|ایالات متحده;UY|Uruguay|اروگوئه;UZ|Uzbekistan|ازبکستان;VA|Vatican City|واتیکان;VC|St. Vincent & Grenadines|سنت وینسنت و گرنادین;VE|Venezuela|ونزوئلا;VG|British Virgin Islands|جزایر ویرجین بریتانیا;VN|Vietnam|ویتنام;WS|Samoa|ساموآ;XK|Kosovo|کوزوو;YE|Yemen|یمن;ZA|South Africa|افریقای جنوبی;ZW|Zimbabwe|زیمبابوه';

  /* ---------- what is written, as the catalogue has it (SearchKey) ---------- */
  // no \p{L} in these engines: what is no letter and no digit, in the scripts the catalogue has
  var NOT = /[\u0080-\u00a9\u00ab-\u00b4\u00b6-\u00b9\u00bb-\u00bf\u00d7\u00f7\u02c2-\u02c5\u02d2-\u02df\u0300-\u036f\u0375\u037e\u0384\u0385\u0387\u0482-\u0489\u055a-\u055f\u0589-\u05cf\u05f3-\u061f\u064b-\u065f\u066a-\u066d\u0670\u06d4\u06d6-\u06e4\u06e7-\u06ed\u06fd\u06fe\u0700-\u070f\u0711\u0730-\u074c\u0900-\u0903\u093a-\u093c\u093e-\u094f\u0951-\u0957\u0962-\u0965\u0970\u0981-\u0983\u09bc\u09be-\u09cd\u09d7\u0a01-\u0a03\u0a3c-\u0a51\u0a81-\u0a83\u0abc\u0abe-\u0acd\u0b82\u0bbe-\u0bcd\u0c00-\u0c04\u0c3e-\u0c56\u0c81-\u0c83\u0cbc\u0cbe-\u0cd6\u0d00-\u0d03\u0d3e-\u0d4d\u0e31\u0e34-\u0e3f\u0e47-\u0e4f\u0e5a\u0e5b\u2000-\u2070\u207a-\u207e\u208a-\u208f\u20a0-\u20ff\u2190-\u2bff\u3000-\u3004\u3008-\u3020\u302a-\u3030\u303d-\u303f\u3099-\u309c\u30a0\u30fb\ud83c-\ud83f\udc00-\udfff\ufe00-\ufe2f\ufeff]/g;
  function normalize(s) {
    return String(s).normalize('NFKC').toLowerCase().replace(/ـ/g, '').replace(/[يى]/g, 'ی').replace(/ك/g, 'ک').replace(/[آأإ]/g, 'ا')
      .replace(/[۰-۹٠-٩]/g, function (d) { return d.charCodeAt(0) & 15; }).replace(/[\x00-\x2a\x2c-\x2f\x3a-\x60\x7b-\x7f]/g, '').replace(NOT, '');
  }
  /** One insertion, deletion, substitution or adjacent swap. Digits and '+' distinguish services. */
  function nearly(a, b) {
    if (a.length > b.length) return nearly(b, a);
    if (b.length - a.length > 1) return false;
    var i = 0; while (i < a.length && a[i] === b[i]) i++;
    if (i === b.length) return true;
    if (/[\d+]/.test(b[i])) return false;
    if (a.length < b.length) return a.slice(i) === b.slice(i + 1);
    if (/[\d+]/.test(a[i])) return false;
    if (a.slice(i + 1) === b.slice(i + 1)) return true;
    return i + 1 < a.length && a[i] === b[i + 1] && a[i + 1] === b[i] && a.slice(i + 2) === b.slice(i + 2);
  }

  /** { its other names, normalized: what they stand for }. */
  function turned(o) { var out = Object.create(null); Object.keys(o).forEach(function (k) { o[k].split('|').forEach(function (n) { out[normalize(n)] = k; }); }); return out; }
  function has(list, x) { return list.indexOf(x) >= 0; }
  var languages = turned(LANGUAGES), categories = turned(CATEGORIES), sport = turned(SPORT), stations = Object.create(null), countries = null;
  (function () {
    function to(target, forms) { forms.forEach(function (f) { stations[normalize(f)] = normalize(target); }); }
    ['yek|yak|1|یک', 'do|dow|2|دو', 'seh|se|3|سه', 'chahar|chahaar|char|4|چهار', 'panj|5|پنج'].forEach(function (all, i) {
      all.split('|').forEach(function (n) {
        ['shabakeh', 'shabake', 'shabkeh', 'shabakeye', 'شبکه', 'irib', 'iribtv', 'tv'].forEach(function (p) { to('شبکه' + (i + 1), [p + n]); });   // fa
        to('شبکه' + (i + 1), [n + 'سیما', n + 'sima']);                                                                                            // fa
      });
    });
    STATIONS.forEach(function (s) { var all = s.split('|'); to(all[0], all.slice(1)); });
    ['', '1', '2', '3', '4'].forEach(function (n) { to('پرشیانا اسپورت ' + n, ['persianasports' + n, 'persianasport' + n, 'پرشیاناورزش' + n, 'پرشیانااسپورت' + n, 'پرشیانااسپورتس' + n]); });  // fa
  })();
  function correction(key) {
    if (key.length < 6 || key.length > 30 || /[\d+]/.test(key)) return null;
    var target = null;
    for (var a in stations) {
      if (/[\d+]/.test(a) || !nearly(key, a)) continue;
      if (target !== null && target !== stations[a]) return null;                // never a guess between two stations
      target = stations[a];
    }
    return target === key ? null : target;
  }

  var WRAPPERS = ['شبکه', 'شبکههای', 'شبکهها', 'کانال', 'کانالهای', 'کانالها', 'channel', 'channels', 'shabake', 'shabakeh', 'پخش', 'زنده', 'الان', 'اکنون', 'live', 'now'];
  var GEM = ['جم', 'جمتیوی', 'جمگروپ', 'gem', 'gemtv', 'gemgroup'];
  /** QueryParser: whole words only. A number, a plus sign or an unknown word always stays in the name. */
  function parse(input) {
    var raw = normalize(input); if (stations[raw]) return { name: stations[raw] };
    var words = String(input).split(/[\s،,;/]+/).map(normalize).filter(Boolean);
    if (words.length > 1) words = words.filter(function (w) { return !has(WRAPPERS, w); });
    var joined = words.join(''); if (stations[joined]) return { name: stations[joined] };
    if (has(GEM, joined)) return { name: 'gem', language: 'fas' };
    function first(of) { for (var i = 0; i < words.length; i++) { var v = of(words[i]); if (v) return v; } return null; }
    function kind(w) { return sport[w] || categories[w]; }
    var language = first(function (w) { return languages[w]; }), category = first(kind);
    var rest = words.filter(function (w) { return !(language && languages[w] === language) && !(category && kind(w) === category); }).join('');
    if ((rest === 'حیاتوحش' || rest === 'wildlife') && (category === 'documentary' || !category)) return { name: '', language: language, category: 'wild' };
    if (has(['جم', 'gem', 'gemgroup', 'جمگروپ'], rest) && (!language || language === 'fas')) return { name: 'gem', language: 'fas', category: category };
    var land = countries[rest];
    return { name: land ? '' : stations[rest] || rest, country: land, language: language, category: category, countryName: land && !category && !language ? rest : null };
  }
  /** Catalog.interpret. */
  function interpret(input) {
    var raw = normalize(input); if (raw.length < 2) return { name: raw };
    var parsed = parse(input);
    if (raw === 'مستند') return parsed;
    if (has(['مستندحیاتوحش', 'حیاتوحش', 'wildlifedocumentary', 'wildlifedocumentaries', 'wildlife'], raw)) return { name: '', category: 'wild' };
    if (sport[raw]) return { name: '', category: sport[raw] };
    if (has(['فیلمایرانی', 'سینمایایران', 'iranianmovies'], raw)) return { name: '', category: 'iran_movies' };
    if (has(['سریالایرانی', 'iranianseries'], raw)) return { name: '', category: 'iran_series' };
    // a whole name comes before what its words may mean: «شبکه ورزش» is a channel
    if (parsed.name !== raw && terms.some(function (t) { return t.kind === 0 && t.k === raw; })) return { name: raw };
    return parsed;
  }

  /* ---------- the list ---------- */
  var all = [], byId = Object.create(null), terms = [], codes = [], mine = [], loading = null, cache = [], SOME = 12;
  function order() {
    all.sort(function (a, b) { return b.priority - a.priority || (a.id < b.id ? -1 : 1); });
    all.forEach(function (c, i) { c.at = i; });
  }
  function csv(s) { return s ? s.split(',') : []; }
  function read(o) {
    Object.keys(o.ids).forEach(function (k) { IDS[k] = Object.create(null); o.ids[k].forEach(function (id) { IDS[k][id] = 1; }); });
    MORE = o.more;
    all = o.channels.map(function (c) {
      return { id: c[0], name: c[1], fa: c[2], country: c[3], langs: csv(c[4]), cats: csv(c[5]), priority: c[6],
        sources: c[7].map(function (s) { return { url: s[0], quality: s[1], lang: s[2], feed: s[3] }; }) };
    });
    terms = o.terms.map(function (t) { return { k: t[0], kind: t[1], of: t[2] }; });
    var seen = Object.create(null); byId = Object.create(null);
    all.forEach(function (c) { byId[c.id] = c; if (c.country) seen[c.country] = 1; });
    codes = Object.keys(seen).sort();
    countries = Object.create(null);
    LAND_NAMES.split(';').forEach(function (l) { l = l.split('|'); if (seen[l[0]]) l.slice(1).forEach(function (n) { n = normalize(n); if (n.length >= 3) countries[n] = l[0]; }); });
    var more = turned(LANDS); for (var n in more) countries[n] = more[n];
    order();
    // a term says its channels by their place in the file
    var file = o.channels.map(function (c) { return byId[c[0]]; });
    terms.forEach(function (t) { t.of = t.of.map(function (i) { return file[i]; }); });
    var later = K.store.get('lineup', {}); add(later.rows, later.links);
    readMine();
  }

  var ID = /^[A-Za-z0-9+_-]{1,64}\.[a-z]{2}$/, PATH = /^https:\/\/[a-z0-9.-]+\/[A-Za-z0-9_.\/+:-]+\.m3u8$/, LANG = /^[a-z]{3}$/;
  /**
   * What was published after this app was made (lineup.js): [rows] are channels, [links] more addresses of channels that are there.
   * It only ever adds, by the rules of SatelliteList.kt and ReviewedLinks.kt, and adding the same again changes nothing. → whether anything came.
   */
  function add(rows, links) {
    var used = Object.create(null), came = false;
    all.forEach(function (c) { c.sources.forEach(function (s) { used[s.url] = 1; }); });
    (rows || []).slice(0, 800).forEach(function (r) {
      var lang = r.lang || 'fas', c;
      if (!ID.test(r.id) || !PATH.test(r.url) || !LANG.test(lang) || used[r.url] || !r.name || !r.fa) return;
      c = byId[r.id];
      if (c) {
        // a channel that is there gets a better address of its own provider only
        var s = c.sources[0]; if (!s || lang !== 'fas' || s.lang !== 'fas' || s.url.split('/hls/')[0] !== r.url.split('/hls/')[0]) return;
        c.sources.unshift({ url: r.url, quality: '', lang: lang, feed: s.feed });
      } else {
        c = byId[r.id] = { id: r.id, name: String(r.name).slice(0, 80), fa: String(r.fa).slice(0, 80), country: r.id.slice(-2).toUpperCase(), langs: [lang], cats: csv(r.cats), priority: lang === 'fas' ? 1000 : 0,
          sources: [{ url: r.url, quality: '', lang: lang, feed: 'Main' }] };
        all.push(c); words(c); IDS.arrivals[c.id] = 1; if (!has(codes, c.country)) codes = codes.concat(c.country).sort();
      }
      used[r.url] = 1; came = true;
    });
    (links || []).slice(0, 160).forEach(function (l) {
      var c = byId[l.id], s = c && c.sources[0];
      if (!s || !PATH.test(l.url) || used[l.url] || s.lang !== 'fas' || c.sources.length >= 5 || c.sources.some(function (o) { return o.lang !== s.lang || o.feed !== s.feed; })) return;
      c.sources.push({ url: l.url, quality: '', lang: s.lang, feed: s.feed }); used[l.url] = 1; came = true;
    });
    if (came) { order(); cache = []; }
    return came;
  }
  /** What a new channel is found by: its names, and each without its first words. */
  function words(c) {
    var known = Object.create(null);
    [c.name, c.fa].forEach(function (name) {
      name.trim().split(/ +/).slice(0, 8).forEach(function (w, i) {
        var k = normalize(name.trim().split(/ +/).slice(i).join('')); if (!k || known[k]) return;
        known[k] = 1; terms.push({ k: k, kind: i ? 1 : 0, of: [c] });
      });
    });
  }

  /** Is this channel of that kind? */
  function matches(scope, c) {
    var ids = IDS[scope];
    if (scope === 'persianFamily') return has(c.langs, 'fas') || has(c.langs, 'prd') || has(c.langs, 'tgk');
    if (!ids) return has(codesOfLanguages, scope) ? has(c.langs, scope) : has(c.cats, scope);
    return !!ids[c.id] || (scope === 'aze' && has(c.langs, scope)) || (scope === 'documentary' && has(c.cats, scope));
  }
  var codesOfLanguages = Object.keys(LANGUAGES);

  /** Catalog.find. [among]: only these, in the order they have. */
  function find(q, scope, among, recent, again) {
    var land = scope.indexOf('country:') === 0 ? scope.slice(8) : null, named = null;
    if (q.countryName) { named = Object.create(null); terms.forEach(function (t) { if (t.kind === 0 && t.k.indexOf(q.countryName) === 0) t.of.forEach(function (c) { named[c.id] = 1; }); }); }
    function fits(c) {
      return (!among || among[c.id]) && (land ? c.country === land : !scope || matches(scope, c)) && (!q.language || matches(q.language, c)) && (!q.category || matches(q.category, c))
        && (!q.country || c.country === q.country || !!(named && named[c.id]));
    }
    function first(c) { return has(recent, c.id) ? 0 : 1; }
    var key = q.name;
    if (!key) {
      var some = all.filter(fits);
      return recent.length ? some.filter(function (c) { return !first(c); }).concat(some.filter(first)) : some;
    }
    var found = Object.create(null), out = [];
    terms.forEach(function (t) {
      if (t.k.lastIndexOf(key, 0) !== 0) return;
      var how = 2 * t.kind + (t.k === key ? 0 : 1);
      t.of.forEach(function (c) {
        var f = found[c.id];
        if (f === undefined) { f = found[c.id] = fits(c) ? { c: c, how: how, long: t.k.length, first: first(c) } : null; if (f) out.push(f); }
        else if (f) { f.how = Math.min(f.how, how); f.long = Math.min(f.long, t.k.length); }
      });
    });
    if (out.length) return out.sort(function (a, b) { return a.how - b.how || a.first - b.first || b.c.priority - a.c.priority || a.long - b.long || a.c.at - b.c.at; }).map(function (f) { return f.c; });
    if (key.length < 5 || key.length > 96) return [];
    var other = !again && correction(key);
    if (other) return find({ name: other, country: q.country, language: q.language, category: q.category, countryName: q.countryName }, scope, among, recent, true);
    // a letter wrong, looked for only after a miss
    var near = [], had = Object.create(null);
    terms.forEach(function (t) { if (t.k.slice(0, 2) === key.slice(0, 2) && Math.abs(t.k.length - key.length) <= 1 && nearly(key, t.k)) t.of.forEach(function (c) { if (fits(c)) near.push({ c: c, kind: t.kind }); }); });
    return near.sort(function (a, b) { return a.kind - b.kind || a.c.at - b.c.at; }).map(function (n) { return n.c; }).filter(function (c) { return !had[c.id] && (had[c.id] = true); });
  }

  /* ---------- the viewer's own list, an M3U ---------- */
  function readMine() {
    mine.forEach(function (c) { delete byId[c.id]; });
    mine = []; cache = [];
    var about = null;
    String(K.store.get('mine', '') || '').split(/\r?\n/).forEach(function (line) {
      line = line.trim();
      if (/^#EXTINF/i.test(line)) {
        var group = /group-title="([^"]*)"/i.exec(line), rest = line.replace(/"[^"]*"/g, '""');
        about = { name: rest.indexOf(',') < 0 ? '' : rest.slice(rest.indexOf(',') + 1).trim(), group: group ? group[1] : '' };
      } else if (/^https?:\/\/\S+$/i.test(line) && mine.length < MINE_MOST) {
        var a = about || { name: '', group: '' }, id = 'm3u:' + K.sha256(line).slice(0, 16); about = null;
        if (byId[id]) return;
        var c = { id: id, name: a.name || line.split('/')[2], fa: '', country: '', langs: [], cats: a.group ? [a.group] : [], priority: 0, sources: [{ url: line, quality: '', lang: '', feed: '' }], mine: true };
        c.key = normalize(c.name) + '\n' + normalize(a.group);
        mine.push(c); byId[id] = c;
      }
    });
  }
  function ofMine(list, key) { return key ? list.filter(function (c) { return c.mine && c.key.indexOf(key) >= 0; }) : list.filter(function (c) { return c.mine; }); }

  function ask(scope, q, recent) {
    var key = normalize(q), saved = scope === 'favorites' ? K.store.get('favourites', []) : scope === 'recent' ? K.store.get('recent', []) : null;
    if (q && !key) return [];
    if (saved) {
      saved = saved.map(function (id) { return byId[id]; }).filter(Boolean);
      if (!q) return saved;
      var in_ = Object.create(null), hit = Object.create(null); saved.forEach(function (c) { if (!c.mine) in_[c.id] = 1; });
      find(interpret(q), '', in_, []).concat(ofMine(saved, key)).forEach(function (c) { hit[c.id] = 1; });
      return saved.filter(function (c) { return hit[c.id]; });
    }
    if (scope === 'mine') return ofMine(mine, key);
    var found = find(q ? interpret(q) : { name: '' }, scope, null, q ? recent.filter(function (id) { return id.indexOf('m3u:') !== 0; }) : []);
    return q && !scope ? ofMine(mine, key).concat(found) : found;
  }

  K.catalog = {
    /** The list is large, and is read only where the live TV is first asked for. */
    load: function () {
      if (all.length) return Promise.resolve();
      if (!loading) loading = new Promise(function (ok, no) {
        if (K.channels) return ok();
        var s = document.createElement('script'); s.src = 'channels.js';
        s.onload = function () { if (K.channels) ok(); else no(new Error('channels.js has no channels')); };
        s.onerror = function () { s.parentNode.removeChild(s); no(new Error('channels.js did not come')); };
        document.head.appendChild(s);
      }).then(function () { read(K.channels); K.channels = null; });              // twice in memory is too much for a small TV
      loading.catch(function () { loading = null; });
      return loading;
    },
    groups: function (lang) {
      return GROUPS.filter(function (g) { return g[0] !== 'mine' || mine.length; }).map(function (g) { return { id: g[0], label: K.txIn(lang || K.lang(), g[1], g[2]) }; });
    },
    /** The kinds of ChannelGroups.kt, past those above. */
    more: function () { return MORE.map(function (g) { return { id: g[0], label: K.tx(g[1], g[2]) }; }); },
    /** What a card says of a channel: its language, its country, what it shows. */
    about: function (c) {
      function of(list, code) { var w = list[code]; return w ? K.tx(w[0], w[1]) : ''; }
      if (c.mine) return c.cats[0] || K.tx('فهرست من', 'My list');
      return [of(SPOKEN, c.langs[0]) || (c.langs[0] || '').toUpperCase(), c.country && K.catalog.land(c.country), of(SHOWN, c.cats[0])].filter(Boolean).join(' · ');
    },
    /** A country by its two letters. The TVs cannot name them themselves (no Intl.DisplayNames). */
    land: function (code) { var l = named()[outward(code)]; return l ? K.tx(l[2], l[1]) : code; },
    /** The catalogue says UK for what the rest of the world, and a phone, knows as GB. */
    countries: function () { return codes.map(outward).filter(function (c, i, a) { return a.indexOf(c) === i; }).sort(); },
    outward: outward,
    /** [scope]: one of the groups, or country:GB. The whole list, in its order. */
    list: function (scope, q) {
      scope = scope || ''; q = String(q || '').trim().slice(0, 96).trim();
      if (scope.indexOf('country:') === 0) { scope = 'country:' + scope.slice(8).toUpperCase(); if (scope === 'country:GB' && !has(codes, 'GB')) scope = 'country:UK'; }
      // what was seen lately comes first among equals
      var recent = q ? K.store.get('recent', []).slice(0, MANY) : [], mark = [scope, q, recent, scope === 'favorites' && K.store.get('favourites', []), scope === 'recent' && K.store.get('recent', [])].join('\n');
      for (var i = 0; i < cache.length; i++) if (cache[i].mark === mark) return cache[i].list;
      var list = ask(scope, q, recent);
      cache.unshift({ mark: mark, list: list }); cache.length = Math.min(cache.length, SOME);
      return list;
    },
    get: function (id) { return byId[id] || null; },
    isFavourite: function (id) { return has(K.store.get('favourites', []), id); },
    toggleFavourite: function (id, on) {
      var f = K.store.get('favourites', []).filter(function (x) { return x !== id; });
      K.store.set('favourites', on ? f.concat(id) : f);
    },
    /** It played: the last one first. */
    seen: function (id) { K.store.set('recent', [id].concat(K.store.get('recent', []).filter(function (x) { return x !== id; })).slice(0, MANY)); },
    name: function (c, lang) { return (lang || K.lang()) === 'en' ? c.name || c.fa : c.fa || c.name; },
    /** → how many channels it has; an empty text takes them away. */
    setMine: function (text) { K.store.set('mine', String(text || '')); readMine(); return mine.length; },
    add: add,
    normalize: normalize
  };
  var names = null;
  function named() { if (!names) { names = Object.create(null); LAND_NAMES.split(';').forEach(function (l) { l = l.split('|'); names[outward(l[0])] = l; }); } return names; }
  function outward(c) { return c === 'UK' ? 'GB' : c; }
})(window.Kashi = window.Kashi || {});
