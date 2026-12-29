package ir.kashi.live

import java.util.Locale

/** Recognize whole words only. A number, plus sign or unknown word always remains in the name. */
internal data class Query(
    val name: String,
    val country: String? = null,
    val language: String? = null,
    val category: String? = null,
    val countryName: String? = null
)

internal class QueryParser(codes: List<String>) {
    private val countries = buildMap {
        for (code in codes) {
            val country = Locale("", if (code == "UK") "GB" else code)
            for (locale in listOf(Locale.ENGLISH, Locale("fa"))) {
                val key = SearchKey.normalize(country.getDisplayCountry(locale))
                if (key.length >= 3) put(key, code)
            }
        }
        putAll(aliases(
            "UK" to "بریتانیا|انگلستان|انگلیس|britain|uk|greatbritain",
            "US" to "آمریکا|امریکا|usa|america|ایالاتمتحده", "TR" to "ترکیه|turkey|türkiye",
            "AE" to "امارات|uae", "IR" to "ایران|iran", "SA" to "عربستان"
        ))
    }

    fun parse(input: String): Query {
        val raw = SearchKey.normalize(input)
        StationAliases.resolve(raw)?.let { return Query(it) }
        val tokens = separators.split(input).map(SearchKey::normalize).filter { it.isNotEmpty() }
        val words = if (tokens.size > 1) tokens.filterNot { it in wrappers } else tokens
        val joined = words.joinToString("")
        StationAliases.resolve(joined)?.let { return Query(it) }
        if (joined in setOf("جم", "جمتیوی", "جمگروپ", "gem", "gemtv", "gemgroup"))
            return Query("gem", language = "fas")
        val language = words.firstNotNullOfOrNull(languages::get)
        val category = words.firstNotNullOfOrNull { ChannelGroups.sportSearch(it) ?: categories[it] }
        val rest = words.filterNot { word ->
            (language != null && languages[word] == language) ||
                (category != null && (ChannelGroups.sportSearch(word) ?: categories[word]) == category)
        }.joinToString("")
        // "France 24" and "Iran International" are names, even when a language is appended.
        if (rest == "حیاتوحش" || rest == "wildlife") {
            if (category == "documentary" || category == null) return Query("", language=language, category="wild")
        }
        if (rest in setOf("جم","gem","gemgroup","جمگروپ") && (language == null || language == "fas"))
            return Query("gem", language="fas", category=category)
        val country = countries[rest]
        val includeName = country != null && category == null && language == null
        return Query(if (country == null) StationAliases.resolve(rest) ?: rest else "", country, language, category,
            if (includeName) rest else null)
    }

    companion object {
        internal val separators = Regex("[\\s،,;/]+")
        internal val wrappers = setOf("شبکه","شبکههای","شبکهها","کانال","کانالهای","کانالها",
            "channel","channels","shabake","shabakeh","پخش","زنده","الان","اکنون","live","now")
        private fun aliases(vararg entries: Pair<String, String>): Map<String, String> = buildMap {
            for ((code, names) in entries) {
                names.split('|').forEach { put(SearchKey.normalize(it), code) }
            }
        }

        val languages = aliases(
            "tgk" to "تاجیکی|tajik|тоҷикӣ", "prd" to "دری|dari", "fas" to "فارسی|پارسی|persian|farsi|parsi|ایرانی", "eng" to "انگلیسی|english", "ara" to "عربی|arabic",
            "tur" to "ترکی|turkish|ترکیاستانبولی|türkçe|turkce|torki", "fra" to "فرانسوی|french", "deu" to "آلمانی|german",
            "rus" to "روسی|russian", "spa" to "اسپانیایی|spanish", "ita" to "ایتالیایی|italian",
            "kur" to "کردی|kurdish", "urd" to "اردو|urdu", "hin" to "هندی|hindi",
            "aze" to "آذری|آذربایجانی|azeri|azari|azərbaycan|azerbaijani|ترکیآذری", "zho" to "چینی|chinese", "por" to "پرتغالی|portuguese"
        )
        internal val categories = aliases(
            "news" to "خبر|خبری|اخبار|news|akhbar|khabari",
            "sports" to "ورزش|ورزشی|sport|sports|varzeshi|فوتبال|football|soccer|futbal|footbal",
            "music" to "موسیقی|موزیک|music|آهنگ", "movies" to "فیلم|سینمایی|movie|movies|film|cinema|فیلمسینمایی",
            "series" to "سریال|series", "kids" to "کودک|کودکان|kids|کارتون|cartoon|cartoons",
            "documentary" to "مستند|documentary|documentaries", "entertainment" to "سرگرمی|entertainment",
            "education" to "آموزشی|education", "general" to "عمومی|general",
            "animation" to "انیمیشن|animation", "culture" to "فرهنگی|culture",
            "comedy" to "کمدی|طنز|comedy", "religious" to "مذهبی|religious"
        )
    }
}

