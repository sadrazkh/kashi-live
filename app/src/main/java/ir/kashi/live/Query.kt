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
        val words = separators.split(input).map(SearchKey::normalize).filter { it.isNotEmpty() }
        val language = words.firstNotNullOfOrNull(languages::get)
        val category = words.firstNotNullOfOrNull(categories::get)
        val rest = words.filterNot { word ->
            (language != null && languages[word] == language) ||
                (category != null && categories[word] == category)
        }.joinToString("")
        // "France 24" and "Iran International" are names, even when a language is appended.
        val country = countries[rest]
        val includeName = country != null && category == null && language == null
        return Query(if (country == null) rest else "", country, language, category,
            if (includeName) rest else null)
    }

    companion object {
        private val separators = Regex("[\\s،,;/]+")
        private fun aliases(vararg entries: Pair<String, String>): Map<String, String> = buildMap {
            for ((code, names) in entries) {
                names.split('|').forEach { put(SearchKey.normalize(it), code) }
            }
        }

        val languages = aliases(
            "fas" to "فارسی|persian|farsi", "eng" to "انگلیسی|english", "ara" to "عربی|arabic",
            "tur" to "ترکی|turkish", "fra" to "فرانسوی|french", "deu" to "آلمانی|german",
            "rus" to "روسی|russian", "spa" to "اسپانیایی|spanish", "ita" to "ایتالیایی|italian",
            "kur" to "کردی|kurdish", "urd" to "اردو|urdu", "hin" to "هندی|hindi",
            "aze" to "آذری|آذربایجانی|azeri", "zho" to "چینی|chinese", "por" to "پرتغالی|portuguese"
        )
        private val categories = aliases(
            "news" to "خبر|خبری|اخبار|news", "sports" to "ورزش|ورزشی|sport|sports",
            "music" to "موسیقی|موزیک|music", "movies" to "فیلم|سینمایی|movie|movies|film|cinema",
            "series" to "سریال|series", "kids" to "کودک|کودکان|kids",
            "documentary" to "مستند|documentary", "entertainment" to "سرگرمی|entertainment",
            "education" to "آموزشی|education", "general" to "عمومی|general",
            "animation" to "انیمیشن|کارتون|animation", "culture" to "فرهنگی|culture",
            "comedy" to "کمدی|طنز|comedy", "religious" to "مذهبی|religious"
        )
    }
}
