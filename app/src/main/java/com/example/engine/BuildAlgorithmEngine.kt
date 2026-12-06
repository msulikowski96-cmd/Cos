package com.example.engine

import com.example.data.static.ChampionCatalog
import com.example.model.BuildResult
import com.example.model.ChampClass
import com.example.model.ChampProfile
import com.example.model.DamageType
import com.example.model.EnemyTeamBuildAnalysis
import com.example.model.ItemRec
import com.example.model.OptimizerLane
import com.example.model.RuneData
import com.example.model.RuneKeystone
import com.example.model.RunePathInfo
import com.example.model.SubRuneInfo
import kotlin.math.roundToInt

object BuildAlgorithmEngine {

    private const val DD_RUNES = "https://ddragon.leagueoflegends.com/cdn/img/perk-images"

    private val CHAMP_DB: Map<String, ChampProfile> = mapOf(
        "Aatrox" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Ahri" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("mobility", "burst")),
        "Akali" to ChampProfile(ChampClass.ASSASSIN, DamageType.HYBRID, tags = listOf("burst", "mobility")),
        "Akshan" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true, tags = listOf("mobility")),
        "Alistar" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true, tags = listOf("cc", "engage")),
        "Ambessa" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("mobility")),
        "Amumu" to ChampProfile(ChampClass.TANK, DamageType.AP, tags = listOf("cc", "engage")),
        "Anivia" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("cc")),
        "Annie" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("burst", "cc")),
        "Aphelios" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true),
        "Ashe" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true, tags = listOf("cc")),
        "AurelionSol" to ChampProfile(ChampClass.MAGE, DamageType.AP),
        "Aurora" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("mobility")),
        "Azir" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true),
        "Bard" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, tags = listOf("cc")),
        "Belveth" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, tags = listOf("mobility")),
        "Blitzcrank" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, tags = listOf("cc", "engage")),
        "Brand" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("poke")),
        "Braum" to ChampProfile(ChampClass.SUPPORT, DamageType.AD, tags = listOf("cc", "engage")),
        "Briar" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Caitlyn" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true, tags = listOf("poke")),
        "Camille" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("cc", "mobility")),
        "Cassiopeia" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("poke", "cc")),
        "Chogath" to ChampProfile(ChampClass.TANK, DamageType.AP, tags = listOf("cc")),
        "Corki" to ChampProfile(ChampClass.MARKSMAN, DamageType.HYBRID, isRanged = true, tags = listOf("poke")),
        "Darius" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Diana" to ChampProfile(ChampClass.FIGHTER, DamageType.AP, tags = listOf("burst", "mobility")),
        "DrMundo" to ChampProfile(ChampClass.TANK, DamageType.AD, hasHealing = true),
        "Draven" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true),
        "Ekko" to ChampProfile(ChampClass.ASSASSIN, DamageType.AP, tags = listOf("burst", "mobility")),
        "Elise" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("burst")),
        "Evelynn" to ChampProfile(ChampClass.ASSASSIN, DamageType.AP, tags = listOf("burst", "mobility")),
        "Ezreal" to ChampProfile(ChampClass.MARKSMAN, DamageType.HYBRID, isRanged = true, tags = listOf("poke", "mobility")),
        "Fiddlesticks" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("cc")),
        "Fiora" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true, tags = listOf("mobility")),
        "Fizz" to ChampProfile(ChampClass.ASSASSIN, DamageType.AP, tags = listOf("burst", "mobility")),
        "Galio" to ChampProfile(ChampClass.TANK, DamageType.AP, tags = listOf("cc", "engage")),
        "Gangplank" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("poke")),
        "Garen" to ChampProfile(ChampClass.FIGHTER, DamageType.AD),
        "Gnar" to ChampProfile(ChampClass.FIGHTER, DamageType.HYBRID, isRanged = true, tags = listOf("cc")),
        "Gragas" to ChampProfile(ChampClass.FIGHTER, DamageType.AP, tags = listOf("cc")),
        "Graves" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = false),
        "Gwen" to ChampProfile(ChampClass.FIGHTER, DamageType.AP),
        "Hecarim" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("mobility", "cc")),
        "Heimerdinger" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("poke")),
        "Hwei" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("poke")),
        "Illaoi" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Irelia" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("mobility", "cc")),
        "Janna" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true, tags = listOf("cc")),
        "JarvanIV" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("cc", "engage")),
        "Jax" to ChampProfile(ChampClass.FIGHTER, DamageType.HYBRID),
        "Jayce" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, isRanged = true, tags = listOf("poke")),
        "Jhin" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true),
        "Jinx" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true),
        "KSante" to ChampProfile(ChampClass.TANK, DamageType.AD, tags = listOf("cc")),
        "Kaisa" to ChampProfile(ChampClass.MARKSMAN, DamageType.HYBRID, isRanged = true, tags = listOf("mobility")),
        "Kalista" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true),
        "Karma" to ChampProfile(ChampClass.MAGE, DamageType.AP, hasHealing = true, isRanged = true, tags = listOf("poke")),
        "Karthus" to ChampProfile(ChampClass.MAGE, DamageType.AP),
        "Kassadin" to ChampProfile(ChampClass.ASSASSIN, DamageType.AP, tags = listOf("burst", "mobility")),
        "Katarina" to ChampProfile(ChampClass.ASSASSIN, DamageType.AP, tags = listOf("burst", "mobility")),
        "Kayle" to ChampProfile(ChampClass.MARKSMAN, DamageType.HYBRID, isRanged = true),
        "Kayn" to ChampProfile(ChampClass.FIGHTER, DamageType.HYBRID, tags = listOf("mobility")),
        "Kennen" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("cc")),
        "Khazix" to ChampProfile(ChampClass.ASSASSIN, DamageType.AD, tags = listOf("burst", "mobility")),
        "Kindred" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true),
        "Kled" to ChampProfile(ChampClass.FIGHTER, DamageType.AD),
        "KogMaw" to ChampProfile(ChampClass.MARKSMAN, DamageType.HYBRID, isRanged = true, tags = listOf("poke")),
        "Leblanc" to ChampProfile(ChampClass.ASSASSIN, DamageType.AP, tags = listOf("burst", "mobility")),
        "LeeSin" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("mobility")),
        "Leona" to ChampProfile(ChampClass.SUPPORT, DamageType.AD, tags = listOf("cc", "engage")),
        "Lillia" to ChampProfile(ChampClass.FIGHTER, DamageType.AP, tags = listOf("mobility", "cc")),
        "Lissandra" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("cc")),
        "Lucian" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true, tags = listOf("mobility")),
        "Lulu" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true, tags = listOf("cc")),
        "Lux" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("poke", "cc")),
        "Malphite" to ChampProfile(ChampClass.TANK, DamageType.AP, tags = listOf("cc", "engage")),
        "Malzahar" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("cc")),
        "Maokai" to ChampProfile(ChampClass.TANK, DamageType.AP, tags = listOf("cc")),
        "MasterYi" to ChampProfile(ChampClass.FIGHTER, DamageType.HYBRID, hasHealing = true, tags = listOf("mobility")),
        "MissFortune" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true, tags = listOf("poke")),
        "Milio" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true),
        "MonkeyKing" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("cc")),
        "Mordekaiser" to ChampProfile(ChampClass.FIGHTER, DamageType.AP),
        "Morgana" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("cc")),
        "Nami" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true, tags = listOf("cc", "poke")),
        "Naafiri" to ChampProfile(ChampClass.ASSASSIN, DamageType.AD, tags = listOf("burst")),
        "Nasus" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true, tags = listOf("cc")),
        "Nautilus" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, tags = listOf("cc", "engage")),
        "Neeko" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("cc")),
        "Nidalee" to ChampProfile(ChampClass.ASSASSIN, DamageType.AP, isRanged = true, tags = listOf("poke", "mobility")),
        "Nilah" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Nocturne" to ChampProfile(ChampClass.ASSASSIN, DamageType.AD, tags = listOf("mobility")),
        "Nunu" to ChampProfile(ChampClass.TANK, DamageType.AP, hasHealing = true, tags = listOf("cc")),
        "Olaf" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Orianna" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("cc")),
        "Ornn" to ChampProfile(ChampClass.TANK, DamageType.AD, tags = listOf("cc", "engage")),
        "Pantheon" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("burst")),
        "Poppy" to ChampProfile(ChampClass.TANK, DamageType.AD, tags = listOf("cc")),
        "Pyke" to ChampProfile(ChampClass.SUPPORT, DamageType.AD, tags = listOf("cc", "engage")),
        "Qiyana" to ChampProfile(ChampClass.ASSASSIN, DamageType.AD, tags = listOf("burst", "cc", "mobility")),
        "Quinn" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true, tags = listOf("mobility")),
        "Rakan" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, tags = listOf("cc", "engage")),
        "Rammus" to ChampProfile(ChampClass.TANK, DamageType.AD, tags = listOf("cc")),
        "RekSai" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("mobility")),
        "Rell" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, tags = listOf("cc", "engage")),
        "Renata" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true, tags = listOf("cc")),
        "RenataGlasc" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true, tags = listOf("cc")),
        "Renekton" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Rengar" to ChampProfile(ChampClass.ASSASSIN, DamageType.AD, tags = listOf("burst")),
        "Riven" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("mobility", "cc")),
        "Rumble" to ChampProfile(ChampClass.FIGHTER, DamageType.AP, tags = listOf("poke")),
        "Ryze" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("cc")),
        "Samira" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, tags = listOf("mobility")),
        "Sejuani" to ChampProfile(ChampClass.TANK, DamageType.AP, tags = listOf("cc", "engage")),
        "Senna" to ChampProfile(ChampClass.SUPPORT, DamageType.AD, hasHealing = true, isRanged = true, tags = listOf("poke")),
        "Seraphine" to ChampProfile(ChampClass.MAGE, DamageType.AP, hasHealing = true, isRanged = true, tags = listOf("poke", "cc")),
        "Sett" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("cc")),
        "Shaco" to ChampProfile(ChampClass.ASSASSIN, DamageType.HYBRID, tags = listOf("mobility")),
        "Shen" to ChampProfile(ChampClass.TANK, DamageType.AD, tags = listOf("cc")),
        "Shyvana" to ChampProfile(ChampClass.FIGHTER, DamageType.HYBRID),
        "Singed" to ChampProfile(ChampClass.TANK, DamageType.AP),
        "Sion" to ChampProfile(ChampClass.TANK, DamageType.AD, tags = listOf("cc", "engage")),
        "Sivir" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true),
        "Skarner" to ChampProfile(ChampClass.TANK, DamageType.AD, tags = listOf("cc")),
        "Smolder" to ChampProfile(ChampClass.MARKSMAN, DamageType.HYBRID, isRanged = true, tags = listOf("poke")),
        "Sona" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true, tags = listOf("cc", "poke")),
        "Soraka" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true),
        "Swain" to ChampProfile(ChampClass.FIGHTER, DamageType.AP, hasHealing = true, tags = listOf("cc")),
        "Sylas" to ChampProfile(ChampClass.FIGHTER, DamageType.AP, hasHealing = true, tags = listOf("burst")),
        "Syndra" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("burst", "cc")),
        "TahmKench" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true),
        "Taliyah" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("poke")),
        "Talon" to ChampProfile(ChampClass.ASSASSIN, DamageType.AD, tags = listOf("burst", "mobility")),
        "Taric" to ChampProfile(ChampClass.SUPPORT, DamageType.AD, hasHealing = true, tags = listOf("cc", "engage")),
        "Thresh" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, tags = listOf("cc", "engage")),
        "Tristana" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true, tags = listOf("mobility")),
        "Trundle" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Tryndamere" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true, tags = listOf("mobility")),
        "TwistedFate" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("cc")),
        "Twitch" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true),
        "Udyr" to ChampProfile(ChampClass.FIGHTER, DamageType.HYBRID, hasHealing = true, tags = listOf("cc")),
        "Urgot" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("cc")),
        "Varus" to ChampProfile(ChampClass.MARKSMAN, DamageType.HYBRID, isRanged = true, tags = listOf("poke", "cc")),
        "Vayne" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true, tags = listOf("mobility")),
        "Veigar" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("burst", "cc")),
        "Velkoz" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("poke")),
        "Vex" to ChampProfile(ChampClass.MAGE, DamageType.AP, tags = listOf("burst", "cc")),
        "Vi" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("cc", "mobility")),
        "Viego" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true, tags = listOf("mobility")),
        "Viktor" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("poke")),
        "Vladimir" to ChampProfile(ChampClass.MAGE, DamageType.AP, hasHealing = true, tags = listOf("sustain")),
        "Volibear" to ChampProfile(ChampClass.FIGHTER, DamageType.AP, tags = listOf("cc")),
        "Warwick" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Wukong" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("cc")),
        "Xayah" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true),
        "Xerath" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("poke")),
        "XinZhao" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true, tags = listOf("cc")),
        "Yasuo" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, tags = listOf("mobility")),
        "Yorick" to ChampProfile(ChampClass.FIGHTER, DamageType.AD, hasHealing = true),
        "Yone" to ChampProfile(ChampClass.FIGHTER, DamageType.HYBRID, tags = listOf("burst", "mobility")),
        "Yuumi" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, hasHealing = true),
        "Zac" to ChampProfile(ChampClass.TANK, DamageType.AP, tags = listOf("cc", "engage")),
        "Zed" to ChampProfile(ChampClass.ASSASSIN, DamageType.AD, tags = listOf("burst", "mobility")),
        "Zeri" to ChampProfile(ChampClass.MARKSMAN, DamageType.AD, isRanged = true, tags = listOf("mobility")),
        "Ziggs" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("poke")),
        "Zilean" to ChampProfile(ChampClass.SUPPORT, DamageType.AP, tags = listOf("cc")),
        "Zoe" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("burst")),
        "Zyra" to ChampProfile(ChampClass.MAGE, DamageType.AP, isRanged = true, tags = listOf("poke"))
    )

    private object Keystones {
        val conqueror = RuneKeystone(8010, "Zdobywca", "$DD_RUNES/Styles/Precision/Conqueror/Conqueror.png", "Zbieraj stosy w walce, zyskując %AP/%AD i leczenie")
        val pressTheAttack = RuneKeystone(8005, "Nacisk Ataku", "$DD_RUNES/Styles/Precision/PressTheAttack/PressTheAttack.png", "3 ataki → wróg dostaje 12% więcej obrażeń przez 6s")
        val lethalTempo = RuneKeystone(8008, "Śmiertelne Tempo", "$DD_RUNES/Styles/Precision/LethalTempo/LethalTempo.png", "Atak zwiększa szybkość ataku, limit AS przekroczony")
        val fleetFootwork = RuneKeystone(8021, "Zwinne Ruchy", "$DD_RUNES/Styles/Precision/FleetFootwork/FleetFootwork.png", "Naenergetyzowane ataki leczą i dają MS")
        val electrocute = RuneKeystone(8112, "Elektrokuza", "$DD_RUNES/Styles/Domination/Electrocute/Electrocute.png", "3 ataki/czary → wybuch obrażeń")
        val darkHarvest = RuneKeystone(8128, "Mroczne Żniwa", "$DD_RUNES/Styles/Domination/DarkHarvest/DarkHarvest.png", "Zbieraj dusze od wrogów poniżej 50% HP")
        val arcaneComet = RuneKeystone(8229, "Arkana Kometa", "$DD_RUNES/Styles/Sorcery/ArcaneComet/ArcaneComet.png", "Trafienie czarem → kometa lecąca do celu")
        val summonAery = RuneKeystone(8230, "Przywołaj Aery", "$DD_RUNES/Styles/Sorcery/SummonAery/SummonAery.png", "Ataki i czary wysyłają Aery do poranionego wroga lub sojusznika")
        val graspOfTheUndying = RuneKeystone(8437, "Uchwyt Nieśmiertelności", "$DD_RUNES/Styles/Resolve/GraspOfTheUndying/GraspOfTheUndying.png", "Co 4s następny atak leczy, zwiększa max HP")
        val aftershock = RuneKeystone(8439, "Weteran Wstrząsu", "$DD_RUNES/Styles/Resolve/VeteranAftershock/VeteranAftershock.png", "Zaimmobilizuj wroga → chwilowy armor/MR i eksplozja")
        val guardian = RuneKeystone(8465, "Strażnik", "$DD_RUNES/Styles/Resolve/Guardian/Guardian.png", "Chroń sojusznika → tarcza dla was obojga")
    }

    private object Paths {
        val precision = RunePathInfo(8000, "Precyzja", "7201_Precision")
        val domination = RunePathInfo(8100, "Dominacja", "7200_Domination")
        val sorcery = RunePathInfo(8200, "Czarnoksięstwo", "7202_Sorcery")
        val inspiration = RunePathInfo(8300, "Inspiracja", "7203_Whimsy")
        val resolve = RunePathInfo(8400, "Wytrwałość", "7204_Resolve")
    }

    private object SubRunes {
        val precision = listOf(
            SubRuneInfo("Triumf", "$DD_RUNES/Styles/Precision/Triumph/Triumph.png"),
            SubRuneInfo("Leg. Żywotność", "$DD_RUNES/Styles/Precision/LegendBloodline/LegendBloodline.png"),
            SubRuneInfo("Zamach", "$DD_RUNES/Styles/Precision/CoupDeGrace/CoupDeGrace.png")
        )
        val dominationSub = listOf(
            SubRuneInfo("Smak Krwi", "$DD_RUNES/Styles/Domination/TasteOfBlood/GreenTerror_TasteOfBlood.png"),
            SubRuneInfo("Kolekcja Gałek", "$DD_RUNES/Styles/Domination/EyeballCollection/EyeballCollection.png"),
            SubRuneInfo("Łowca Skarbów", "$DD_RUNES/Styles/Domination/TreasureHunter/TreasureHunter.png")
        )
        val sorcerySub = listOf(
            SubRuneInfo("Przepływ Many", "$DD_RUNES/Styles/Sorcery/ManaflowBand/ManaflowBand.png"),
            SubRuneInfo("Transcendencja", "$DD_RUNES/Styles/Sorcery/Transcendence/Transcendence.png"),
            SubRuneInfo("Zbieranie Burz", "$DD_RUNES/Styles/Sorcery/GatheringStorm/GatheringStorm.png")
        )
        val resolveSub = listOf(
            SubRuneInfo("Zbroja Kości", "$DD_RUNES/Styles/Resolve/BonePlating/BonePlating.png"),
            SubRuneInfo("Drugi Oddech", "$DD_RUNES/Styles/Resolve/SecondWind/SecondWind.png"),
            SubRuneInfo("Nieugięty", "$DD_RUNES/Styles/Resolve/Unflinching/Unflinching.png")
        )
        val inspirationSub = listOf(
            SubRuneInfo("Magiczne Obuwie", "$DD_RUNES/Styles/Inspiration/MagicalFootwear/MagicalFootwear.png"),
            SubRuneInfo("Kosmiczny Wgląd", "$DD_RUNES/Styles/Inspiration/CosmicInsight/CosmicInsight.png"),
            SubRuneInfo("Dostawa Herbatników", "$DD_RUNES/Styles/Inspiration/BiscuitDelivery/BiscuitDelivery.png")
        )
    }

    private val SUPPRESSION_CHAMPS = setOf("Malzahar", "Warwick", "Skarner", "Urgot", "Mordekaiser")
    private val PERCENT_HP_CHAMPS = setOf("Vayne", "Fiora", "KogMaw", "Chogath", "Garen", "Darius", "Viego", "Belveth", "Kayle", "Gangplank")
    private val SPLIT_PUSH_CHAMPS = setOf("Tryndamere", "Fiora", "Jax", "Camille", "Nasus", "Yorick", "Garen", "Riven", "Renekton", "Irelia", "Shen")
    private val SHIELD_CHAMPS = setOf("Janna", "Lulu", "Karma", "Sona", "Seraphine", "Milio", "Rakan", "Sivir", "Taric", "Sett", "Garen")
    private val ENCHANTER_IDS = setOf("Janna", "Lulu", "Nami", "Soraka", "Sona", "Yuumi", "Milio", "Karma")

    fun getChampProfile(championId: String): ChampProfile {
        val norm = ChampionCatalog.normalizeChampionId(championId)
        CHAMP_DB[championId]?.let { return it }
        CHAMP_DB[norm]?.let { return it }
        val lower = championId.lowercase()
        if ("sup" in lower || "ard" in lower || "sor" in lower) {
            return ChampProfile(ChampClass.SUPPORT, DamageType.AP)
        }
        return ChampProfile(ChampClass.FIGHTER, DamageType.HYBRID)
    }

    fun analyzeEnemyTeam(enemies: List<String>): EnemyTeamBuildAnalysis {
        var apThreat = 0.0
        var adThreat = 0.0
        var tankCount = 0.0
        var squishyCount = 0.0
        var assassinCount = 0
        var pokeCount = 0.0
        var diverCount = 0.0
        var healingPresence = false
        var shieldPresence = false
        var ccCount = 0
        var engageCount = 0
        var percentHPThreat = false
        var splitPushThreat = false
        var suppressionPresence = false

        for (raw in enemies) {
            if (raw.isBlank()) continue
            val e = ChampionCatalog.normalizeChampionId(raw)
            val p = getChampProfile(e)

            when (p.damageType) {
                DamageType.AP -> apThreat += 1.0
                DamageType.AD -> adThreat += 1.0
                DamageType.HYBRID -> {
                    apThreat += 0.5
                    adThreat += 0.5
                }
            }

            when (p.champClass) {
                ChampClass.TANK -> tankCount += 1.0
                ChampClass.FIGHTER -> {
                    tankCount += 0.5
                    diverCount += 0.5
                }
                ChampClass.ASSASSIN -> {
                    squishyCount += 1.0
                    assassinCount += 1
                }
                ChampClass.MAGE -> {
                    squishyCount += 1.0
                    if (p.isRanged && "poke" in p.tags) pokeCount += 1.0
                }
                ChampClass.MARKSMAN -> {
                    squishyCount += 1.0
                    if ("poke" in p.tags) pokeCount += 0.5
                }
                ChampClass.SUPPORT -> Unit
            }

            if (p.hasHealing) healingPresence = true
            if (e in SHIELD_CHAMPS) shieldPresence = true
            if (e in PERCENT_HP_CHAMPS) percentHPThreat = true
            if (e in SPLIT_PUSH_CHAMPS) splitPushThreat = true
            if (e in SUPPRESSION_CHAMPS) suppressionPresence = true
            if ("cc" in p.tags) ccCount++
            if ("engage" in p.tags) engageCount++
            if ("mobility" in p.tags && (p.champClass == ChampClass.FIGHTER || p.champClass == ChampClass.TANK)) {
                diverCount += 0.5
            }
        }

        return EnemyTeamBuildAnalysis(
            apThreat = apThreat.roundToInt(),
            adThreat = adThreat.roundToInt(),
            tankCount = tankCount.roundToInt(),
            squishyCount = squishyCount.roundToInt(),
            assassinCount = assassinCount,
            pokeCount = pokeCount.roundToInt(),
            diverCount = diverCount.roundToInt(),
            healingPresence = healingPresence,
            shieldPresence = shieldPresence,
            heavyCC = ccCount >= 2,
            engageHeavy = engageCount >= 2,
            percentHPThreat = percentHPThreat,
            splitPushThreat = splitPushThreat,
            suppressionPresence = suppressionPresence
        )
    }

    private fun buildMarksman(ta: EnemyTeamBuildAnalysis, profile: ChampProfile): BuildResult {
        val reasoning = mutableListOf<String>()
        val core = mutableListOf<ItemRec>()
        val sit = mutableListOf<ItemRec>()

        val boots = when {
            ta.heavyCC || ta.assassinCount >= 2 -> {
                reasoning += if (ta.assassinCount >= 2) {
                    "Dużo assassinów — Trzewiki Merkurego dla tenacity i MR."
                } else {
                    "Wiele CC — Trzewiki Merkurego kluczowe dla przeżycia."
                }
                ItemRec(3111, "Trzewiki Merkurego")
            }
            ta.engageHeavy || ta.diverCount >= 2 -> {
                reasoning += "Ciężki engage/diverzy — Nagolenniki zmniejszają obrażenia od AA o 12%."
                ItemRec(3047, "Płytowane Nagolenniki")
            }
            else -> {
                reasoning += "Buty Berserkera — standardowy wybór, dają AS dla ADC."
                ItemRec(3006, "Buty Berserkera")
            }
        }

        when {
            ta.tankCount >= 2 -> {
                core += ItemRec(6672, "Niszczyciel Krakena", "Zadaje % aktualnego HP — niezbędny vs grubych wrogów")
                reasoning += "2+ tanki w składzie — Niszczyciel Krakena rozbija ich punkty życia."
                core += ItemRec(3036, "Władanie Lorda Dominika", "40% ArPen + bonus vs wysokiego HP — must vs tanki")
            }
            "poke" in profile.tags -> {
                core += ItemRec(3095, "Opróżniacz Burz", "Spowalnia i zadaje obrażenia z naładowania — dobry na otwartej przestrzeni")
                reasoning += "Opróżniacz Burz wzmacnia ataki AA i spowalnia cel."
                core += ItemRec(3031, "Ostrze Nieskończoności", "Maksymalizuje critta — 2. item dla ADC crit")
            }
            else -> {
                core += ItemRec(3031, "Ostrze Nieskończoności", "Core crit ADC — ogromne obrażenia z każdego critta")
                reasoning += "Infinity Edge jako 1. item — fundament buildu crit dla ADC."
                core += ItemRec(3085, "Huragan Runaan", "Trafienia obszarowe — zwiększa DPS w teamfightach")
            }
        }
        core += ItemRec(3046, "Tancerz Widm", "Tarcza przy niskim HP — chroni przed zostaniem oneshot")

        if (ta.healingPresence) {
            sit += ItemRec(3033, "Przypomnienie Śmiertelnika", "Antyheal na trafieniu — kup 2. lub 3. vs heal comp")
            reasoning += "Wróg ma leczenie — Śmiertelnik jest priorytetem zaraz po core."
        }
        if (ta.assassinCount >= 1 || ta.diverCount >= 2) {
            sit += ItemRec(3026, "Anioł Strażnik", "Drugie życie — niezbędne gdy assassini lub diverzy cię ścigają")
            reasoning += "Assassini/diverzy celują w ciebie — Anioł Strażnik daje drugie życie."
        }
        if (ta.apThreat >= 2 || ta.assassinCount >= 1) {
            sit += ItemRec(3156, "Paszcza Malmortusa", "Tarcza vs AP burst — ratuje przed oneshot assassina AP")
            reasoning += "AP/assassin zagrożenie — Paszcza Malmortusa blokuje burst."
        }
        if (ta.suppressionPresence) {
            sit += ItemRec(3139, "Scimitar Merkurego", "JEDYNA możliwość wyjścia z supresji (Malzahar/Warwick/Skarner) — kup zaraz po bucie")
            reasoning += "Supresja na składzie wroga — Scimitar Merkurego to jedyna opcja, Flash nie pomoże."
        } else if (ta.heavyCC || ta.engageHeavy) {
            sit += ItemRec(3139, "Scimitar Merkurego", "Aktywne usuwanie CC — kluczowe gdy wróg cię zamrozi")
            reasoning += "Dużo CC — Scimitar aktywnie usuwa stany."
        }
        if (ta.tankCount < 2) {
            sit += ItemRec(3094, "Szybkostrzał Cannona", "Zwiększony zasięg AA — bezpieczne strzelanie z daleka")
        }
        if (ta.tankCount >= 2 && core.none { it.id == 3036 }) {
            sit += ItemRec(3036, "Władanie Lorda Dominika", "Penetracja pancerza + bonus vs HP — wymagany vs full tank")
        }

        val hasMobility = "mobility" in profile.tags
        val keystone = when {
            ta.tankCount >= 2 -> Keystones.lethalTempo
            ta.squishyCount >= 3 -> if (hasMobility) Keystones.fleetFootwork else Keystones.pressTheAttack
            else -> Keystones.fleetFootwork
        }
        val defensiveSec = ta.apThreat >= 2 || ta.assassinCount >= 1
        val runes = RuneData(
            keystone = keystone,
            primaryPath = Paths.precision,
            secondaryPath = if (defensiveSec) Paths.resolve else Paths.domination,
            primaryRunes = SubRunes.precision,
            secondaryRunes = if (defensiveSec) SubRunes.resolveSub.take(2) else SubRunes.dominationSub.take(2),
            shards = listOf("Szybkość Ataku", "AD Adaptacyjne", "HP")
        )
        return BuildResult(core, boots, sit, runes, reasoning, ta)
    }

    private fun buildMage(ta: EnemyTeamBuildAnalysis, profile: ChampProfile): BuildResult {
        val reasoning = mutableListOf<String>()
        val core = mutableListOf<ItemRec>()
        val sit = mutableListOf<ItemRec>()
        val isPoke = "poke" in profile.tags
        val isBurst = "burst" in profile.tags

        val boots = when {
            ta.heavyCC || ta.assassinCount >= 1 -> {
                reasoning += if (ta.assassinCount >= 1) {
                    "Assassin w składzie — Trzewiki Merkurego dla tenacity i MR."
                } else {
                    "Wiele CC — Trzewiki Merkurego kluczowe dla maga."
                }
                ItemRec(3111, "Trzewiki Merkurego")
            }
            ta.adThreat >= 3 && ta.assassinCount == 0 -> {
                reasoning += "Mało burst-threat — Buty Lucidity dla CDR i częstszych czarów."
                ItemRec(3158, "Buty Lucidity")
            }
            else -> {
                reasoning += "Buty Czarnoksiężnika — standardowy wybór, dają penetrację magiczną."
                ItemRec(3020, "Buty Czarnoksiężnika")
            }
        }

        when {
            ta.tankCount >= 2 -> {
                core += ItemRec(6653, "Udręka Liandry", "Obrażenia % max HP — niszczy tanki z dużym HP")
                core += ItemRec(3135, "Laska Próżni", "40% penetracji magicznej — obowiązkowa vs tanki z MR")
                reasoning += "2+ tanki — Udręka Liandry + Laska Próżni to najlepszy anty-tank core dla maga."
                core += ItemRec(3089, "Czapka Rabadona", "35% bonus AP — skaluje wszystkie obrażenia")
            }
            isBurst -> {
                core += ItemRec(4645, "Shadowflame", "Flat AP + penetracja — eksploduje squishies")
                core += ItemRec(3089, "Czapka Rabadona", "Mnoży AP o 35% — obowiązkowy 2. item")
                core += ItemRec(3135, "Laska Próżni", "Penetracja magiczna — gdy wróg zbiera MR")
                reasoning += "Burst mage: Shadowflame → Rabadon → Laska Próżni — maksymalny oneshot."
            }
            isPoke -> {
                core += ItemRec(3285, "Towarzyszy Ludena", "Eksplodujący pocisk co czar — idealny do poke")
                core += ItemRec(4645, "Shadowflame", "Wzmacnia każdy czar flat AP")
                core += ItemRec(3089, "Czapka Rabadona", "Mnoży AP — 3. item priorytet")
                reasoning += "Poke mage: Luden → Shadowflame → Rabadon — obrażenia z dystansu."
            }
            else -> {
                core += ItemRec(4645, "Shadowflame", "Core większości magów — AP + MagPen")
                core += ItemRec(3089, "Czapka Rabadona", "35% bonus AP — obowiązkowy zawsze")
                core += ItemRec(3135, "Laska Próżni", "40% penetracji magicznej — vs MR")
                reasoning += "Standard mage: Shadowflame → Rabadon → Laska Próżni."
            }
        }

        if (ta.suppressionPresence) {
            sit += ItemRec(3139, "Scimitar Merkurego", "Jedyna ucieczka z supresji (Malzahar/Warwick/Skarner) — priorytet nad wszystkim")
            reasoning += "Supresja w składzie wroga — Scimitar to jedyna opcja, Zhonya nie pomoże."
        }
        if (ta.assassinCount >= 1 || ta.adThreat >= 3) {
            sit += ItemRec(3157, "Klepsydra Zhonya", "Aktywna nietykalność — ratuje przed assassinem/AD")
            reasoning += "Assassin/AD — Klepsydra Zhonya jest absolutnie konieczna."
        }
        if (ta.pokeCount >= 2 || ta.apThreat >= 2) {
            sit += ItemRec(3102, "Zasłona Banshee", "Blokuje jeden czar — vs CC lub poke AP")
            reasoning += "Dużo AP/poke — Zasłona Banshee absorbuje jeden cios."
        }
        if (ta.healingPresence) {
            sit += ItemRec(3165, "Morellonomikon", "Antyheal 40% — kup wcześnie vs heal comp")
            reasoning += "Leczenie u wrogów — Morellonomikon jako 2. item zamiast sytuacyjnego."
        }
        if (ta.shieldPresence) {
            reasoning += "Wróg ma tarcze — Shadowflame je przebija dodatkową penetracją."
        }
        if (!(ta.assassinCount >= 1 || ta.adThreat >= 3)) {
            sit += ItemRec(3157, "Klepsydra Zhonya", "Nietykalność po engage lub dla survivalu")
        }

        var keystone = if (isPoke) Keystones.arcaneComet else Keystones.electrocute
        if (ta.tankCount >= 3) keystone = Keystones.arcaneComet
        else if (isBurst && ta.assassinCount == 0) keystone = Keystones.electrocute
        val defSec = ta.assassinCount >= 1 || ta.adThreat >= 2
        val runes = RuneData(
            keystone = keystone,
            primaryPath = if (isPoke) Paths.sorcery else Paths.domination,
            secondaryPath = if (defSec) Paths.resolve else Paths.sorcery,
            primaryRunes = if (isPoke) SubRunes.sorcerySub else SubRunes.dominationSub,
            secondaryRunes = if (defSec) SubRunes.resolveSub.take(2) else SubRunes.sorcerySub.take(2),
            shards = listOf("AP Adaptacyjne", "AP Adaptacyjne", if (ta.assassinCount >= 1) "Armor" else "HP")
        )
        return BuildResult(core, boots, sit, runes, reasoning, ta)
    }

    private fun buildAssassin(ta: EnemyTeamBuildAnalysis, profile: ChampProfile): BuildResult {
        val reasoning = mutableListOf<String>()
        val core = mutableListOf<ItemRec>()
        val sit = mutableListOf<ItemRec>()
        val isAP = profile.damageType == DamageType.AP

        val boots = if (ta.heavyCC) {
            reasoning += "Dużo CC — Trzewiki Merkurego kluczowe żeby nie zostawać przypiętym po wskoku."
            ItemRec(3111, "Trzewiki Merkurego")
        } else {
            reasoning += if (isAP) "Buty Czarnoksiężnika — MagPen dla każdego czaru." else "Buty Lucidity — CDR by częściej używać czarów do burstu."
            if (isAP) ItemRec(3020, "Buty Czarnoksiężnika") else ItemRec(3158, "Buty Lucidity")
        }

        if (isAP) {
            core += ItemRec(4645, "Shadowflame", "Flat AP + MagPen — eksploduje squishies i przebija tarcze")
            core += ItemRec(3089, "Czapka Rabadona", "Mnoży AP o 35% — 2. item priorytet")
            core += ItemRec(3157, "Klepsydra Zhonya", "Nietykalność po wskoku — czas na cooldown")
            reasoning += "AP Assassin: Shadowflame → Rabadon → Zhonya — maksymalny burst + bezpieczeństwo po engage."
        } else {
            if (ta.shieldPresence) {
                core += ItemRec(6693, "Kieł Węża", "Redukuje tarcze o 60% — obowiązkowy gdy enemy ma shields")
                reasoning += "Wróg ma tarcze — Kieł Węża robi je prawie bezużytecznymi."
            }
            core += ItemRec(6691, "Ostrze Nocy", "Burst + pasywna tarcza vs czarów po wskoku w cel")
            if (ta.tankCount >= 2) {
                core += ItemRec(6694, "Żal Seryldy", "ArPen + spowolnienie — pozwala gonić i bić tanki")
                reasoning += "Tanki w składzie — Żal Seryldy daje ArPen i spowalnia cel."
            } else {
                core += ItemRec(3814, "Krawędź Nocy", "Blokuje jeden czar — tarcza vs mage/poke")
            }
            core += ItemRec(3142, "Widmo Jowisza", "Lethality + MS — przyspieszenie do celu")
            reasoning += "AD Assassin: Ostrze Nocy → ${if (ta.tankCount >= 2) "Żal Seryldy" else "Krawędź Nocy"} → Widmo Jowisza."
        }

        if (ta.suppressionPresence) {
            sit += ItemRec(3139, "Scimitar Merkurego", "Jedyna ucieczka z supresji przed wskoczeniem na cel — priorytet")
            reasoning += "Supresja — Scimitar pozwala wyjść z supresji i kontynuować burst."
        }
        if (ta.tankCount >= 2 && isAP) {
            sit += ItemRec(3135, "Laska Próżni", "40% MagPen — niezbędna gdy tanki zbierają MR")
            reasoning += "Tanki z MR — Laska Próżni obowiązkowa."
        }
        if (ta.healingPresence) {
            val ah = if (isAP) ItemRec(3165, "Morellonomikon", "Antyheal — ogranicza leczenie celu")
            else ItemRec(6693, "Kieł Węża", "Antyheal — ogranicza leczenie celu")
            sit += ah
            reasoning += "Leczenie u wrogów — antyheal jako priorytet sytuacyjny."
        }
        sit += ItemRec(3026, "Anioł Strażnik", "Drugie życie — gdy jedziesz ahead i wpadasz w teamfight")
        if (!isAP && !ta.shieldPresence) {
            sit += ItemRec(6693, "Kieł Węża", "Antyheal + redukuje tarcze — elastyczny pick")
        }

        val keystone = if (ta.squishyCount >= 3) Keystones.darkHarvest else Keystones.electrocute
        val secPath = when {
            ta.heavyCC -> Paths.resolve
            isAP -> Paths.sorcery
            else -> Paths.precision
        }
        val secRunes = when {
            ta.heavyCC -> SubRunes.resolveSub.take(2)
            isAP -> SubRunes.sorcerySub.take(2)
            else -> SubRunes.precision.take(2)
        }
        val adap = if (isAP) "AP Adaptacyjne" else "AD Adaptacyjne"
        val runes = RuneData(
            keystone = keystone,
            primaryPath = Paths.domination,
            secondaryPath = secPath,
            primaryRunes = SubRunes.dominationSub,
            secondaryRunes = secRunes,
            shards = listOf(adap, adap, if (ta.heavyCC) "Armor" else "HP")
        )
        return BuildResult(core, boots, sit, runes, reasoning, ta)
    }

    private fun buildFighter(ta: EnemyTeamBuildAnalysis, profile: ChampProfile): BuildResult {
        val reasoning = mutableListOf<String>()
        val core = mutableListOf<ItemRec>()
        val sit = mutableListOf<ItemRec>()
        val isAP = profile.damageType == DamageType.AP
        val hasMobility = "mobility" in profile.tags
        val hasBurst = "burst" in profile.tags

        val boots = when {
            ta.heavyCC || (ta.apThreat >= 2 && ta.assassinCount >= 1) -> {
                reasoning += if (ta.heavyCC) "Dużo CC — Trzewiki Merkurego dla tenacity." else "AP + assassini — Trzewiki Merkurego dla MR i tenacity."
                ItemRec(3111, "Trzewiki Merkurego")
            }
            isAP -> {
                reasoning += "AP fighter — Buty Czarnoksiężnika dla penetracji magicznej."
                ItemRec(3020, "Buty Czarnoksiężnika")
            }
            ta.apThreat >= 3 -> {
                reasoning += "Dużo AP — Trzewiki Merkurego dla MR i tenacity."
                ItemRec(3111, "Trzewiki Merkurego")
            }
            else -> {
                reasoning += "Płytowane Nagolenniki vs AD — zmniejszają obrażenia AA o 12%."
                ItemRec(3047, "Płytowane Nagolenniki")
            }
        }

        if (isAP) {
            if (hasBurst || hasMobility) {
                core += ItemRec(3100, "Kamień Lichów", "Proc AA po czarze — ogromne obrażenia dla AP melee fightera")
                core += ItemRec(3115, "Zęby Naszora", "AS + AP + on-hit — skaluje się z AA i czarami")
            } else {
                core += ItemRec(6653, "Udręka Liandry", "Obrażenia % HP — świetna gdy wróg tankuje lub zbiera HP")
                core += ItemRec(4637, "Demoniczne Objęcie", "Twardość + AP — idealne dla AP tanka/fightera")
            }
            core += ItemRec(3157, "Klepsydra Zhonya", "Aktywna nietykalność — kluczowa po wejściu w melee")
            reasoning += "AP Fighter: ${if (hasBurst) "Kamień Lichów + Zęby Naszora" else "Udręka Liandry + Demoniczne Objęcie"} + Zhonya."
        } else {
            when {
                ta.tankCount >= 2 -> {
                    core += ItemRec(3071, "Topór Czerni", "Redukuje pancerz 6x — konieczny vs 2+ tanki")
                    core += ItemRec(3153, "Ostrze Króla Ruin", "% aktualnego HP — najlepszy vs grube cele")
                    reasoning += "Dużo tanków — Topór Czerni (stackowany ArPen) + BORK (% HP) to core."
                }
                hasMobility && hasBurst -> {
                    core += ItemRec(6333, "Taniec Śmierci", "Opóźnia obrażenia + leczy — core przeżywalność")
                    core += ItemRec(3053, "Wzmocnienie Steraka", "Tarcza przy niskim HP — 2. linia obrony")
                    reasoning += "Skirmisher/mobilny: Taniec Śmierci + Tarcza Steraka — wchodzisz i wychodzisz z walki."
                }
                else -> {
                    core += ItemRec(3078, "Trójca Sił", "Proc po każdym czarze — świetna dla fighterów z niskim CD")
                    core += ItemRec(6333, "Taniec Śmierci", "Opóźnia obrażenia + leczy — niezbędne")
                    reasoning += "Standard bruiser: Trójca Sił + Taniec Śmierci — duże obrażenia i przeżywalność."
                }
            }
            if (core.none { it.id == 3053 }) {
                core += ItemRec(3053, "Wzmocnienie Steraka", "Tarcza przy niskim HP — chroni przed oneshot")
            }
        }

        if (ta.suppressionPresence) {
            sit += ItemRec(3139, "Scimitar Merkurego", "JEDYNA ucieczka z supresji (Malzahar/Warwick/Skarner) — kup zaraz po bucie")
            reasoning += "Supresja w składzie wroga — Scimitar Merkurego to jedyna możliwość wyjścia z supresji."
        }
        if (ta.apThreat >= 2) {
            sit += ItemRec(4401, "Siła Natury", "Ogromny MR wzrost w walce — priorytet vs AP")
            sit += ItemRec(3065, "Wisiorek Ducha", "MR + wzmacnia leczenie/tarcze")
            reasoning += "AP zagrożenie — Siła Natury lub Wisiorek Ducha dla MR."
        }
        if (ta.healingPresence && !isAP) {
            sit += ItemRec(3123, "Miecz Chempunka", "Grievous Wounds 60% na trafieniu — blokuje leczenie Aatrox/Sylas/itp")
            sit += ItemRec(3076, "Kolec Brambletu", "Antyheal przez AA — tańsza opcja vs heal comp")
            reasoning += "Leczenie u wrogów — Miecz Chempunka (full item) lub Kolec Brambletu (wczesna rush)."
        }
        if (ta.percentHPThreat) {
            sit += ItemRec(3143, "Omen Randuina", "Spowalnia AS + active — vs % HP damage (Vayne, Fiora)")
            reasoning += "Wróg ma % HP damage — Randuin spowalnia ich AS."
        }
        if (ta.assassinCount >= 1) {
            sit += ItemRec(3026, "Anioł Strażnik", "Drugie życie — vs assassinów celujących w ciebie")
        }
        if (ta.splitPushThreat && !hasMobility) {
            sit += ItemRec(3071, "Topór Czerni", "Szybsza rotacja i siła 1v1 — vs split-pusher")
            reasoning += "Wróg może splitować — Topór Czerni poprawia siłę 1v1."
        }

        val hasCC = "cc" in profile.tags
        val keystone = if (ta.tankCount == 0 && ta.squishyCount >= 3 && !hasCC) Keystones.pressTheAttack else Keystones.conqueror
        val adap = if (isAP) "AP Adaptacyjne" else "AD Adaptacyjne"
        val runes = RuneData(
            keystone = keystone,
            primaryPath = Paths.precision,
            secondaryPath = if (ta.apThreat >= 2) Paths.resolve else Paths.domination,
            primaryRunes = SubRunes.precision,
            secondaryRunes = if (ta.apThreat >= 2) SubRunes.resolveSub.take(2) else SubRunes.dominationSub.take(2),
            shards = listOf(adap, adap, "HP")
        )
        return BuildResult(core, boots, sit, runes, reasoning, ta)
    }

    private fun buildTank(ta: EnemyTeamBuildAnalysis, profile: ChampProfile): BuildResult {
        val reasoning = mutableListOf<String>()
        val core = mutableListOf<ItemRec>()
        val sit = mutableListOf<ItemRec>()

        val boots = if (ta.apThreat >= 3 || ta.heavyCC) {
            reasoning += if (ta.apThreat >= 3) "Dużo AP — Trzewiki Merkurego dla MR i tenacity." else "Wiele CC — Trzewiki Merkurego dla tenacity (ważne dla engage tanka)."
            ItemRec(3111, "Trzewiki Merkurego")
        } else {
            reasoning += "Płytowane Nagolenniki vs AD — zmniejszają obrażenia AA o 12%."
            ItemRec(3047, "Płytowane Nagolenniki")
        }

        when {
            ta.adThreat >= 3 && ta.apThreat <= 1 -> {
                core += ItemRec(3068, "Egida Słoneczna", "Pancerz + obrażenia obszarowe — core vs full AD")
                core += ItemRec(3075, "Cierniowa Zbroja", "Antyheal + odbicia od AA — must vs ADC/healer")
                core += ItemRec(3181, "Serce ze Stali", "HP skalujące z atakami — wysoki HP w late")
                reasoning += "Full AD skład — Egida + Cierniowa Zbroja blokują ADC i leczenie."
            }
            ta.apThreat >= 3 && ta.adThreat <= 1 -> {
                core += ItemRec(4401, "Siła Natury", "Ogromny MR rosnący w czasie — vs full AP")
                core += ItemRec(3001, "Maska Otchłani", "MR + wzmacnia obrażenia AP sojuszników")
                core += ItemRec(3068, "Egida Słoneczna", "Pancerz jako podstawa — tank potrzebuje obu statsów")
                reasoning += "Full AP skład — Siła Natury + Maska Otchłani dają gigantyczne MR."
            }
            else -> {
                core += ItemRec(3181, "Serce ze Stali", "HP skalujące z atakami — fundament każdego tanka")
                core += ItemRec(3068, "Egida Słoneczna", "Pancerz + obrażenia obszarowe — wszechstronny")
                core += ItemRec(3193, "Kamień Gargulca", "Aktywna redukcja obrażeń 60% — kluczowe przy engage")
                reasoning += "Mieszany skład — Serce ze Stali + Egida + Gargulec to solidny core."
            }
        }

        if (ta.healingPresence && core.none { it.id == 3075 }) {
            sit += ItemRec(3075, "Cierniowa Zbroja", "Antyheal przez AA + obrażenia zwrotne")
            reasoning += "Leczenie u wrogów — Cierniowa Zbroja redukuje je przez AA."
        }
        if (ta.percentHPThreat) {
            sit += ItemRec(3143, "Omen Randuina", "Spowolnienie AS + redukcja crit — vs Vayne/Fiora/Kog")
            sit += ItemRec(3110, "Zmrożone Serce", "Pancerz + CDR + spowalnia AS atakujących cię wrogów")
            reasoning += "Wróg ma % HP damage (Vayne/Fiora/Kog) — Randuin lub Frozen Heart zamiast czystego HP."
        }
        if (ta.apThreat >= 2 && core.none { it.id == 4401 }) {
            sit += ItemRec(4401, "Siła Natury", "MR rosnący w czasie walki — vs AP")
        }
        sit += ItemRec(3083, "Zbroja Warmoga", "Ogromny HP + regeneracja — finisher na max HP")
        if (!ta.percentHPThreat) {
            sit += ItemRec(3143, "Omen Randuina", "Active spowalnia AS wrogów — vs kryty i ADC")
        }

        val isEngage = "engage" in profile.tags
        val hasCC = "cc" in profile.tags
        val keystone = if (isEngage || hasCC) Keystones.aftershock else Keystones.graspOfTheUndying
        val secPath = when {
            ta.adThreat >= 3 -> Paths.precision
            ta.apThreat >= 3 -> Paths.sorcery
            else -> Paths.inspiration
        }
        val secRunes = when {
            ta.adThreat >= 3 -> SubRunes.precision.take(2)
            ta.apThreat >= 3 -> SubRunes.sorcerySub.take(2)
            else -> SubRunes.inspirationSub.take(2)
        }
        val runes = RuneData(
            keystone = keystone,
            primaryPath = Paths.resolve,
            secondaryPath = secPath,
            primaryRunes = SubRunes.resolveSub,
            secondaryRunes = secRunes,
            shards = listOf("HP", if (ta.adThreat >= ta.apThreat) "Armor" else "MR Magiczne", "HP")
        )
        return BuildResult(core, boots, sit, runes, reasoning, ta)
    }

    private fun buildSupport(championId: String, ta: EnemyTeamBuildAnalysis, profile: ChampProfile): BuildResult {
        val reasoning = mutableListOf<String>()
        val core = mutableListOf<ItemRec>()
        val sit = mutableListOf<ItemRec>()
        val isEngage = "engage" in profile.tags
        val isEnchanter = profile.hasHealing || championId in ENCHANTER_IDS
        val isPoke = "poke" in profile.tags

        val boots = when {
            ta.heavyCC && isEngage -> {
                reasoning += "Dużo CC i engage support — Trzewiki Merkurego dla tenacity."
                ItemRec(3111, "Trzewiki Merkurego")
            }
            ta.adThreat >= 3 && isEngage -> {
                reasoning += "Full AD — Nagolenniki dla engage tanka/supporta."
                ItemRec(3047, "Płytowane Nagolenniki")
            }
            else -> {
                reasoning += "Buty Lucidity — CDR skraca cooldowny czarów supporta."
                ItemRec(3158, "Buty Lucidity")
            }
        }

        when {
            isEngage -> {
                core += ItemRec(3190, "Amulet Żelaznego Słońca", "Tarcza obszarowa dla całej drużyny przy engage")
                core += ItemRec(3109, "Przysięga Rycerza", "Przekierowanie obrażeń do ciebie — chroni carry")
                core += ItemRec(2065, "Pieśń Shurelyi", "Sprint dla drużyny — przyspiesza engage lub ucieczkę")
                reasoning += "Engage support: Amulet + Przysięga + Shurelya — chroni drużynę i inicjuje walki."
            }
            isEnchanter -> {
                if (ta.adThreat >= 2) {
                    core += ItemRec(3504, "Kadzielnica Ardenta", "Wzmacnia AS ADC gdy go leczysz/tarczujesz")
                    core += ItemRec(3850, "Kij Wody Spływającej", "AP dla sojuszników — wzmacnia maga")
                    reasoning += "AD carries w drużynie — Ardent Censer + Staff of Flowing Water wzmacniają carries."
                } else {
                    core += ItemRec(3107, "Odkupienie", "Leczenie obszarowe przez ścianę — ratuje teamfight")
                    core += ItemRec(3190, "Amulet Żelaznego Słońca", "Tarcza obszarowa — wzmacnia każdego sojusznika")
                    reasoning += "Enchanter: Odkupienie + Amulet — leczenie i tarcze przez walki."
                }
                if (core.none { it.id == 3504 }) {
                    core += ItemRec(3504, "Kadzielnica Ardenta", "Kluczowy przedmiot enchantera — wzmacnia atakujących sojuszników")
                }
            }
            else -> {
                core += ItemRec(3190, "Amulet Żelaznego Słońca", "Tarcza obszarowa — wszechstronny support item")
                core += ItemRec(2065, "Pieśń Shurelyi", "Sprint dla drużyny — engage lub dezengagement")
                core += ItemRec(3107, "Odkupienie", "Leczenie obszarowe — ratuje teamfight zza ściany")
                reasoning += "Mage/poke support: Amulet + Shurelya + Odkupienie — kontrola i leczenie."
            }
        }

        if (ta.healingPresence) {
            sit += ItemRec(4010, "Miotacz Chemtech", "Antyheal w czarach — vs heal comp priorytet")
            reasoning += "Leczenie u wrogów — Miotacz Chemtech jest najlepszym supportowym antyheałem."
        }
        if (ta.heavyCC || ta.assassinCount >= 1) {
            sit += ItemRec(3222, "Błogosławieństwo Mikaela", "Aktywne usuwanie CC z sojusznika — ratuje carry")
            reasoning += "Dużo CC/assassini — Mikael czyści CC z carry w kluczowym momencie."
        }
        sit += ItemRec(3050, "Zbieżność Zeke", "Wzmacnia sojusznika przy kontakcie — vs burst comp")
        if (!ta.healingPresence && core.none { it.id == 3107 }) {
            sit += ItemRec(3107, "Odkupienie", "Leczenie przez ścianę — wszechstronny enchanter item")
        }

        val keystone = when {
            isEngage -> Keystones.aftershock
            ta.tankCount >= 3 -> Keystones.guardian
            isPoke && !profile.hasHealing -> Keystones.arcaneComet
            else -> Keystones.summonAery
        }
        val runes = RuneData(
            keystone = keystone,
            primaryPath = if (isEngage) Paths.resolve else Paths.sorcery,
            secondaryPath = if (ta.assassinCount >= 1) Paths.resolve else Paths.inspiration,
            primaryRunes = if (isEngage) SubRunes.resolveSub else SubRunes.sorcerySub,
            secondaryRunes = if (ta.assassinCount >= 1) SubRunes.resolveSub.take(2) else SubRunes.inspirationSub.take(2),
            shards = listOf("AP Adaptacyjne", "CDR", if (ta.adThreat >= 2) "Armor" else "HP")
        )
        return BuildResult(core, boots, sit, runes, reasoning, ta)
    }

    private fun getLaneOverrideClass(lane: OptimizerLane, profile: ChampProfile): ChampClass = when (lane) {
        OptimizerLane.TOP -> when (profile.champClass) {
            ChampClass.SUPPORT -> ChampClass.TANK
            ChampClass.MARKSMAN -> ChampClass.FIGHTER
            else -> profile.champClass
        }
        OptimizerLane.JUNGLE -> if (profile.champClass == ChampClass.SUPPORT) ChampClass.FIGHTER else profile.champClass
        OptimizerLane.MID -> profile.champClass
        OptimizerLane.ADC -> ChampClass.MARKSMAN
        OptimizerLane.SUPPORT -> ChampClass.SUPPORT
        OptimizerLane.AUTO -> profile.champClass
    }

    fun calculateBuild(
        myChampionId: String,
        enemies: List<String>,
        lane: OptimizerLane = OptimizerLane.AUTO
    ): BuildResult {
        val normChamp = ChampionCatalog.normalizeChampionId(myChampionId)
        val profile = getChampProfile(normChamp)
        val ta = analyzeEnemyTeam(enemies)
        val effectiveClass = if (lane == OptimizerLane.AUTO) profile.champClass else getLaneOverrideClass(lane, profile)

        return when (effectiveClass) {
            ChampClass.MARKSMAN -> buildMarksman(ta, profile)
            ChampClass.MAGE -> buildMage(ta, profile)
            ChampClass.ASSASSIN -> buildAssassin(ta, profile)
            ChampClass.FIGHTER -> buildFighter(ta, profile)
            ChampClass.TANK -> buildTank(ta, profile)
            ChampClass.SUPPORT -> buildSupport(normChamp, ta, profile)
        }
    }
}
