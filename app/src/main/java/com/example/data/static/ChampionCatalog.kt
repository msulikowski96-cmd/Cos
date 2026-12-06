package com.example.data.static

import com.example.model.ChampStats
import com.example.model.Champion
import com.example.model.DmgType
import com.example.model.LeagueDef
import com.example.model.RawChampion
import com.example.model.Role

object ChampionCatalog {
    @Volatile
    var ddVersion: String = "16.21.1"

    fun ddBase(): String = "https://ddragon.leagueoflegends.com/cdn/$ddVersion/img"
    fun fallbackProfileIcon(): String = "${ddBase()}/profileicon/29.png"
    fun champIconUrl(championIdOrName: String): String {
        val clean = normalizeChampionId(championIdOrName)
        return "${ddBase()}/champion/$clean.png"
    }
    fun itemIconUrl(itemId: Int): String = "${ddBase()}/item/$itemId.png"
    fun profileIconUrl(iconId: Int): String = "${ddBase()}/profileicon/$iconId.png"

    private val SPELL_IMG = mapOf(
        1 to "SummonerBoost",
        3 to "SummonerExhaust",
        4 to "SummonerFlash",
        6 to "SummonerHaste",
        7 to "SummonerHeal",
        11 to "SummonerSmite",
        12 to "SummonerTeleport",
        13 to "SummonerMana",
        14 to "SummonerDot",
        21 to "SummonerBarrier",
        32 to "SummonerSnowball",
        55 to "SummonerPoroRecall",
        39 to "SummonerSnowURFSnowball_Mark",
        2 to "SummonerOldRecall"
    )

    fun spellIconUrl(spellId: Int): String? =
        SPELL_IMG[spellId]?.let { "${ddBase()}/spell/$it.png" }

    private val RUNE_STYLE_ICON = mapOf(
        8000 to "7201_Precision",
        8100 to "7200_Domination",
        8200 to "7202_Sorcery",
        8300 to "7203_Whimsy",
        8400 to "7204_Resolve"
    )

    fun runeStyleIconUrl(styleId: Int): String? =
        RUNE_STYLE_ICON[styleId]?.let { "https://ddragon.leagueoflegends.com/cdn/img/perk-images/Styles/$it.png" }

    fun tierLabel(tier: String): String = when (tier.uppercase()) {
        "CHALLENGER" -> "Challenger"
        "GRANDMASTER" -> "Grandmaster"
        "MASTER" -> "Master"
        "DIAMOND" -> "Diament"
        "EMERALD" -> "Szmaragd"
        "PLATINUM" -> "Platyna"
        "GOLD" -> "Złoto"
        "SILVER" -> "Srebro"
        "BRONZE" -> "Brąz"
        "IRON" -> "Żelazo"
        else -> "Bez rangi"
    }

    fun tierColorHex(tier: String): Long = when (tier.uppercase()) {
        "CHALLENGER" -> 0xFFD2AD62
        "GRANDMASTER" -> 0xFFE84057
        "MASTER" -> 0xFF9D5FDB
        "DIAMOND" -> 0xFF576BCE
        "EMERALD" -> 0xFF2AD8A4
        "PLATINUM" -> 0xFF22A6B3
        "GOLD" -> 0xFFC8AA6E
        "SILVER" -> 0xFFA0A8BC
        "BRONZE" -> 0xFF8D6845
        "IRON" -> 0xFF6B6B6B
        else -> 0xFF8D97AA
    }

    val LEAGUES: List<LeagueDef> = listOf(
        LeagueDef("lec", "LEC", "LoL EMEA Championship", "EMEA"),
        LeagueDef("lck", "LCK", "LoL Champions Korea", "Korea"),
        LeagueDef("lpl", "LPL", "Tencent LoL Pro League", "Chiny"),
        LeagueDef("lcs", "LCS", "League of Legends Championship Series", "Ameryka Płn."),
        LeagueDef("lcp", "LCP", "League of Legends Championship Pacific", "Azja i Pacyfik"),
        LeagueDef("cblol", "CBLOL", "Circuit Brazilian League of Legends", "Brazylia"),
        LeagueDef("worlds", "Worlds", "World Championship", "Międzynarodowe"),
        LeagueDef("msi", "MSI", "Mid-Season Invitational", "Międzynarodowe"),
        LeagueDef("rl", "Rift Legends", "Rift Legends", "Polska i region"),
        LeagueDef("emea-masters", "EMEA Masters", "EMEA Masters", "EMEA"),
        LeagueDef("prime", "Prime League", "Prime League 1st Division", "DACH"),
        LeagueDef("lfl", "LFL", "La Ligue Française", "Francja"),
        LeagueDef("superliga", "Superliga", "Liga Española de League of Legends", "Hiszpania"),
        LeagueDef("nlc", "NLC", "Northern League of Legends Championship", "Północna Europa"),
        LeagueDef("hitpoint", "Hitpoint Masters", "Hitpoint Masters", "Czechy i Słowacja"),
        LeagueDef("tcl", "TCL", "Turkish Championship League", "Turcja")
    )

