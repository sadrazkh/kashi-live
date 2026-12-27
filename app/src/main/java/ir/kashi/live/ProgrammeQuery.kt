package ir.kashi.live

/** Cheap substring seeds for Guide.search followed by strict normalized checks on bounded results. */
internal class ProgrammeQuery private constructor(
    val liveOnly: Boolean,
    val language: String?,
    val category: String?,
    val terms: List<String>,
    private val groups: List<List<String>>
) {
    fun matches(title: String): Boolean {
        val key = SearchKey.normalize(title)
        return groups.all { alternatives -> alternatives.any(key::contains) }
    }

    fun matches(p: Programme, now: Long = System.currentTimeMillis()): Boolean =
        (!liveOnly || now in p.start until p.end) && matches(p.title)

    companion object {
        private val live = setOf("الان","اکنون","زنده","همینالان","live","now","alan")
        private val topics = buildMap<String,List<String>> {
            fun add(terms: String, aliases: String = "") {
                val seeds = terms.split('|')
                (seeds + aliases.split('|')).filter(String::isNotBlank).forEach {
                    putIfAbsent(SearchKey.normalize(it),seeds)
                }
            }
            add("فوتبال|football|soccer","footbal|futbal|فوتبالی")
            add("ورزش|sport|مسابقه","ورزشی|sports|varzeshi")
            add("فیلم|movie|film","فیلمها|سینمایی|cinema|movies")
            add("سریال|series","مجموعه")
            add("خبر|اخبار|news","خبری|akhbar|khabar")
            add("کارتون|انیمیشن|cartoon","animation|پویانمایی")
            add("کودک|kids|کارتون","کودکان")
            add("موسیقی|موزیک|music","ahang")
            add("استقلال|esteghlal|esteqlal")
            add("پرسپولیس|persepolis|perspolis")
            add("والیبال|volleyball")
            add("دوبله|دوبلۀ|dubbed","doble|dobleh")
        }
        fun parse(text: String): ProgrammeQuery {
            val words = QueryParser.separators.split(text.take(96))
                .map(SearchKey::normalize).filter(String::isNotEmpty)
            val language = words.firstNotNullOfOrNull(QueryParser.languages::get)
            val category = words.firstNotNullOfOrNull(QueryParser.categories::get)
            val liveOnly = words.any { it in live }
            val keywords = words.filterNot { it in live || it == "پخش" || it in QueryParser.languages }
            val content = keywords.map { topics[it] ?: listOf(it) }.distinct()
            val seeds = content.firstOrNull().orEmpty().let { values ->
                val single = values.singleOrNull()
                if (single?.startsWith('ا') == true) values + ("آ"+single.drop(1)) else values
            }
            val groups = content.map { alternatives ->
                val extra = if (!liveOnly) emptyList() else when (alternatives.first()) {
                    "ورزش" -> listOf("فوتبال","والیبال","بسکتبال","کشتی آزاد","تنیس","فوتسال","football","soccer","tennis","volleyball","basketball")
                    "فیلم" -> listOf("سینمایی","سریال","series","cinema")
                    else -> emptyList()
                }
                (alternatives + extra).map(SearchKey::normalize)
            }
            return ProgrammeQuery(liveOnly, language, category, seeds, groups)
        }
    }
}
