package ir.kashi.live

/** Editorial routes use channel IDs, never titles guessed from live content. */
internal object ChannelGroups {
    private val football = setOf(
        "GoalTV.us","IRIB3.ir","VarzeshTV.ir","CBCSport.az","ASpor.tr","TRTSpor.tr",
        "FIFAPlus.uk","FIFAPlusWomen.uk","RealMadridTV.es","RealMadridTVEnglish.es",
        "InterTV.it","LazioStyleChannel.it","SportitaliaSolocalcio.it","TUDN.us"
    )
    val sportLabels get() = linkedMapOf("sports" to liveText("همهٔ ورزشی‌ها", "All sports"), "football" to liveText("فوتبال", "Football"),
        "motors" to liveText("موتوری و فرمول یک", "Motorsport & F1"), "basket" to liveText("بسکتبال", "Basketball"), "combat" to liveText("رزمی", "Combat"), "tennis" to liveText("تنیس", "Tennis"))
    val moreSports get() = linkedMapOf("racing" to liveText("اسب‌دوانی", "Horse racing"), "golf" to liveText("گلف", "Golf"), "hockey" to liveText("هاکی", "Hockey"),
        "cricket" to liveText("کریکت", "Cricket"), "sportsnews" to liveText("خبر ورزشی", "Sports news"),"adventure" to liveText("ماجراجویی", "Adventure"))
    val cartoons get() = linkedMapOf("kids" to liveText("کودک", "Kids"), "animation" to liveText("انیمیشن", "Animation"), "little" to liveText("خردسال", "Preschool"),
        "fakids" to liveText("کودک فارسی", "Persian kids"), "toons" to liveText("کارتون", "Cartoons"))
    val docs get() = linkedMapOf("documentary" to liveText("همهٔ مستندها", "All documentaries"),"wild" to liveText("حیات وحش", "Wildlife"),"history" to liveText("تاریخ", "History"),
        "travel" to liveText("سفر", "Travel"), "science" to liveText("علم و اکتشاف", "Science & discovery"))
    val availability get() = linkedMapOf(
        "guide24" to liveText("دارای جدول در ۲۴ ساعت آینده", "Guide in the next 24 hours"),
        "sampled" to liveText("آزمایش ضبط موفق در ۲۴ ساعت گذشته", "Recording sample passed in the last 24 hours")
    )
    val sourceFilters get() = linkedMapOf(
        "multiple" to liveText("چند منبع هم‌زبان", "Multiple sources in the same language"),
        "played" to liveText("پخش موفق در ۲۴ ساعت گذشته","Played successfully in the last 24 hours")
    )
    fun label(key:String) = sourceFilters[key] ?: availability[key] ?: sportLabels[key] ?: moreSports[key] ?: cartoons[key] ?: docs[key]
    private val groups = mapOf(
        "racing" to setOf("SkyRacing1.au","SkyRacing2.au","TJKTV.tr","TJKTV2.tr","ATGLive.se"),
        "golf" to setOf("GolfPass.us","GolfChannel.us","GolfChannel.cz","PGATour.us","30AGolfKingdom.us"),
        "hockey" to setOf("NHLNetwork.us","NHLAntenaPlay.ro","FloHockey.us"),
        "cricket" to setOf("CricketGold.au","Willow.us","WillowSports.us"),
        "sportsnews" to setOf("YahooSportsNetwork.us","LeaderboardSportsNews.au","CBSSportsHQ.us","FoxSportsNews.au","ASpor.tr","NBCSportsNOW.us"),
        "adventure" to setOf("XGamesTV.us","XtremSports.us","SurfingPlus.us","AdrenalinePlus.us","SportFishingTV.us","RedBullTV.at","FUELTV.pt","WorldofFreesports.de","RallyTV.us","FastFunBox.nl"),
        "little" to setOf("Pocoyo.uk","KiddoPlus.us","BabyFirst.us","BabyTV.uk","BabySharkTV.us","MoonbugKids.uk","CBeebies.uk","DisneyJr.tr","Caillou.fr"),
        "fakids" to setOf("GEMKids.tr","GEMJunior.tr","PersianaJunior.fr","HodHodFarsiTV.ir","PooyaTV.ir","IRIBOmid.ir"),
        "toons" to setOf("BarbieAndFriends.us","CartoonClassics.us","CartoonCartoons.us","CartoonNetwork.us","KartoonChannel.us","MeTVToons.us",
            "MrBeanAnimated.uk","ToonTime.us","Tooncast.us","CartoonitoLatinAmerica.us","LegoChannel.us"),
        "wild" to setOf("FREEVibesNature.us","EvolutionEarth.uk","NatureTimeFinland.fi","WildPlanet.uk","BraveWilderness.us","CuriosityAnimales.us","WildNature.us","GEMNature.tr","WildEarth.za","BBCEarth.uk","LoveNature.ca","INWILD.nl","NatureTime.ca",
            "AnimalPlanetLatinAmerica.us","TerraMaterWILD.de","EPlanetTV.ir"),
        "history" to setOf("HistoryHunters.uk","HistoryWarfareNow.us","HistoryModernMarvels.us","TrueHistoryChannel.us","HistoryHit.uk","AutenticHistory.de","History.br","History.mx","History2LatinAmerica.us","HistoireTV.fr"),
        "travel" to setOf("TravelEscapes.us","TravelTV4K.us","PersianaTravel.fr","PersianaVoyage.fr","ChinaTravel.cn","AdventureEarth.de","TheExplorers.ru"),
        "science" to setOf("SpaceSeries.us","CuriosityExplora.us","PBSScience.au","CuriosityNOW.de","Nauka.ru","MagellanTVNow.us","AsharqDiscovery.sa","Getfactual.us"),
        "motors" to setOf("CuriosityMotores.us","SpeedSport1.us","F1Channel.ie","FloRacing.us","NHRATV.us","RallyTV.us","SportitaliaMotori.it",
            "ACISportTV.it","RacerNetwork.us","RacerSelect.us","RACERInternational.pl","TVSTurbo.us"),
        "basket" to setOf("NBATV.us","NBAAntenaPlay.ro"),
        "combat" to setOf("FightTV.us","ChannelFight.us","TNAWrestling.us","WWESuperstarCentral.us","UFC.us","PersianaFight.fr","FightBox.nl","FightNetwork.ca","GloryKickboxing.us",
            "MMATVcom.ru","PFLMMA.us","SwerveCombat.us","TVSBoxing.us"),
        "tennis" to setOf("TennisChannelGermany.de","TennisPlus.uk","SuperTennis.it","TennisChannel.us","TennisChannel2.us"),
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
