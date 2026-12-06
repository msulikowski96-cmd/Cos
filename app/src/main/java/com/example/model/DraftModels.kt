package com.example.model

enum class Role(val code: String, val label: String) {
    T("T", "Top"),
    J("J", "Jungle"),
    M("M", "Mid"),
    A("A", "ADC"),
    S("S", "Support");

    companion object {
        val ALL = listOf(T, J, M, A, S)
        fun fromCode(code: String): Role? = ALL.firstOrNull { it.code == code.uppercase() }
    }
}

enum class DmgType { AD, AP, MIX }

enum class StatKey {
    EARLY, MID, LATE, ENGAGE, PEEL, CC, POKE, FRONT, MOBILITY, SPLIT
}

data class ChampStats(
    val early: Int,
    val mid: Int,
    val late: Int,
    val engage: Int,
    val peel: Int,
    val cc: Int,
    val poke: Int,
    val front: Int,
    val mobility: Int,
    val split: Int
) {
    operator fun get(key: StatKey): Int = when (key) {
        StatKey.EARLY -> early
        StatKey.MID -> mid
        StatKey.LATE -> late
        StatKey.ENGAGE -> engage
        StatKey.PEEL -> peel
        StatKey.CC -> cc
        StatKey.POKE -> poke
        StatKey.FRONT -> front
        StatKey.MOBILITY -> mobility
        StatKey.SPLIT -> split
    }
}

data class RawChampion(
    val id: String,
    val key: Int,
    val name: String,
    val tags: List<String>,
    val range: Int,
    val magic: Int,
    val attack: Int
)

data class Champion(
    val id: String,
    val key: Int,
    val name: String,
    val roles: List<Role>,
    val dmg: DmgType,
    val stats: ChampStats,
    val estimated: Boolean
)

enum class Side(val labelPl: String) {
    BLUE("Niebieska"),
    RED("Czerwona")
}

data class Draft(
    val blue: List<String?> = listOf(null, null, null, null, null),
    val red: List<String?> = listOf(null, null, null, null, null),
    val blueBans: List<String?> = listOf(null, null, null, null, null),
    val redBans: List<String?> = listOf(null, null, null, null, null)
) {
    fun picksFor(side: Side): List<String?> = if (side == Side.BLUE) blue else red
    fun bansFor(side: Side): List<String?> = if (side == Side.BLUE) blueBans else redBans

    fun withPick(side: Side, slot: Int, champId: String?): Draft = if (side == Side.BLUE) {
        copy(blue = blue.toMutableList().also { it[slot] = champId })
    } else {
        copy(red = red.toMutableList().also { it[slot] = champId })
    }

    fun withBan(side: Side, slot: Int, champId: String?): Draft = if (side == Side.BLUE) {
        copy(blueBans = blueBans.toMutableList().also { it[slot] = champId })
    } else {
        copy(redBans = redBans.toMutableList().also { it[slot] = champId })
    }
}

enum class RadarKey(val statKey: StatKey, val label: String, val target: Double) {
    ENGAGE(StatKey.ENGAGE, "Inicjacja", 7.0),
    PEEL(StatKey.PEEL, "Ochrona", 6.0),
    CC(StatKey.CC, "Kontrola", 10.0),
    POKE(StatKey.POKE, "Poke", 6.0),
    FRONT(StatKey.FRONT, "Frontline", 6.0),
    MOBILITY(StatKey.MOBILITY, "Mobilność", 7.0),
    SPLIT(StatKey.SPLIT, "Split push", 5.0)
}

