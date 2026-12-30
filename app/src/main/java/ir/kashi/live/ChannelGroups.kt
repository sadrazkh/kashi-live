package ir.kashi.live

/** Editorial routes use channel IDs, never titles guessed from live content. */
internal object ChannelGroups {
    private val football = setOf(
        "PersianaSports.fr","PersianaSports2.fr","PersianaSports3.fr","PersianaSports4.fr",
        "FutbolNetwork.mx","GoalTV.us","IRIB3.ir","VarzeshTV.ir","CBCSport.az","ASpor.tr","TRTSpor.tr","HTSporTV.tr","TV85.tr",
        "FIFAPlus.uk","FIFAPlusWomen.uk","RealMadridTV.es","RealMadridTVEnglish.es",
        "InterTV.it","Inter247.it","BetisTV.es","LazioStyleChannel.it","SportitaliaSolocalcio.it","TUDN.us"
    )
    val sportLabels get() = linkedMapOf("sports" to liveText("همهٔ ورزشی‌ها", "All sports"), "football" to liveText("فوتبال", "Football"),
        "motors" to liveText("موتوری و فرمول یک", "Motorsport & F1"), "basket" to liveText("بسکتبال", "Basketball"), "combat" to liveText("رزمی", "Combat"), "tennis" to liveText("تنیس", "Tennis"))
    val moreSports get() = linkedMapOf("racing" to liveText("اسب‌دوانی", "Horse racing"), "golf" to liveText("گلف", "Golf"), "hockey" to liveText("هاکی", "Hockey"),
        "cricket" to liveText("کریکت", "Cricket"), "sportsnews" to liveText("خبر ورزشی", "Sports news"),"adventure" to liveText("ماجراجویی", "Adventure"))
    val specialties get() = linkedMapOf("clubs" to liveText("باشگاه‌ها", "Football clubs"), "volleyball" to liveText("والیبال", "Volleyball"),
        "baseball" to liveText("بیسبال", "Baseball"), "wrestling" to liveText("کشتی کج", "Pro wrestling"),
        "esports" to liveText("ورزش الکترونیک", "Esports"), "rugby" to liveText("راگبی", "Rugby"))

    val regions get() = linkedMapOf("iranball" to liveText("فوتبال ایران","Iranian football"),
        "euroball" to liveText("فوتبال اروپا","European football"), "trsport" to liveText("ورزش ترکیه","Turkish sports"),
        "arsport" to liveText("ورزش عربی","Arabic sports"), "billiards" to liveText("بیلیارد","Billiards"),
        "olympic" to liveText("المپیک","Olympic sports"))