    private val RAW_CHAMPIONS: List<RawChampion> = listOf(
        RawChampion("Aatrox", 266, "Aatrox", listOf("Fighter"), 175, 3, 8),
        RawChampion("Ahri", 103, "Ahri", listOf("Mage", "Assassin"), 550, 8, 3),
        RawChampion("Akali", 84, "Akali", listOf("Assassin"), 125, 8, 5),
        RawChampion("Akshan", 166, "Akshan", listOf("Marksman", "Assassin"), 500, 0, 0),
        RawChampion("Alistar", 12, "Alistar", listOf("Tank", "Support"), 125, 5, 6),
        RawChampion("Ambessa", 799, "Ambessa", listOf("Fighter", "Assassin"), 125, 0, 9),
        RawChampion("Amumu", 32, "Amumu", listOf("Tank", "Support"), 125, 8, 2),
        RawChampion("Anivia", 34, "Anivia", listOf("Mage"), 600, 10, 1),
        RawChampion("Annie", 1, "Annie", listOf("Mage", "Support"), 625, 10, 2),
        RawChampion("Aphelios", 523, "Aphelios", listOf("Marksman"), 550, 1, 6),
        RawChampion("Ashe", 22, "Ashe", listOf("Marksman", "Support"), 600, 2, 7),
        RawChampion("AurelionSol", 136, "Aurelion Sol", listOf("Mage"), 550, 8, 2),
        RawChampion("Aurora", 893, "Aurora", listOf("Mage", "Assassin"), 550, 8, 3),
        RawChampion("Azir", 268, "Azir", listOf("Mage", "Marksman"), 525, 8, 6),
        RawChampion("Bard", 432, "Bard", listOf("Support", "Mage"), 500, 5, 4),
        RawChampion("Belveth", 200, "Bel'Veth", listOf("Fighter"), 150, 7, 4),
        RawChampion("Blitzcrank", 53, "Blitzcrank", listOf("Tank", "Support"), 125, 5, 4),
        RawChampion("Brand", 63, "Brand", listOf("Mage", "Support"), 550, 9, 2),
        RawChampion("Braum", 201, "Braum", listOf("Tank", "Support"), 125, 4, 3),
        RawChampion("Briar", 233, "Briar", listOf("Fighter", "Assassin"), 125, 3, 9),
        RawChampion("Caitlyn", 51, "Caitlyn", listOf("Marksman"), 650, 2, 8),
        RawChampion("Camille", 164, "Camille", listOf("Fighter", "Assassin"), 125, 3, 8),
        RawChampion("Cassiopeia", 69, "Cassiopeia", listOf("Mage"), 550, 9, 2),
        RawChampion("Chogath", 31, "Cho'Gath", listOf("Tank", "Mage"), 125, 7, 3),
        RawChampion("Corki", 42, "Corki", listOf("Marksman", "Mage"), 550, 6, 8),
        RawChampion("Darius", 122, "Darius", listOf("Fighter", "Tank"), 175, 1, 9),
        RawChampion("Diana", 131, "Diana", listOf("Fighter", "Assassin"), 150, 8, 7),
        RawChampion("DrMundo", 36, "Dr Mundo", listOf("Tank", "Fighter"), 125, 6, 5),
        RawChampion("Draven", 119, "Draven", listOf("Marksman"), 550, 1, 9),
        RawChampion("Ekko", 245, "Ekko", listOf("Assassin", "Mage"), 125, 7, 5),
        RawChampion("Elise", 60, "Elise", listOf("Assassin", "Mage"), 550, 7, 6),
        RawChampion("Evelynn", 28, "Evelynn", listOf("Assassin", "Mage"), 125, 7, 4),
        RawChampion("Ezreal", 81, "Ezreal", listOf("Marksman", "Mage"), 550, 6, 7),
        RawChampion("Fiddlesticks", 9, "Fiddlesticks", listOf("Mage", "Support"), 480, 9, 2),
        RawChampion("Fiora", 114, "Fiora", listOf("Fighter", "Assassin"), 150, 2, 10),
        RawChampion("Fizz", 105, "Fizz", listOf("Assassin", "Fighter"), 175, 7, 6),
        RawChampion("Galio", 3, "Galio", listOf("Tank", "Mage"), 150, 6, 1),
        RawChampion("Gangplank", 41, "Gangplank", listOf("Fighter"), 125, 4, 7),
        RawChampion("Garen", 86, "Garen", listOf("Fighter", "Tank"), 175, 1, 7),
        RawChampion("Gnar", 150, "Gnar", listOf("Fighter", "Tank"), 175, 5, 6),
        RawChampion("Gragas", 79, "Gragas", listOf("Fighter", "Mage"), 125, 6, 4),
        RawChampion("Graves", 104, "Graves", listOf("Marksman"), 425, 3, 8),
        RawChampion("Gwen", 887, "Gwen", listOf("Fighter"), 150, 5, 7),
        RawChampion("Hecarim", 120, "Hecarim", listOf("Fighter", "Tank"), 175, 4, 8),
        RawChampion("Heimerdinger", 74, "Heimerdinger", listOf("Mage", "Support"), 550, 8, 2),
        RawChampion("Hwei", 910, "Hwei", listOf("Mage", "Support"), 550, 8, 7),
        RawChampion("Illaoi", 420, "Illaoi", listOf("Fighter", "Tank"), 125, 3, 8),
        RawChampion("Irelia", 39, "Irelia", listOf("Fighter", "Assassin"), 200, 5, 7),
        RawChampion("Ivern", 427, "Ivern", listOf("Support", "Mage"), 475, 7, 3),
        RawChampion("Janna", 40, "Janna", listOf("Support", "Mage"), 550, 7, 3),
        RawChampion("JarvanIV", 59, "Jarvan IV", listOf("Fighter", "Tank"), 175, 3, 6),
        RawChampion("Jax", 24, "Jax", listOf("Fighter"), 125, 7, 7),
        RawChampion("Jayce", 126, "Jayce", listOf("Fighter", "Marksman"), 125, 3, 8),
        RawChampion("Jhin", 202, "Jhin", listOf("Marksman", "Mage"), 550, 6, 10),
        RawChampion("Jinx", 222, "Jinx", listOf("Marksman"), 525, 4, 9),
        RawChampion("KSante", 897, "K'Sante", listOf("Tank", "Fighter"), 150, 7, 8),
        RawChampion("Kaisa", 145, "Kai'Sa", listOf("Marksman", "Mage"), 525, 3, 8),
        RawChampion("Kalista", 429, "Kalista", listOf("Marksman"), 525, 4, 8),
        RawChampion("Karma", 43, "Karma", listOf("Mage", "Support"), 525, 8, 1),
        RawChampion("Karthus", 30, "Karthus", listOf("Mage"), 450, 10, 2),
        RawChampion("Kassadin", 38, "Kassadin", listOf("Assassin", "Mage"), 150, 8, 3),
        RawChampion("Katarina", 55, "Katarina", listOf("Assassin", "Mage"), 125, 9, 4),
        RawChampion("Kayle", 10, "Kayle", listOf("Marksman", "Mage"), 175, 7, 6),
        RawChampion("Kayn", 141, "Kayn", listOf("Fighter", "Assassin"), 175, 1, 10),
        RawChampion("Kennen", 85, "Kennen", listOf("Mage"), 550, 7, 6),
        RawChampion("Khazix", 121, "Kha'Zix", listOf("Assassin"), 125, 3, 9),
        RawChampion("Kindred", 203, "Kindred", listOf("Marksman"), 500, 2, 8),
        RawChampion("Kled", 240, "Kled", listOf("Fighter"), 125, 2, 8),
        RawChampion("KogMaw", 96, "Kog'Maw", listOf("Marksman", "Mage"), 500, 5, 8),
        RawChampion("Leblanc", 7, "LeBlanc", listOf("Assassin", "Mage"), 525, 10, 1),
        RawChampion("LeeSin", 64, "Lee Sin", listOf("Fighter", "Assassin"), 125, 3, 8),
        RawChampion("Leona", 89, "Leona", listOf("Tank", "Support"), 125, 3, 4),
        RawChampion("Lillia", 876, "Lillia", listOf("Fighter", "Mage"), 325, 10, 0),
        RawChampion("Lissandra", 127, "Lissandra", listOf("Mage"), 550, 8, 2),
        RawChampion("Locke", 805, "Locke", listOf("Assassin", "Mage"), 125, 2, 6),
        RawChampion("Lucian", 236, "Lucian", listOf("Marksman", "Assassin"), 500, 3, 8),
        RawChampion("Lulu", 117, "Lulu", listOf("Support", "Mage"), 550, 7, 4),
        RawChampion("Lux", 99, "Lux", listOf("Mage", "Support"), 550, 9, 2),
        RawChampion("Malphite", 54, "Malphite", listOf("Tank", "Mage"), 125, 7, 5),
        RawChampion("Malzahar", 90, "Malzahar", listOf("Mage"), 500, 9, 2),
        RawChampion("Maokai", 57, "Maokai", listOf("Tank", "Support"), 125, 6, 3),
        RawChampion("MasterYi", 11, "Master Yi", listOf("Fighter", "Assassin"), 175, 2, 10),
        RawChampion("Mel", 800, "Mel", listOf("Mage", "Support"), 550, 9, 2),
        RawChampion("Milio", 902, "Milio", listOf("Support", "Mage"), 525, 8, 2),
        RawChampion("MissFortune", 21, "Miss Fortune", listOf("Marksman", "Mage"), 550, 5, 8),
        RawChampion("Mordekaiser", 82, "Mordekaiser", listOf("Fighter", "Mage"), 175, 7, 4),
        RawChampion("Morgana", 25, "Morgana", listOf("Support", "Mage"), 450, 8, 1),
        RawChampion("Naafiri", 950, "Naafiri", listOf("Assassin", "Fighter"), 125, 0, 9),
        RawChampion("Nami", 267, "Nami", listOf("Support", "Mage"), 550, 7, 4),
        RawChampion("Nasus", 75, "Nasus", listOf("Fighter", "Tank"), 125, 6, 7),
        RawChampion("Nautilus", 111, "Nautilus", listOf("Tank", "Support"), 175, 6, 4),
        RawChampion("Neeko", 518, "Neeko", listOf("Mage", "Support"), 550, 9, 1),
        RawChampion("Nidalee", 76, "Nidalee", listOf("Assassin", "Mage"), 525, 7, 5),
        RawChampion("Nilah", 895, "Nilah", listOf("Fighter", "Assassin"), 225, 4, 8),
        RawChampion("Nocturne", 56, "Nocturne", listOf("Fighter", "Assassin"), 125, 2, 9),
        RawChampion("Nunu", 20, "Nunu i Willump", listOf("Tank", "Mage"), 125, 7, 4),
        RawChampion("Olaf", 2, "Olaf", listOf("Fighter", "Tank"), 125, 3, 9),
        RawChampion("Orianna", 61, "Orianna", listOf("Mage", "Support"), 525, 9, 4),
        RawChampion("Ornn", 516, "Ornn", listOf("Tank"), 175, 3, 5),
        RawChampion("Pantheon", 80, "Pantheon", listOf("Fighter", "Assassin"), 175, 3, 9),
        RawChampion("Poppy", 78, "Poppy", listOf("Tank", "Fighter"), 125, 2, 6),
        RawChampion("Pyke", 555, "Pyke", listOf("Support", "Assassin"), 150, 1, 9),
        RawChampion("Qiyana", 246, "Qiyana", listOf("Assassin"), 150, 4, 0),
        RawChampion("Quinn", 133, "Quinn", listOf("Marksman", "Assassin"), 525, 2, 9),
        RawChampion("Rakan", 497, "Rakan", listOf("Support"), 300, 8, 2),
        RawChampion("Rammus", 33, "Rammus", listOf("Tank"), 125, 5, 4),
        RawChampion("RekSai", 421, "Rek'Sai", listOf("Fighter", "Tank"), 175, 2, 8),
        RawChampion("Rell", 526, "Rell", listOf("Tank", "Support"), 175, 0, 0),
        RawChampion("Renata", 888, "Renata Glasc", listOf("Support", "Mage"), 550, 9, 2),
        RawChampion("Renekton", 58, "Renekton", listOf("Fighter", "Tank"), 125, 2, 8),
        RawChampion("Rengar", 107, "Rengar", listOf("Assassin", "Fighter"), 125, 2, 7),
        RawChampion("Riven", 92, "Riven", listOf("Fighter", "Assassin"), 125, 1, 8),
        RawChampion("Rumble", 68, "Rumble", listOf("Fighter", "Mage"), 125, 8, 3),
        RawChampion("Ryze", 13, "Ryze", listOf("Mage"), 550, 10, 2),
        RawChampion("Samira", 360, "Samira", listOf("Marksman", "Assassin"), 500, 3, 8),
        RawChampion("Sejuani", 113, "Sejuani", listOf("Tank"), 150, 6, 5),
        RawChampion("Senna", 235, "Senna", listOf("Support", "Marksman"), 600, 6, 7),
        RawChampion("Seraphine", 147, "Seraphine", listOf("Support", "Mage"), 525, 0, 0),
        RawChampion("Sett", 875, "Sett", listOf("Fighter", "Tank"), 125, 1, 8),
        RawChampion("Shaco", 35, "Shaco", listOf("Assassin"), 125, 6, 8),
        RawChampion("Shen", 98, "Shen", listOf("Tank"), 125, 3, 3),
        RawChampion("Shyvana", 102, "Shyvana", listOf("Fighter", "Tank"), 150, 3, 8),
        RawChampion("Singed", 27, "Singed", listOf("Tank", "Mage"), 125, 7, 4),
        RawChampion("Sion", 14, "Sion", listOf("Tank", "Fighter"), 175, 3, 5),
        RawChampion("Sivir", 15, "Sivir", listOf("Marksman"), 500, 1, 9),
        RawChampion("Skarner", 72, "Skarner", listOf("Tank", "Fighter"), 150, 5, 7),
        RawChampion("Smolder", 901, "Smolder", listOf("Marksman", "Mage"), 550, 5, 8),
        RawChampion("Sona", 37, "Sona", listOf("Support", "Mage"), 550, 8, 5),
        RawChampion("Soraka", 16, "Soraka", listOf("Support", "Mage"), 550, 7, 2),
        RawChampion("Swain", 50, "Swain", listOf("Mage", "Support"), 525, 9, 2),
        RawChampion("Sylas", 517, "Sylas", listOf("Mage", "Assassin"), 175, 8, 3),
        RawChampion("Syndra", 134, "Syndra", listOf("Mage"), 550, 9, 2),
        RawChampion("TahmKench", 223, "Tahm Kench", listOf("Tank", "Support"), 175, 6, 3),
        RawChampion("Taliyah", 163, "Taliyah", listOf("Mage", "Support"), 525, 8, 1),
        RawChampion("Talon", 91, "Talon", listOf("Assassin"), 125, 1, 9),
        RawChampion("Taric", 44, "Taric", listOf("Support", "Tank"), 150, 5, 4),
        RawChampion("Teemo", 17, "Teemo", listOf("Marksman", "Mage"), 500, 7, 5),
        RawChampion("Thresh", 412, "Thresh", listOf("Support", "Tank"), 450, 6, 5),
        RawChampion("Tristana", 18, "Tristana", listOf("Marksman", "Assassin"), 550, 5, 9),
        RawChampion("Trundle", 48, "Trundle", listOf("Fighter", "Tank"), 175, 2, 7),
        RawChampion("Tryndamere", 23, "Tryndamere", listOf("Fighter", "Assassin"), 175, 2, 10),
        RawChampion("TwistedFate", 4, "Twisted Fate", listOf("Mage", "Marksman"), 525, 6, 6),
        RawChampion("Twitch", 29, "Twitch", listOf("Marksman", "Assassin"), 550, 3, 9),
        RawChampion("Udyr", 77, "Udyr", listOf("Fighter", "Tank"), 125, 4, 8),
        RawChampion("Urgot", 6, "Urgot", listOf("Fighter", "Tank"), 350, 3, 8),
        RawChampion("Varus", 110, "Varus", listOf("Marksman", "Mage"), 575, 4, 7),
        RawChampion("Vayne", 67, "Vayne", listOf("Marksman", "Assassin"), 550, 1, 10),
        RawChampion("Veigar", 45, "Veigar", listOf("Mage"), 550, 10, 2),
        RawChampion("Velkoz", 161, "Vel'Koz", listOf("Mage", "Support"), 525, 10, 2),
        RawChampion("Vex", 711, "Vex", listOf("Mage"), 550, 0, 0),
        RawChampion("Vi", 254, "Vi", listOf("Fighter", "Assassin"), 125, 3, 8),
        RawChampion("Viego", 234, "Viego", listOf("Fighter", "Assassin"), 200, 2, 6),
        RawChampion("Viktor", 112, "Viktor", listOf("Mage"), 525, 10, 2),
        RawChampion("Vladimir", 8, "Vladimir", listOf("Mage", "Fighter"), 450, 8, 2),
        RawChampion("Volibear", 106, "Volibear", listOf("Fighter", "Tank"), 150, 4, 7),
        RawChampion("Warwick", 19, "Warwick", listOf("Fighter", "Tank"), 125, 3, 9),
        RawChampion("MonkeyKing", 62, "Wukong", listOf("Fighter", "Tank"), 175, 2, 8),
        RawChampion("Xayah", 498, "Xayah", listOf("Marksman"), 525, 1, 10),
        RawChampion("Xerath", 101, "Xerath", listOf("Mage", "Support"), 525, 10, 1),
        RawChampion("XinZhao", 5, "Xin Zhao", listOf("Fighter", "Tank"), 175, 3, 8),
        RawChampion("Yasuo", 157, "Yasuo", listOf("Fighter", "Assassin"), 175, 4, 8),
        RawChampion("Yone", 777, "Yone", listOf("Fighter", "Assassin"), 175, 4, 8),
        RawChampion("Yorick", 83, "Yorick", listOf("Fighter", "Tank"), 175, 4, 6),
        RawChampion("Yunara", 804, "Yunara", listOf("Marksman"), 575, 0, 9),
        RawChampion("Yuumi", 350, "Yuumi", listOf("Support", "Mage"), 425, 8, 5),
        RawChampion("Zaahen", 904, "Zaahen", listOf("Fighter"), 175, 1, 8),
        RawChampion("Zac", 154, "Zac", listOf("Tank", "Fighter"), 175, 7, 3),
        RawChampion("Zed", 238, "Zed", listOf("Assassin"), 125, 1, 9),
        RawChampion("Zeri", 221, "Zeri", listOf("Marksman"), 550, 3, 8),
        RawChampion("Ziggs", 115, "Ziggs", listOf("Mage"), 550, 9, 2),
        RawChampion("Zilean", 26, "Zilean", listOf("Support", "Mage"), 550, 8, 2),
        RawChampion("Zoe", 142, "Zoe", listOf("Mage"), 550, 8, 1),
        RawChampion("Zyra", 143, "Zyra", listOf("Mage", "Support"), 575, 8, 4)
    )