/** Resolve frequent keyboard and spoken spellings into keys already indexed in SQLite. */
internal object StationAliases {
    private val aliases = buildMap<String,String> {
        fun mapTo(target: String,vararg forms: String) {
            for (form in forms) put(SearchKey.normalize(form), SearchKey.normalize(target))
        }
        val digits = listOf("yek|yak|1|یک","do|dow|2|دو","seh|se|3|سه","chahar|chahaar|char|4|چهار","panj|5|پنج")
        digits.forEachIndexed { i, variants ->
            for (n in variants.split('|')) {
                for (prefix in listOf("shabakeh","shabake","shabkeh","shabakeye","شبکه","irib","iribtv","tv")) {
                    mapTo("شبکه${i+1}",prefix+n)
                }
                mapTo("شبکه${i+1}",n+"سیما",n+"sima")
            }
        }
        mapTo("aztv","آز تی وی","آذ تی وی","آذربایجان تی وی")
        mapTo("ictimaitv","اجتماعی آذربایجان","ایچتیمای","ایچتیمای تی وی","ictimai")
        mapTo("xezertv","خزر","خزر تی وی","khazar","khazartv","xəzər")
        mapTo("cbcsport","سی بی سی اسپورت","سی بی سی ورزش","cbc sports")
        mapTo("arb24","ای آر بی ۲۴","آر بی ۲۴","اربی24")
        mapTo("aspor","آ اسپور","آ اسپورت","a sport")
        mapTo("trtspor","تی آر تی ورزش","trt varzesh")
        mapTo("trtbelgesel","مستند ترکیه","تی آر تی مستند")
        mapTo("now","ناو ترکیه","ناو تی وی","now turkey","now tr")
        mapTo("eurosport","یورو اسپورت","یوروسپرت","یورو اسپرت")
        mapTo("eurosport1","یورو اسپورت ۱","یورو اسپرت ۱")
        mapTo("eurosport2","یورو اسپورت ۲","یورو اسپرت ۲")
        mapTo("nbatv","ان بی ای","ان بی ای تی وی")
        mapTo("f1channel","فرمول یک","فرمول ۱","formula 1","formula one","اف یک")
        mapTo("beinsportsxtra","بین اسپورت اکسترا","بی ان اسپورت اکسترا")
        mapTo("fifa+","فیفا پلاس","fifa plus")
        mapTo("realmadridtv","رئال مادرید","رئال مادرید تی وی")
        mapTo("realmadridtvenglish","رئال مادرید انگلیسی")
        mapTo("شبکه نسیم","nasim","nassim","nasimtv")
        mapTo("شبکه خبر","khabar","khabartv","iribkhabar")
        mapTo("شبکه ورزش","varzesh","varzesh tv","varzeshsima","iribvarzesh")
        mapTo("شبکه نمایش","namayesh","namaayesh")
        mapTo("شبکه تماشا","tamasha","tamaasha")
        mapTo("شبکه پویا","pooya","pouya","puya")
        mapTo("شبکه مستند","mostanad","mostanad tv")
        mapTo("ایران اینترنشنال","iranintel","iranint","iranintl","iraninternashnal","iraninternational","ایران انترنشنال","ایران اینترنشنال")
        mapTo("بی بی سی فارسی","bbcfarsi","bbcpersian","bibisifarsi","bbcparsi")
        for (n in listOf("","1","2","3","4")) {
            mapTo("پرشیانا اسپورت "+n,"persianasports"+n,"persianasport"+n,
                "پرشیاناورزش"+n,"پرشیانااسپورت"+n,"پرشیانااسپورتس"+n)
        }
        mapTo("پرشیانا","persiana","persiyana","پرشیانا","پرشینا")
        mapTo("پرشیانا سینما","persianacinema","persianafilm","persianamovies")
        mapTo("ام بی سی پرشیا","mbcpersia","mbcfarsi","mbcparsi")
        mapTo("صدای آمریکا","sedayeamrika","sedayeamerica","voafarsi")
    }

    fun resolve(key: String) = aliases[key]

    /** Try early-character typos only on a full miss. Never guess between two stations. */
    fun correction(key: String): String? {
        if (key.length !in 6..30 || key.any { it.isDigit() || it == '+' }) return null
        var target: String? = null
        for ((alias, canonical) in aliases) {
            if (alias.any { it.isDigit() || it == '+' } || !SearchKey.withinOneEdit(key,alias)) continue
            if (target != null && target != canonical) return null
            target = canonical
        }
        return target?.takeUnless { it == key }
    }
}