    // Only a whole query selects a collection. Keep station names such as "Tennis Channel" searchable.
    fun sportSearch(key: String): String? = when (key) {
        "فوتبال","soccer","football","futbal","footbal" -> "football"
        "باشگاهها","باشگاههایفوتبال","footballclubs" -> "clubs"
        "فوتبالایران","فوتبالایرانی","iranianfootball" -> "iranball"
        "فوتبالاروپا","europeanfootball" -> "euroball"
        "بیلیارد","اسنوکر","billiards","snooker" -> "billiards"
        "المپیک","ورزشهایالمپیکی","olympic","olympicsports" -> "olympic"
        "موتورسواری","motorcycling","motogp" -> "motorbike"
        "فرمولیک","فرمول1","formula1","formulaone" -> "formula"
        "والیبال","volleyball" -> "volleyball"
        "بسکتبال","basketball" -> "basket"
        "بیسبال","baseball" -> "baseball"
        "کشتیکج","prowrestling","wrestling" -> "wrestling"
        "ورزشالکترونیک","ورزشهایالکترونیک","esports" -> "esports"
        "راگبی","rugby" -> "rugby"
        "ورزشهایموتوری","موتوری","موتوراسپرت","motorsport","motorsports" -> "motors"
        "رزمی","combatsports" -> "combat"
        "تنیس","tennis" -> "tennis"
        "هاکی","hockey" -> "hockey"
        "گلف","golf" -> "golf"
        "کریکت","cricket" -> "cricket"
        "خبرورزشی","اخبارورزشی","sportsnews" -> "sportsnews"
        else -> null
    }
    val cartoons get() = linkedMapOf("kids" to liveText("کودک", "Kids"), "animation" to liveText("انیمیشن", "Animation"), "little" to liveText("خردسال", "Preschool"),
        "fakids" to liveText("کودک فارسی", "Persian kids"), "toons" to liveText("کارتون", "Cartoons"))
    val docs get() = linkedMapOf("documentary" to liveText("همهٔ مستندها", "All documentaries"),"wild" to liveText("حیات وحش", "Wildlife"),"history" to liveText("تاریخ", "History"),
        "travel" to liveText("سفر", "Travel"), "science" to liveText("علم و اکتشاف", "Science & discovery"),
        "nature" to liveText("طبیعت", "Nature"), "technology" to liveText("فناوری", "Technology"))
    val availability get() = linkedMapOf(
        "guide24" to liveText("دارای جدول در ۲۴ ساعت آینده", "Guide in the next 24 hours"),
        "sampled" to liveText("آزمایش ضبط موفق در ۲۴ ساعت گذشته", "Recording sample passed in the last 24 hours"),
        "persianFamily" to liveText("فارسی، دری و تاجیکی","Persian, Dari & Tajik")
    )
    val sourceFilters get() = linkedMapOf(
        "multiple" to liveText("چند منبع هم‌زبان", "Multiple sources in the same language"),
        "arrivals" to liveText("شبکه‌های جدید", "New channels"),
        "played" to liveText("پخش موفق در ۲۴ ساعت گذشته","Played successfully in the last 24 hours")
    )
    fun label(key:String) = sourceFilters[key] ?: availability[key] ?: sportLabels[key] ?: moreSports[key] ?: specialties[key] ?: regions[key] ?: cartoons[key] ?: docs[key]
    private val groups = mapOf(
        "iranball" to setOf("IRIB3.ir","VarzeshTV.ir"),
        "euroball" to setOf("RealMadridTV.es","RealMadridTVEnglish.es","InterTV.it","Inter247.it","BetisTV.es","LazioStyleChannel.it","SportitaliaSolocalcio.it"),
        "trsport" to setOf("ASpor.tr","HTSporTV.tr","TAYTV.tr","TJKTV.tr","TJKTV2.tr","TRTSpor.tr","TV85.tr"),
        "arsport" to setOf("AlIraqiaSport.iq","BahrainSports1.bh","BahrainSports2.bh","JordanSport.jo",
            "KSASports1.sa","KSASports2.sa","KSASports3.sa","KSASports4.sa","KTVSport.kw","KTVSportPlus.kw",
            "OmanSportsTV.om","Prime.sy","SharjahSports.ae"),
        "billiards" to setOf("BilliardTV.us","BilliardsPlus.us"),
        "olympic" to setOf("OlympicChannel.es","TeamUSATV.us"),
        "formula" to setOf("F1Channel.ie"),
        "motorbike" to setOf("MotoGPChannel.uk"),
        "clubs" to setOf("RealMadridTV.es","RealMadridTVEnglish.es","InterTV.it","Inter247.it","LazioStyleChannel.it","BetisTV.es"),
        "volleyball" to setOf("Volleyball.ru"),
        "baseball" to setOf("MLB.us","HomerunTV.us"),
        "wrestling" to setOf("TNAWrestling.us","WWESuperstarCentral.us"),
        "esports" to setOf("EsportsEdge.us","MGGTV.fr","eSportsMaxTV.ve","TeamLiquid.us"),
        "rugby" to setOf("RugbyPassFAST.uk"),
        "racing" to setOf("TAYTV.tr","SkyRacing1.au","SkyRacing2.au","TJKTV.tr","TJKTV2.tr","ATGLive.se"),
        "golf" to setOf("GolfPass.us","GolfChannel.us","GolfChannel.cz","PGATour.us","30AGolfKingdom.us"),
        "hockey" to setOf("NHLNetwork.us","NHLAntenaPlay.ro","FloHockey.us"),
        "cricket" to setOf("ASports.pk","PTVSports.pk","TenSportsPakistan.pk","CricketGold.au","Willow.us","WillowSports.us"),
        "sportsnews" to setOf("HTSporTV.tr","FoxSportsFAST.us","JimRomeShow.us",
            "YahooSportsNetwork.us","LeaderboardSportsNews.au","CBSSportsHQ.us","FoxSportsNews.au","ASpor.tr","NBCSportsNOW.us"),
        "adventure" to setOf("AbsintheTV.us","AmericasBoatingChannel.us","XtremeOutdoorHistory.us","HuntFishTV.us","GameFishTV.us","MeatEater.us",
            "XGamesTV.us","XtremSports.us","SurfingPlus.us","AdrenalinePlus.us","SportFishingTV.us","RedBullTV.at","FUELTV.pt","WorldofFreesports.de","RallyTV.us","FastFunBox.nl"),
        "little" to setOf("HoorayKids.in","HoorayRhymes.in","SensicalKidsTV.us","LooLooKids.uk","AllBabiesChannel.us","BabyEinstein.us","Blippi.us","MattelJr.us","SensicalJr.us",
            "Pocoyo.uk","KiddoPlus.us","BabyFirst.us","BabyTV.uk","BabySharkTV.us","MoonbugKids.uk","CBeebies.uk","DisneyJr.tr","Caillou.fr"),
        "fakids" to setOf("GEMKids.tr","GEMJunior.tr","PersianaJunior.fr","HodHodFarsiTV.ir","PooyaTV.ir","IRIBOmid.ir"),
        "toons" to setOf("TransformersTV.us","OneKids.iq","XtremaCartoons.ar","PowerkidsKartoon.in","KiddoMatix.in","Pokemon.uk","DennisandGnasher.uk","RabbidsInvasion.uk","SonicTheHedgehog.uk","StrawberryShortcake.uk","Slugterra.us","HotWheelsAction.us",
            "BarbieAndFriends.us","CartoonClassics.us","CartoonCartoons.us","CartoonNetwork.us","KartoonChannel.us","MeTVToons.us",
            "MrBeanAnimated.uk","ToonTime.us","Tooncast.us","CartoonitoLatinAmerica.us","LegoChannel.us"),
        "nature" to setOf("OceanVibes.us","BetterLifeNatureChannel.us","GEMNature.tr","PBSNature.us","NatureTime.ca",
            "NatureTimeFinland.fi","NatureMoments.us","WildNature.us","LoveNature.ca","LoveNatureenEspanol.us","FREEVibesNature.us"),
        "technology" to setOf("TechStorm.sg","MarkRoberTV.us","SpaceScienceNow.us","SpaceSeries.us"),
        "wild" to setOf("WildFlixHindi.in","EarthTouch.uk","JackHanna.uk","RiverMonsters.uk","NatureMoments.us",
            "FREEVibesNature.us","EvolutionEarth.uk","NatureTimeFinland.fi","WildPlanet.uk","BraveWilderness.us","CuriosityAnimales.us","WildNature.us","GEMNature.tr","WildEarth.za","BBCEarth.uk","LoveNature.ca","INWILD.nl","NatureTime.ca",
            "AnimalPlanetLatinAmerica.us","TerraMaterWILD.de","EPlanetTV.ir"),
        "history" to setOf("Heritage+.us","BiographyTheIcons.us","PBSHistory.au","WorldWarTV.uk","MilitaryHeroes.us","PBSGenealogy.us",
            "HistoryHunters.uk","HistoryWarfareNow.us","HistoryModernMarvels.us","TrueHistoryChannel.us","HistoryHit.uk","AutenticHistory.de","History.br","History.mx","History2LatinAmerica.us","HistoireTV.fr"),
        "travel" to setOf("MexicoTravelChannel.mx","VoyagesPlus.us","HeritageTourism.us",
            "TravelEscapes.us","TravelTV4K.us","PersianaTravel.fr","PersianaVoyage.fr","ChinaTravel.cn","AdventureEarth.de","TheExplorers.ru"),
        "science" to setOf("CosmicFrontiers.uk","MaydayAirDisaster.uk","MarkRoberTV.us",
            "SpaceSeries.us","CuriosityExplora.us","PBSScience.au","CuriosityNOW.de","Nauka.ru","MagellanTVNow.us","AsharqDiscovery.sa","Getfactual.us"),
        "motors" to setOf("MotoriTV.it","MTRSPT1.us","MotoGPChannel.uk","NASCARChannel.us","AutoMotion.us","NitroTV.us","DriveSpeed.us",
            "CuriosityMotores.us","SpeedSport1.us","F1Channel.ie","FloRacing.us","NHRATV.us","RallyTV.us","SportitaliaMotori.it",
            "ACISportTV.it","RacerNetwork.us","RacerSelect.us","RACERInternational.pl","TVSTurbo.us"),
        "basket" to setOf("HoopTV.us",
            "NBATV.us","NBAAntenaPlay.ro"),
        "combat" to setOf("Fite.us","GrapplingNetwork.us",
            "FightTV.us","ChannelFight.us","TNAWrestling.us","WWESuperstarCentral.us","UFC.us","PersianaFight.fr","FightBox.nl","FightNetwork.ca","GloryKickboxing.us",
            "MMATVcom.ru","PFLMMA.us","SwerveCombat.us","TVSBoxing.us"),
        "tennis" to setOf("TennisChannelGermany.de","TennisPlus.uk","SuperTennis.it","TennisChannel.us","TennisChannel2.us"),
        "persiana" to setOf(
            "PersianaSports.fr","PersianaSports2.fr","PersianaSports3.fr","PersianaSports4.fr",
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
            "GEMPixel.tr","GEMTV.tr","GEMDrama.tr","GEMRiver.tr","GEMRubix.tr","GEMSeries.tr"
        ),
        "football" to football,
        "iran_movies" to setOf("iFilmPersian.ir","NamayeshTV.ir","PersianaIranian.fr","AfraFilm.ir","CafeFilm.ir","IranFilmTV.ir","KhaneHonarmandan.live"),
        "iran_series" to setOf("Tamasha.ir","iFilmPersian.ir","PersianaIranian.fr","AfraSeries.ir","AVASeries.ir","PersianaSeries.fr"),
        "documentary" to setOf("IRIBMostanad.ir"),
        "aze" to setOf("SahandTV.ir","SabalanTV.ir","EshraghNetwork.ir")
    )
    fun ids(scope:String): Set<String> = groups[scope].orEmpty()
    fun matches(scope:String,c:Channel): Boolean = scope.isEmpty() || c.id in ids(scope) ||
        (scope=="persianFamily" && c.langs.split(',').any { it=="fas" || it=="prd" || it=="tgk" }) ||
        scope in c.langs.split(',') || scope in c.cats.split(',')
}