    private data class RatingEntry(val roles: String, val dmg: DmgType, val stats: String)

    private val RATINGS: Map<String, RatingEntry> = mapOf(
        "Aatrox" to RatingEntry("T", DmgType.AD, "3312021212"),
        "Ahri" to RatingEntry("M", DmgType.AP, "2321022031"),
        "Akali" to RatingEntry("MT", DmgType.AP, "2321000032"),
        "Akshan" to RatingEntry("MA", DmgType.AD, "2320001022"),
        "Alistar" to RatingEntry("S", DmgType.AP, "2223330310"),
        "Ambessa" to RatingEntry("T", DmgType.AD, "3312010132"),
        "Amumu" to RatingEntry("JS", DmgType.AP, "1323130310"),
        "Anivia" to RatingEntry("M", DmgType.AP, "1231232001"),
        "Annie" to RatingEntry("MS", DmgType.AP, "2312131000"),
        "Aphelios" to RatingEntry("A", DmgType.AD, "1230111000"),
        "Ashe" to RatingEntry("AS", DmgType.AD, "2222232000"),
        "AurelionSol" to RatingEntry("M", DmgType.AP, "1231122011"),
        "Aurora" to RatingEntry("MT", DmgType.AP, "2321122031"),
        "Azir" to RatingEntry("M", DmgType.AP, "1232222021"),
        "Bard" to RatingEntry("S", DmgType.AP, "2222232030"),
        "Belveth" to RatingEntry("J", DmgType.AD, "1231010132"),
        "Blitzcrank" to RatingEntry("S", DmgType.AP, "3213130100"),
        "Brand" to RatingEntry("SM", DmgType.AP, "2321023000"),
        "Braum" to RatingEntry("S", DmgType.AD, "2222330310"),
        "Briar" to RatingEntry("J", DmgType.AD, "3313010120"),
        "Caitlyn" to RatingEntry("A", DmgType.AD, "3220123011"),
        "Camille" to RatingEntry("T", DmgType.AD, "2322020133"),
        "Cassiopeia" to RatingEntry("MT", DmgType.AP, "2331131011"),
        "Chogath" to RatingEntry("T", DmgType.AP, "1231131301"),
        "Corki" to RatingEntry("M", DmgType.MIX, "2320003021"),
        "Darius" to RatingEntry("T", DmgType.AD, "3321010212"),
        "Diana" to RatingEntry("JM", DmgType.AP, "2323020121"),
        "DrMundo" to RatingEntry("T", DmgType.AD, "1230011302"),
        "Draven" to RatingEntry("A", DmgType.AD, "3310011010"),
        "Ekko" to RatingEntry("JM", DmgType.AP, "2321020132"),
        "Elise" to RatingEntry("J", DmgType.AP, "3212020120"),
        "Evelynn" to RatingEntry("J", DmgType.AP, "1321010021"),
        "Ezreal" to RatingEntry("A", DmgType.AD, "1230003030"),
        "Fiddlesticks" to RatingEntry("J", DmgType.AP, "1323030010"),
        "Fiora" to RatingEntry("T", DmgType.AD, "2330010023"),
        "Fizz" to RatingEntry("M", DmgType.AP, "2321010031"),
        "Galio" to RatingEntry("MS", DmgType.AP, "2323331310"),
        "Gangplank" to RatingEntry("T", DmgType.AD, "1230013002"),
        "Garen" to RatingEntry("T", DmgType.AD, "2320010212"),
        "Gnar" to RatingEntry("T", DmgType.MIX, "2223132212"),
        "Gragas" to RatingEntry("JT", DmgType.AP, "2323231211"),
        "Graves" to RatingEntry("J", DmgType.AD, "3320001121"),
        "Gwen" to RatingEntry("T", DmgType.AP, "1231000122"),
        "Hecarim" to RatingEntry("J", DmgType.AD, "2323030231"),
        "Heimerdinger" to RatingEntry("MS", DmgType.AP, "3210123001"),
        "Hwei" to RatingEntry("MS", DmgType.AP, "2321133000"),
        "Illaoi" to RatingEntry("T", DmgType.AD, "2320011203"),
        "Irelia" to RatingEntry("TM", DmgType.AD, "2322020132"),
        "Ivern" to RatingEntry("J", DmgType.AP, "1221320000"),
        "Janna" to RatingEntry("S", DmgType.AP, "2220331010"),
        "JarvanIV" to RatingEntry("J", DmgType.AD, "3313030220"),
        "Jax" to RatingEntry("TJ", DmgType.MIX, "2331010123"),
        "Jayce" to RatingEntry("TM", DmgType.AD, "3310013011"),
        "Jhin" to RatingEntry("A", DmgType.AD, "2320123000"),
        "Jinx" to RatingEntry("A", DmgType.AD, "1230122000"),
        "KSante" to RatingEntry("T", DmgType.AD, "2322230311"),
        "Kaisa" to RatingEntry("A", DmgType.MIX, "1331001030"),
        "Kalista" to RatingEntry("A", DmgType.AD, "3211210020"),
        "Karma" to RatingEntry("SM", DmgType.AP, "3211323010"),
        "Karthus" to RatingEntry("JM", DmgType.AP, "1230012000"),
        "Kassadin" to RatingEntry("M", DmgType.AP, "0231010031"),
        "Katarina" to RatingEntry("M", DmgType.AP, "2321000031"),
        "Kayle" to RatingEntry("T", DmgType.MIX, "0130201002"),
        "Kayn" to RatingEntry("J", DmgType.AD, "1332010131"),
        "Kennen" to RatingEntry("TM", DmgType.AP, "2323032011"),
        "Khazix" to RatingEntry("J", DmgType.AD, "2320000031"),
        "Kindred" to RatingEntry("J", DmgType.AD, "2230211020"),
        "Kled" to RatingEntry("T", DmgType.AD, "3313010211"),
        "KogMaw" to RatingEntry("A", DmgType.MIX, "1230012000"),
        "Leblanc" to RatingEntry("M", DmgType.AP, "3311021031"),
        "LeeSin" to RatingEntry("J", DmgType.AD, "3312121130"),
        "Leona" to RatingEntry("S", DmgType.AP, "3223230310"),
        "Lillia" to RatingEntry("J", DmgType.AP, "2322031130"),
        "Lissandra" to RatingEntry("M", DmgType.AP, "2323231100"),
        "Locke" to RatingEntry("JM", DmgType.AD, "2321010031"),
        "Lucian" to RatingEntry("AM", DmgType.AD, "3310001030"),
        "Lulu" to RatingEntry("S", DmgType.AP, "2220331000"),
        "Lux" to RatingEntry("SM", DmgType.AP, "2321233000"),
        "Malphite" to RatingEntry("TS", DmgType.AP, "1323131301"),
        "Malzahar" to RatingEntry("M", DmgType.AP, "1221131001"),
        "Maokai" to RatingEntry("SJT", DmgType.AP, "2323230300"),
        "MasterYi" to RatingEntry("J", DmgType.AD, "1230000022"),
        "Mel" to RatingEntry("MS", DmgType.AP, "2320213010"),
        "Milio" to RatingEntry("S", DmgType.AP, "1230310010"),
        "MissFortune" to RatingEntry("A", DmgType.AD, "2320012000"),
        "MonkeyKing" to RatingEntry("TJ", DmgType.AD, "2323030121"),
        "Mordekaiser" to RatingEntry("T", DmgType.AP, "2321010202"),
        "Morgana" to RatingEntry("SM", DmgType.AP, "2221331000"),
        "Naafiri" to RatingEntry("M", DmgType.AD, "3311000031"),
        "Nami" to RatingEntry("S", DmgType.AP, "3221331000"),
        "Nasus" to RatingEntry("T", DmgType.AD, "0230110203"),
        "Nautilus" to RatingEntry("S", DmgType.AP, "2223230300"),
        "Neeko" to RatingEntry("MS", DmgType.AP, "2323031000"),
        "Nidalee" to RatingEntry("J", DmgType.AP, "3210003031"),
        "Nilah" to RatingEntry("A", DmgType.AD, "1331100020"),
        "Nocturne" to RatingEntry("J", DmgType.AD, "2323010131"),
        "Nunu" to RatingEntry("J", DmgType.AP, "2323130320"),
        "Olaf" to RatingEntry("TJ", DmgType.AD, "3311000211"),
        "Orianna" to RatingEntry("M", DmgType.AP, "2332232000"),
        "Ornn" to RatingEntry("T", DmgType.AP, "1233130301"),
        "Pantheon" to RatingEntry("SMT", DmgType.AD, "3312121121"),
        "Poppy" to RatingEntry("TJS", DmgType.AD, "2222330311"),
        "Pyke" to RatingEntry("S", DmgType.AD, "3312020030"),
        "Qiyana" to RatingEntry("MJ", DmgType.AD, "2323030031"),
        "Quinn" to RatingEntry("T", DmgType.AD, "3310011023"),
        "Rakan" to RatingEntry("S", DmgType.AP, "2323231130"),
        "Rammus" to RatingEntry("J", DmgType.AP, "2323130310"),
        "RekSai" to RatingEntry("J", DmgType.AD, "3312020120"),
        "Rell" to RatingEntry("S", DmgType.AP, "2323130310"),
        "Renata" to RatingEntry("S", DmgType.AP, "2321330000"),
        "Renekton" to RatingEntry("T", DmgType.AD, "3312020221"),
        "Rengar" to RatingEntry("J", DmgType.AD, "2321010021"),
        "Riven" to RatingEntry("T", DmgType.AD, "2322020132"),
        "Rumble" to RatingEntry("TM", DmgType.AP, "3312021111"),
        "Ryze" to RatingEntry("M", DmgType.AP, "1231121021"),
        "Samira" to RatingEntry("A", DmgType.AD, "2321000030"),
        "Sejuani" to RatingEntry("J", DmgType.AP, "2323130310"),
        "Senna" to RatingEntry("SA", DmgType.AD, "1230213000"),
        "Seraphine" to RatingEntry("SM", DmgType.AP, "1332332000"),
        "Sett" to RatingEntry("TS", DmgType.AD, "3312120211"),
        "Shaco" to RatingEntry("JS", DmgType.AD, "3210010022"),
        "Shen" to RatingEntry("T", DmgType.AD, "2222320212"),
        "Shyvana" to RatingEntry("J", DmgType.MIX, "1322001211"),
        "Singed" to RatingEntry("T", DmgType.AP, "1221120223"),
        "Sion" to RatingEntry("T", DmgType.AD, "1233130302"),
        "Sivir" to RatingEntry("A", DmgType.AD, "1231101021"),
        "Skarner" to RatingEntry("J", DmgType.AD, "2323130320"),
        "Smolder" to RatingEntry("A", DmgType.MIX, "0230012010"),
        "Sona" to RatingEntry("S", DmgType.AP, "1231322000"),
        "Soraka" to RatingEntry("S", DmgType.AP, "1220321000"),
        "Swain" to RatingEntry("MS", DmgType.AP, "2322131200"),
        "Sylas" to RatingEntry("MJ", DmgType.AP, "2322020121"),
        "Syndra" to RatingEntry("M", DmgType.AP, "2321132000"),
        "TahmKench" to RatingEntry("ST", DmgType.AP, "2221320301"),
        "Taliyah" to RatingEntry("JM", DmgType.AP, "2322122021"),
        "Talon" to RatingEntry("MJ", DmgType.AD, "3311000032"),
        "Taric" to RatingEntry("S", DmgType.AP, "1222330200"),
        "Teemo" to RatingEntry("T", DmgType.AP, "2220012012"),
        "Thresh" to RatingEntry("S", DmgType.AP, "2223331110"),
        "Tristana" to RatingEntry("AM", DmgType.AD, "2231011022"),
        "Trundle" to RatingEntry("JT", DmgType.AD, "2321010213"),
        "Tryndamere" to RatingEntry("T", DmgType.AD, "1330000023"),
        "TwistedFate" to RatingEntry("M", DmgType.AP, "1321021023"),
        "Twitch" to RatingEntry("A", DmgType.AD, "1231011010"),
        "Udyr" to RatingEntry("JT", DmgType.MIX, "2322020222"),
        "Urgot" to RatingEntry("T", DmgType.AD, "2321020202"),
        "Varus" to RatingEntry("AM", DmgType.MIX, "2221123000"),
        "Vayne" to RatingEntry("AT", DmgType.AD, "1230110022"),
        "Veigar" to RatingEntry("M", DmgType.AP, "0231131000"),
        "Velkoz" to RatingEntry("SM", DmgType.AP, "2320023000"),
        "Vex" to RatingEntry("M", DmgType.AP, "2322121010"),
        "Vi" to RatingEntry("J", DmgType.AD, "2323030120"),
        "Viego" to RatingEntry("J", DmgType.AD, "2321010121"),
        "Viktor" to RatingEntry("M", DmgType.AP, "1330122000"),
        "Vladimir" to RatingEntry("MT", DmgType.AP, "1231001111"),
        "Volibear" to RatingEntry("TJ", DmgType.MIX, "3312020221"),
        "Warwick" to RatingEntry("JT", DmgType.AD, "3212020221"),
        "Xayah" to RatingEntry("A", DmgType.AD, "1230120010"),
        "Xerath" to RatingEntry("MS", DmgType.AP, "2220023000"),
        "XinZhao" to RatingEntry("J", DmgType.AD, "3312020120"),
        "Yasuo" to RatingEntry("MT", DmgType.AD, "1321120032"),
        "Yone" to RatingEntry("MT", DmgType.MIX, "1332020031"),
        "Yorick" to RatingEntry("T", DmgType.AD, "1220010103"),
        "Yunara" to RatingEntry("A", DmgType.AD, "1230000010"),
        "Yuumi" to RatingEntry("S", DmgType.AP, "0230311000"),
        "Zaahen" to RatingEntry("T", DmgType.AD, "2322010222"),
        "Zac" to RatingEntry("JT", DmgType.AP, "1323230320"),
        "Zed" to RatingEntry("MJ", DmgType.AD, "2320000032"),
        "Zeri" to RatingEntry("A", DmgType.AD, "1230010030"),
        "Ziggs" to RatingEntry("MA", DmgType.AP, "2220013001"),
        "Zilean" to RatingEntry("SM", DmgType.AP, "1230322000"),
        "Zoe" to RatingEntry("M", DmgType.AP, "2320023010"),
        "Zyra" to RatingEntry("S", DmgType.AP, "3221123000")
    )

