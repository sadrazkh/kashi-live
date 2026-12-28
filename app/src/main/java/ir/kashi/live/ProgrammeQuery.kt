package ir.kashi.live

/** Cheap substring seeds for Guide.search followed by strict normalized checks on bounded results. */
internal class ProgrammeQuery private constructor(
    val liveOnly: Boolean,
    val period:String?,
    val language: String?,
    val category: String?,
    val terms: List<String>,
    private val groups: List<List<String>>
) {
    fun matches(title: String): Boolean {
        val key = SearchKey.normalize(title)
        return groups.all { alternatives -> alternatives.any(key::contains) }
    }

    fun window(now:Long,zone:java.time.ZoneId=java.time.ZoneId.systemDefault()):LongRange {
        if (period==null) return now..Long.MAX_VALUE
        val date=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun at(day:Long,hour:Int)=date.plusDays(day).atTime(hour,0).atZone(zone).toInstant().toEpochMilli()
        return when(period) {
            "tomorrow" -> at(1,0) until at(2,0)
            "tonight" -> maxOf(now,at(0,18)) until at(1,0)
            else -> now until at(1,0)
        }
    }

    fun matches(p: Programme, now: Long = System.currentTimeMillis()): Boolean {
        if(liveOnly && now !in p.start until p.end) return false
        if(period!=null) {
            val range=window(now)
            if(p.end<=range.first || p.start>range.last) return false
        }
        return matches(p.title)
    }

    companion object {
        private val times=mapOf("فردا" to "tomorrow","امشب" to "tonight","امروز" to "today",
            "tomorrow" to "tomorrow","tonight" to "tonight","today" to "today")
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
            add("مستند|documentary|belgesel")
            add("حیوانات|حیات وحش|wildlife|animals|nature","جانوران")
            add("فیلم|movie|film|سینمایی","فیلمها|سینمایی|cinema|movies")
            add("سریال|series","مجموعه")
            add("خبر|اخبار|news","خبری|akhbar|khabar")
            add("کارتون|انیمیشن|cartoon","animation|پویانمایی")
            add("کودک|kids|کارتون","کودکان")
            add("موسیقی|موزیک|music","ahang")
            add("استقلال|esteghlal|esteqlal")
            add("پرسپولیس|persepolis|perspolis")
            add("والیبال|volleyball")
            add("بسکتبال|basketball|nba","انبیای")
            add("تنیس|tennis")
            add("فرمول یک|فرمول ۱|فرمول 1|formula 1|formula one|f1","افیک")
            add("بوکس|boxing")
            add("رزمی|mma|ufc|kickboxing")
            add("رئال مادرید|real madrid","رئال|realmadrid")
            add("بارسلونا|barcelona","بارسا|barca")
            add("لیگ قهرمانان|champions league","ucl")
            add("لیگ برتر انگلیس|premier league","epl|پریمیرلیگ")
            add("لالیگا|la liga|laliga")
            add("لیورپول|liverpool")
            add("منچستر سیتی|manchester city|man city")
            add("منچستر یونایتد|manchester united|man utd")
            add("آرسنال|arsenal")
            add("بایرن مونیخ|bayern munich|bayern münchen")
            add("دوبله|دوبلۀ|dubbed","doble|dobleh")
        }
        fun parse(text: String): ProgrammeQuery {
            val words = QueryParser.separators.split(text.take(96))
                .map(SearchKey::normalize).filter(String::isNotEmpty)
            val language = words.firstNotNullOfOrNull(QueryParser.languages::get)
            val category = words.firstNotNullOfOrNull(QueryParser.categories::get)
            val liveOnly = words.any { it in live }
            val period=words.firstNotNullOfOrNull(times::get)
            val keywords = words.filterNot { it in times || it in live || it == "پخش" || it in QueryParser.languages }
            val content = buildList {
                var index = 0
                while (index < keywords.size) {
                    val count = (minOf(3,keywords.size-index) downTo 1).firstOrNull { length ->
                        keywords.subList(index,index+length).joinToString("") in topics
                    } ?: 1
                    val term = keywords.subList(index,index+count).joinToString("")
                    add(topics[term] ?: listOf(term))
                    index += count
                }
            }.distinct()
            val seeds = content.firstOrNull().orEmpty().let { values ->
                val single = values.singleOrNull()
                if (single?.startsWith('ا') == true) values + ("آ"+single.drop(1)) else values
            }
            val groups = content.map { alternatives ->
                val extra = if (!liveOnly) emptyList() else when (alternatives.first()) {
                    "ورزش" -> listOf("فوتبال","والیبال","بسکتبال","کشتی آزاد","تنیس","فوتسال","football","soccer","tennis","volleyball","basketball",
                        "فرمول یک","فرمول ۱","formula 1","formula one","grand prix","بوکس","boxing","kickboxing",
                        "ufc","nba","لیگ برتر","لیگ قهرمانان","champions league","premier league","لالیگا","la liga")
                    "فیلم" -> listOf("سینمایی","سریال","series","cinema")
                    else -> emptyList()
                }
                (alternatives + extra).map(SearchKey::normalize)
            }
            return ProgrammeQuery(liveOnly, period, language, category, seeds, groups)
        }
    }
}
