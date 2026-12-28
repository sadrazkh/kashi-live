package ir.kashi.live

/** Editorial routes use channel IDs, never titles guessed from live content. */
internal object ChannelGroups {
    private val football = setOf(
        "IRIB3.ir","VarzeshTV.ir","CBCSport.az","ASpor.tr","TRTSpor.tr",
        "FIFAPlus.uk","FIFAPlusWomen.uk","RealMadridTV.es","RealMadridTVEnglish.es",
        "InterTV.it","LazioStyleChannel.it","SportitaliaSolocalcio.it","TUDN.us"
    )
    val sportLabels = linkedMapOf("sports" to "همهٔ ورزشی‌ها", "football" to "فوتبال",
        "motors" to "موتوری و فرمول یک", "basket" to "بسکتبال", "combat" to "رزمی", "tennis" to "تنیس")
    private val groups = mapOf(
        "motors" to setOf("SpeedSport1.us","F1Channel.ie","FloRacing.us","NHRATV.us","RallyTV.us","SportitaliaMotori.it",
            "ACISportTV.it","RacerNetwork.us","RacerSelect.us","RACERInternational.pl","TVSTurbo.us"),
        "basket" to setOf("NBATV.us","NBAAntenaPlay.ro"),
        "combat" to setOf("PersianaFight.fr","FightBox.nl","FightNetwork.ca","GloryKickboxing.us",
            "MMATVcom.ru","PFLMMA.us","SwerveCombat.us","TVSBoxing.us"),
        "tennis" to setOf("SuperTennis.it","TennisChannel.us","TennisChannel2.us"),
        "persiana" to setOf(
            "PersianaChina.fr","PersianaCinema.fr","PersianaComedy.fr","PersianaDocs.fr",
            "PersianaFamily.fr","PersianaFight.fr","PersianaFolk.fr","PersianaIranian.fr",
            "PersianaJunior.fr","PersianaKorea.fr","PersianaLatino.fr","PersianaMedical.fr",
            "PersianaNostalgia.fr","PersianaPlus.fr","PersianaPodcast.fr","PersianaReality.fr",
            "PersianaSeries.fr","PersianaSetMix.fr","PersianaTeen.fr","PersianaTravel.fr",
            "PersianaTurkiye.fr","PersianaVibe.fr","PersianaVoyage.fr"
        ),
        "gem" to setOf(
            "GEMBollywood.tr","GEMClassic.tr","GEMComedy.tr","GEMEntertainment.tr",
            "GEMFilm.tr","GEMFit.tr","GEMFood.tr","GEMFood2.tr",
            "GEMJunior.tr","GEMKids.tr","GEMLife.tr","GEMNature.tr",
            "GEMPixel.tr"
        ),
        "football" to football,
        "iran_movies" to setOf("iFilmPersian.ir","NamayeshTV.ir","PersianaIranian.fr","AfraFilm.ir","CafeFilm.ir","IranFilmTV.ir","KhaneHonarmandan.live"),
        "iran_series" to setOf("Tamasha.ir","iFilmPersian.ir","PersianaIranian.fr","AfraSeries.ir","AVASeries.ir","PersianaSeries.fr"),
        "documentary" to setOf("IRIBMostanad.ir"),
        "aze" to setOf("SahandTV.ir","SabalanTV.ir","EshraghNetwork.ir")
    )
    fun ids(scope:String): Set<String> = groups[scope].orEmpty()
    fun matches(scope:String,c:Channel): Boolean = scope.isEmpty() || c.id in ids(scope) ||
        scope in c.langs.split(',') || scope in c.cats.split(',')
}