    private fun parseStats(s: String): ChampStats {
        fun d(i: Int) = s.getOrNull(i)?.digitToIntOrNull() ?: 0
        return ChampStats(
            early = d(0), mid = d(1), late = d(2), engage = d(3), peel = d(4),
            cc = d(5), poke = d(6), front = d(7), mobility = d(8), split = d(9)
        )
    }

    private fun estimateChampion(raw: RawChampion): Champion {
        val t = raw.tags.toSet()
        val ranged = raw.range > 300
        val dmg = when {
            raw.magic >= 6 && raw.attack >= 6 -> DmgType.MIX
            raw.magic > raw.attack -> DmgType.AP
            else -> DmgType.AD
        }
        var early = 2; var mid = 2; var late = 2; var engage = 1; var peel = 1
        var cc = 1; var poke = if (ranged) 2 else 0; var front = 0; var mobility = 1; var split = 1
        if ("Tank" in t) { engage = 3; cc = 3; front = 3; peel = 2; split = 0 }
        if ("Fighter" in t) { front = maxOf(front, 2); split = 2; engage = maxOf(engage, 2) }
        if ("Assassin" in t) { mobility = 3; split = maxOf(split, 1) }
        if ("Marksman" in t) { early = 1; late = 3 }
        if ("Support" in t) { peel = 3; cc = maxOf(cc, 2) }
        if ("Mage" in t) { cc = maxOf(cc, 2); poke = maxOf(poke, 2) }

        val roles = when {
            "Marksman" in t -> listOf(Role.A)
            "Support" in t -> listOf(Role.S)
            "Tank" in t || "Fighter" in t -> listOf(Role.T, Role.J)
            "Assassin" in t -> listOf(Role.M, Role.J)
            else -> listOf(Role.M)
        }
        return Champion(
            id = raw.id,
            key = raw.key,
            name = raw.name,
            roles = roles,
            dmg = dmg,
            stats = ChampStats(early, mid, late, engage, peel, cc, poke, front, mobility, split),
            estimated = true
        )
    }