enum class ArchetypeId(val displayName: String, val winCon: String, val counter: String) {
    TEAMFIGHT(
        "Teamfight 5v5",
        "Grupujcie się przy obiektywach i wymuszajcie walki 5 na 5 — wasze AoE i CC wygrywa długie starcia.",
        "nie dawajcie im walki w zwartej grupie — rozdzielajcie mapę i łapcie pojedynczych graczy"
    ),
    DIVE(
        "Dive",
        "Wskakujcie razem na tylną linię wroga, zanim zdąży ustawić walkę. Tempo i wspólne wejście to klucz.",
        "trzymajcie się blisko carry, zostawiajcie CC na wchodzących i nie walczcie w otwartym terenie"
    ),
    POKE(
        "Poke i oblężenie",
        "Obijajcie wroga z dystansu przed obiektywem i oblegajcie wieże. Unikajcie walk, dopóki ich HP nie spadnie.",
        "wchodźcie szybko i zdecydowanie — każda sekunda czekania to ich darmowe obrażenia"
    ),
    PROTECT(
        "Ochrona carry",
        "Grajcie wokół jednego hiper-carry. Frontline i support trzymają wroga z dala, carry zadaje obrażenia.",
        "skupcie się na flankowaniu i zabiciu ich carry — bez niego skład traci obrażenia"
    ),
    PICK(
        "Łapanie (pick)",
        "Kontrolujcie wizję i łapcie pojedynczych graczy w dżungli. Każdy pick to darmowy obiektyw.",
        "poruszajcie się w grupach i nie wchodźcie do dżungli bez wizji"
    ),
    SPLIT(
        "Split push",
        "Najsilniejszy pojedynek wysyłajcie na boczną linię, reszta gra na czas przy obiektywach i wymienia się.",
        "wymuszajcie walki 5v4, gdy ich splitpusher jest daleko, albo wyślijcie na niego dwie osoby"
    )
}

data class ArchetypeScore(
    val id: ArchetypeId,
    val name: String,
    val score: Int,
    val winCon: String
)

enum class NoteTone { GOOD, WARN, BAD }

data class DraftNote(
    val tone: NoteTone,
    val title: String,
    val text: String
)

data class ScoreParts(
    val front: Double = 0.0,
    val engage: Double = 0.0,
    val cc: Double = 0.0,
    val peel: Double = 0.0,
    val dmg: Double = 0.0,
    val phase: Double = 0.0,
    val identity: Double = 0.0
)

data class TeamAnalysis(
    val champs: List<Champion>,
    val count: Int,
    val full: Map<StatKey, Double>,
    val earlyPhase: Double,
    val midPhase: Double,
    val latePhase: Double,
    val radar: Map<RadarKey, Int>,
    val adShare: Double,
    val apShare: Double,
    val archetypes: List<ArchetypeScore>,
    val parts: ScoreParts,
    val score: Int
)

data class EdgeNote(val side: Side, val text: String)

data class MatchupEdge(
    val value: Double,
    val notes: List<EdgeNote>
)

data class DraftResult(
    val blue: TeamAnalysis,
    val red: TeamAnalysis,
    val edge: MatchupEdge,
    val blueWin: Double
)

data class PowerWindow(
    val side: Side,
    val from: Int,
    val to: Int
)

data class PhasePlan(
    val phase: String,
    val label: String,
    val range: String,
    val state: String, // "ahead" | "even" | "behind"
    val text: String,
    val objective: String
)

data class PickSuggestion(
    val champ: Champion,
    val delta: Double,
    val reasons: List<String>,
    val inPool: Boolean
)

data class DraftCoachLaneTip(
    val role: String = "",
    val ally: String = "",
    val enemy: String = "",
    val tip: String = ""
)

data class DraftCoachThreat(
    val champion: String = "",
    val answer: String = ""
)

data class DraftCoachReport(
    val summary: String = "",
    val winCondition: String = "",
    val lanes: List<DraftCoachLaneTip> = emptyList(),
    val threats: List<DraftCoachThreat> = emptyList(),
    val teamfight: String = "",
    val powerSpikes: String = "",
    val firstMinutes: String = ""
)

data class LiveDraftConversion(
    val draft: Draft,
    val mySide: Side?,
    val myChampion: String?,
    val gameLength: Long,
    val queue: Long?
)