    val CHAMPIONS: List<Champion> = RAW_CHAMPIONS.map { raw ->
        val r = RATINGS[raw.id]
        if (r == null) estimateChampion(raw)
        else Champion(
            id = raw.id,
            key = raw.key,
            name = raw.name,
            roles = r.roles.mapNotNull { Role.fromCode(it.toString()) },
            dmg = r.dmg,
            stats = parseStats(r.stats),
            estimated = false
        )
    }

    val CHAMP_BY_ID: Map<String, Champion> = CHAMPIONS.associateBy { it.id }
    val CHAMP_ID_BY_KEY: Map<Int, String> = RAW_CHAMPIONS.associate { it.key to it.id }
    val CHAMP_KEY_BY_ID: Map<String, Int> = RAW_CHAMPIONS.associate { it.id to it.key }

    private fun norm(s: String): String =
        java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("[\\p{InCombiningDiacriticalMarks}]"), "")
            .replace(Regex("[^a-z0-9]"), "")

    private val BY_NORM: Map<String, String> = buildMap {
        CHAMPIONS.forEach { c ->
            put(norm(c.id), c.id)
            put(norm(c.name), c.id)
        }
        put("nunuwillump", "Nunu")
        put("nunu", "Nunu")
        put("wukong", "MonkeyKing")
        put("renata", "Renata")
        put("renataglasc", "Renata")
        put("fiddlesticks", "Fiddlesticks")
        put("fiddlestick", "Fiddlesticks")
    }

    fun normalizeChampionId(nameOrId: String): String =
        BY_NORM[norm(nameOrId)] ?: nameOrId.trim()

    fun champNameByKey(key: Int): String {
        val id = CHAMP_ID_BY_KEY[key] ?: return "Nieznany"
        return CHAMP_BY_ID[id]?.name ?: id
    }

    fun champDisplayName(idOrName: String): String {
        val id = normalizeChampionId(idOrName)
        return CHAMP_BY_ID[id]?.name ?: idOrName
    }
}
