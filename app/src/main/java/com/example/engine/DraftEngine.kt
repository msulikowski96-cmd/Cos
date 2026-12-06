package com.example.engine

import com.example.data.static.ChampionCatalog
import com.example.model.ArchetypeId
import com.example.model.ArchetypeScore
import com.example.model.Champion
import com.example.model.Draft
import com.example.model.DraftNote
import com.example.model.DraftResult
import com.example.model.EdgeNote
import com.example.model.LiveDraftConversion
import com.example.model.MatchupEdge
import com.example.model.NoteTone
import com.example.model.PhasePlan
import com.example.model.PickSuggestion
import com.example.model.PowerWindow
import com.example.model.RadarKey
import com.example.model.Role
import com.example.model.ScoreParts
import com.example.model.Side
import com.example.model.SpectatorGameDto
import com.example.model.StatKey
import com.example.model.TeamAnalysis
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object DraftEngine {

    private data class NormStat(val mean: Double, val sd: Double)

    private fun clamp(v: Double, lo: Double, hi: Double): Double = max(lo, min(hi, v))
    private fun clamp(v: Int, lo: Int, hi: Int): Int = max(lo, min(hi, v))

    private fun archetypeRaw(a: Map<StatKey, Double>): Map<ArchetypeId, Double> {
        fun g(k: StatKey) = a[k] ?: 0.0
        return mapOf(
            ArchetypeId.TEAMFIGHT to g(StatKey.ENGAGE) + g(StatKey.CC) + g(StatKey.FRONT) * 0.7,
            ArchetypeId.DIVE to g(StatKey.ENGAGE) + g(StatKey.MOBILITY) + (g(StatKey.EARLY) + g(StatKey.MID)) / 2.0,
            ArchetypeId.POKE to g(StatKey.POKE) * 1.5 + g(StatKey.PEEL) * 0.5 + g(StatKey.CC) * 0.3,
            ArchetypeId.PROTECT to g(StatKey.PEEL) * 1.2 + g(StatKey.LATE) + g(StatKey.FRONT) * 0.5,
            ArchetypeId.PICK to g(StatKey.CC) + g(StatKey.MOBILITY) + g(StatKey.EARLY) * 0.5,
            ArchetypeId.SPLIT to g(StatKey.SPLIT) * 1.6 + g(StatKey.MOBILITY) * 0.6 + g(StatKey.LATE) * 0.3
        )
    }

    /** Mulberry32 deterministic PRNG matching JS seeded(seed). */
    fun seeded(initialSeed: Int): () -> Double {
        var seed = initialSeed
        return {
            seed += 0x6d2b79f5
            var t = (seed xor (seed ushr 15)) * (1 or seed)
            t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
            val u = (t xor (t ushr 14)).toLong() and 0xffffffffL
            u.toDouble() / 4294967296.0
        }
    }

    private val ARCH_NORM: Map<ArchetypeId, NormStat> by lazy {
        val rng = seeded(1337)
        val ids = ArchetypeId.entries
        val samples = ids.associateWith { mutableListOf<Double>() }
        val byRole = Role.ALL.map { r -> ChampionCatalog.CHAMPIONS.filter { it.roles.firstOrNull() == r } }

        for (n in 0 until 2000) {
            val team = byRole.map { pool -> pool[floor(rng() * pool.size).toInt().coerceIn(0, pool.lastIndex)] }
            val avg = StatKey.entries.associateWith { k ->
                team.sumOf { it.stats[k] } / 5.0
            }
            val raw = archetypeRaw(avg)
            ids.forEach { id -> samples[id]!!.add(raw[id] ?: 0.0) }
        }

        ids.associateWith { id ->
            val xs = samples[id]!!
            val mean = xs.sum() / xs.size
            val sdRaw = sqrt(xs.sumOf { (it - mean) * (it - mean) } / xs.size)
            NormStat(mean = mean, sd = if (sdRaw == 0.0) 1.0 else sdRaw)
        }
    }

    private fun archetypeScore(id: ArchetypeId, raw: Double): Int {
        val norm = ARCH_NORM[id] ?: return 50
        return clamp((50.0 + ((raw - norm.mean) / norm.sd) * 15.0).roundToInt(), 5, 99)
    }

    private fun need(v: Double, low: Double, high: Double, penalty: Double, bonus: Double): Double {
        if (v <= low) return -penalty
        if (v >= high) return bonus
        val t = (v - low) / (high - low)
        return -penalty + t * (penalty + bonus)
    }

    fun analyzeTeam(slots: List<String?>): TeamAnalysis {
        val champs = slots.filterNotNull().mapNotNull { ChampionCatalog.CHAMP_BY_ID[it] }
        val count = champs.size
        val sum = StatKey.entries.associateWith { 0.0 }.toMutableMap()
        var ad = 0.0
        var ap = 0.0

        for (c in champs) {
            for (k in StatKey.entries) {
                sum[k] = (sum[k] ?: 0.0) + c.stats[k]
            }
            when (c.dmg) {
                com.example.model.DmgType.AD -> ad += 1.0
                com.example.model.DmgType.AP -> ap += 1.0
                com.example.model.DmgType.MIX -> {
                    ad += 0.5
                    ap += 0.5
                }
            }
        }

        val scale = if (count > 0) 5.0 / count else 0.0
        val full = StatKey.entries.associateWith { k -> (sum[k] ?: 0.0) * scale }
        val avg = StatKey.entries.associateWith { k -> if (count > 0) (sum[k] ?: 0.0) / count else 0.0 }

        val radar = RadarKey.entries.associateWith { rk ->
            if (count > 0) clamp((((full[rk.statKey] ?: 0.0) / rk.target) * 70.0).roundToInt(), 0, 100) else 0
        }

        val adShare = if (count > 0) ad / count else 0.5
        val apShare = if (count > 0) ap / count else 0.5
        val earlyPhase = avg[StatKey.EARLY] ?: 0.0
        val midPhase = avg[StatKey.MID] ?: 0.0
        val latePhase = avg[StatKey.LATE] ?: 0.0

        val raw = archetypeRaw(avg)
        val archetypes = raw.entries.map { (id, v) ->
            ArchetypeScore(
                id = id,
                name = id.displayName,
                score = if (count > 0) archetypeScore(id, v) else 0,
                winCon = id.winCon
            )
        }.sortedByDescending { it.score }

        val minShare = min(adShare, apShare)
        val bestPhase = max(earlyPhase, max(midPhase, latePhase))
        val worstPhase = min(earlyPhase, min(midPhase, latePhase))
        val style = if ((archetypes.firstOrNull()?.score ?: 0) >= 75) archetypes.first().id else null
        fun soft(vararg ids: ArchetypeId): Double = if (style != null && style in ids) 0.5 else 1.0

        val parts = if (count > 0) {
            ScoreParts(
                front = need(full[StatKey.FRONT] ?: 0.0, 2.0, 5.0, 12.0 * soft(ArchetypeId.POKE, ArchetypeId.PROTECT), 6.0),
                engage = need(full[StatKey.ENGAGE] ?: 0.0, 3.0, 6.0, 8.0 * soft(ArchetypeId.POKE, ArchetypeId.SPLIT, ArchetypeId.PROTECT), 6.0),
                cc = need(full[StatKey.CC] ?: 0.0, 5.0, 9.0, 8.0 * soft(ArchetypeId.POKE, ArchetypeId.SPLIT), 5.0),
                peel = need(full[StatKey.PEEL] ?: 0.0, 2.0, 5.0, 5.0 * soft(ArchetypeId.DIVE, ArchetypeId.SPLIT), 4.0),
                dmg = need(minShare, 0.12, 0.30, 12.0, 6.0),
                phase = (if (bestPhase >= 2.4) 4.0 else 0.0) + (if (bestPhase < 2.0) -6.0 else 0.0) + (if (worstPhase < 1.2) -3.0 else 0.0),
                identity = clamp(((archetypes.firstOrNull()?.score ?: 0) - 70) * 0.3, -3.0, 8.0)
            )
        } else {
            ScoreParts()
        }

        val total = parts.front + parts.engage + parts.cc + parts.peel + parts.dmg + parts.phase + parts.identity
        val score = if (count > 0) clamp((48.0 + total * 0.9).roundToInt(), 10, 96) else 0

        return TeamAnalysis(
            champs = champs,
            count = count,
            full = full,
            earlyPhase = earlyPhase,
            midPhase = midPhase,
            latePhase = latePhase,
            radar = radar,
            adShare = adShare,
            apShare = apShare,
            archetypes = archetypes,
            parts = parts,
            score = score
        )
    }

    fun matchup(blue: TeamAnalysis, red: TeamAnalysis): MatchupEdge {
        val notes = mutableListOf<EdgeNote>()
        var value = 0.0
        if (blue.count == 0 || red.count == 0) return MatchupEdge(value, notes)

        fun pair(us: TeamAnalysis, them: TeamAnalysis, side: Side, sign: Double) {
            val other = if (side == Side.BLUE) Side.RED else Side.BLUE
            if ((them.full[StatKey.ENGAGE] ?: 0.0) >= 7.0 && (us.full[StatKey.PEEL] ?: 0.0) <= 3.0) {
                value -= 5.0 * sign
                notes.add(EdgeNote(other, "silna inicjacja trafia na skład bez ochrony"))
            }
            if ((us.full[StatKey.POKE] ?: 0.0) >= 7.0 && (them.full[StatKey.ENGAGE] ?: 0.0) <= 4.0) {
                value += 5.0 * sign
                notes.add(EdgeNote(side, "poke bez kary — rywal nie ma czym wejść w walkę"))
            }
            if (min(them.adShare, them.apShare) < 0.15 && them.count >= 3) {
                value += 4.0 * sign
                val dom = if (them.adShare > them.apShare) "AD" else "AP"
                notes.add(EdgeNote(side, "rywal ma jednolite obrażenia ($dom) — łatwo się obłożyć"))
            }
            if ((us.full[StatKey.CC] ?: 0.0) >= 10.0 && (them.full[StatKey.MOBILITY] ?: 0.0) >= 9.0) {
                value += 2.0 * sign
                notes.add(EdgeNote(side, "dużo CC na mobilnych przeciwników"))
            }
            if ((us.full[StatKey.SPLIT] ?: 0.0) >= 7.0 && (them.full[StatKey.MOBILITY] ?: 0.0) <= 4.0) {
                value += 2.0 * sign
                notes.add(EdgeNote(side, "split push na skład, który wolno reaguje na bocznych liniach"))
            }
        }

        pair(blue, red, Side.BLUE, 1.0)
        pair(red, blue, Side.RED, -1.0)
        return MatchupEdge(value, notes)
    }

    fun analyzeDraft(draft: Draft): DraftResult {
        val blue = analyzeTeam(draft.blue)
        val red = analyzeTeam(draft.red)
        val edge = matchup(blue, red)
        val blueWin = if (blue.count > 0 && red.count > 0) {
            val x = (blue.score - red.score).toDouble() + edge.value
            clamp(1.0 / (1.0 + exp(-x / 28.0)), 0.25, 0.75)
        } else {
            0.5
        }
        return DraftResult(blue, red, edge, blueWin)
    }

    fun championPower(c: Champion, minute: Int): Double {
        val pts = listOf(
            0 to c.stats.early.toDouble(),
            8 to c.stats.early.toDouble(),
            20 to c.stats.mid.toDouble(),
            32 to c.stats.late.toDouble(),
            45 to c.stats.late.toDouble()
        )
        for (i in 0 until pts.size - 1) {
            val (t0, v0) = pts[i]
            val (t1, v1) = pts[i + 1]
            if (minute <= t1) {
                val t = (minute - t0).toDouble() / (t1 - t0).toDouble()
                val s = (1.0 - cos(PI * t)) / 2.0
                return v0 + (v1 - v0) * s
            }
        }
        return c.stats.late.toDouble()
    }

    fun teamCurve(team: TeamAnalysis, minutes: Int = 40): List<Double> =
        (0..minutes).map { m ->
            if (team.count > 0) team.champs.sumOf { championPower(it, m) } / team.count else 0.0
        }

    fun powerWindows(blue: List<Double>, red: List<Double>, threshold: Double = 0.2): List<PowerWindow> {
        val out = mutableListOf<PowerWindow>()
        var curSide: Side? = null
        var curFrom = 0
        var curTo = 0
        val len = min(blue.size, red.size)
        for (m in 0 until len) {
            val d = blue[m] - red[m]
            val side: Side? = when {
                d > threshold -> Side.BLUE
                d < -threshold -> Side.RED
                else -> null
            }
            if (side != null && curSide == side) {
                curTo = m
            } else {
                if (curSide != null) out.add(PowerWindow(curSide, curFrom, curTo))
                curSide = side
                curFrom = m
                curTo = m
            }
        }
        if (curSide != null) out.add(PowerWindow(curSide, curFrom, curTo))
        return out.filter { it.to - it.from >= 2 }
    }

    fun teamNotes(us: TeamAnalysis, them: TeamAnalysis): List<DraftNote> {
        val n = mutableListOf<DraftNote>()
        if (us.count < 2) return n
        val minShare = min(us.adShare, us.apShare)
        val heavy = if (us.adShare > us.apShare) "AD" else "AP"

        if (minShare < 0.12 && us.count >= 3) {
            val armorOrMr = if (heavy == "AD") "pancerz" else "odporność na magię"
            val pickOpp = if (heavy == "AD") "AP" else "AD"
            n.add(
                DraftNote(
                    NoteTone.BAD,
                    "Prawie same obrażenia $heavy",
                    "Rywal kupi $armorOrMr i wasze obrażenia spadną. Rozważ pick $pickOpp."
                )
            )
        } else if (minShare >= 0.30) {
            n.add(
                DraftNote(
                    NoteTone.GOOD,
                    "Zbalansowane obrażenia",
                    "Mieszanka AD i AP — rywal nie obłoży się jednym typem odporności."
                )
            )
        }

        val front = us.full[StatKey.FRONT] ?: 0.0
        if (front <= 2.0 && us.count >= 3) {
            n.add(DraftNote(NoteTone.BAD, "Brak frontline'u", "Nikt nie przyjmie obrażeń w walce. Carry będą pierwszym celem."))
        } else if (front >= 6.0) {
            n.add(DraftNote(NoteTone.GOOD, "Solidny frontline", "Macie kim przyjmować obrażenia — możecie walczyć długo."))
        }

        val engage = us.full[StatKey.ENGAGE] ?: 0.0
        if (engage <= 3.0 && us.count >= 3) {
            n.add(DraftNote(NoteTone.WARN, "Słaba inicjacja", "Trudno wam będzie zacząć walkę na własnych warunkach. Grajcie na kontrę i poke."))
        } else if (engage >= 8.0) {
            n.add(DraftNote(NoteTone.GOOD, "Mocna inicjacja", "Wy decydujecie, kiedy zaczyna się walka."))
        }

        val cc = us.full[StatKey.CC] ?: 0.0
        if (cc <= 5.0 && us.count >= 3) {
            n.add(DraftNote(NoteTone.WARN, "Mało kontroli tłumu", "Mobilni przeciwnicy będą trudni do złapania."))
        } else if (cc >= 11.0) {
            n.add(DraftNote(NoteTone.GOOD, "Dużo CC", "Każdy złapany przeciwnik to praktycznie pewne zabójstwo."))
        }

        val peel = us.full[StatKey.PEEL] ?: 0.0
        if ((them.full[StatKey.ENGAGE] ?: 0.0) >= 7.0 && peel <= 3.0) {
            n.add(
                DraftNote(
                    NoteTone.BAD,
                    "Carry bez ochrony",
                    "Rywal ma mocne wejście, a wy nie macie czym go odepchnąć. Rozważ supporta z peelem albo Zhonyę/Stoper."
                )
            )
        } else if (peel >= 7.0) {
            n.add(DraftNote(NoteTone.GOOD, "Świetny peel", "Wasza tylna linia jest dobrze chroniona przed dive'em."))
        }

        if (us.latePhase < 1.7 && them.latePhase - us.latePhase > 0.3) {
            n.add(DraftNote(NoteTone.WARN, "Słabsza końcówka", "Rywal skaluje lepiej. Celujcie w zakończenie gry przed 30. minutą."))
        }
        if (us.earlyPhase >= 2.4) {
            n.add(DraftNote(NoteTone.GOOD, "Agresywny start", "Wasz skład jest groźny od pierwszych minut — wykorzystajcie to."))
        }
        if ((us.full[StatKey.MOBILITY] ?: 0.0) <= 3.0 && us.count >= 4) {
            n.add(DraftNote(NoteTone.WARN, "Niska mobilność", "Łatwo was złapać na rotacji. Pilnujcie wizji."))
        }
        return n
    }

    fun gamePlan(us: TeamAnalysis, them: TeamAnalysis): List<PhasePlan> {
        val style = us.archetypes.firstOrNull()?.id
        val theirStyle = them.archetypes.firstOrNull()?.id
        fun st(d: Double) = when {
            d > 0.25 -> "ahead"
            d < -0.25 -> "behind"
            else -> "even"
        }

        val e = st(us.earlyPhase - them.earlyPhase)
        val m = st(us.midPhase - them.midPhase)
        val l = st(us.latePhase - them.latePhase)

        val earlyText = when (e) {
            "ahead" -> "Jesteście silniejsi na starcie. Grajcie agresywnie na liniach, rozważcie inwazję i ganki na linię z najlepszym priorytetem."
            "behind" -> "Rywal jest silniejszy na początku. Unikajcie wymian, oddawajcie niewygodne obiektywy i farmcie pod wieżą."
            else -> "Wyrównany start. Grajcie bezpiecznie, zbierajcie farmę i reagujcie na ruchy junglera rywala."
        }
        val midText = when (m) {
            "ahead" -> "Wasze okno mocy. Grupujcie się wcześniej przy smokach i Heroldzie i wymuszajcie walki."
            "behind" -> "Rywal ma przewagę. Wymieniajcie obiektywy po przeciwnej stronie mapy zamiast walczyć w ich warunkach."
            else -> "Wyrównana faza. O wyniku zdecyduje wizja i przygotowanie obiektywów 30–60 s przed ich pojawieniem się."
        }
        val lateText = when (l) {
            "ahead" -> "Skalujecie lepiej. Nie ryzykujcie — każda wyrównana walka po 30. minucie działa na waszą korzyść."
            "behind" -> "Rywal jest groźniejszy w końcówce. Zamieńcie przewagę na wieże i Barona, zanim ich carry dokończą buildy."
            else -> "Późna gra wyrównana. Jeden błąd przy Baronie może zakończyć mecz — grajcie z wizją i cierpliwie."
        }

        val styleTip = style?.let {
            val wc = it.winCon.replaceFirstChar { ch -> ch.lowercase() }
            " Styl: ${it.displayName.lowercase()} — $wc"
        } ?: ""
        val counterTip = theirStyle?.let {
            " Przeciw ich stylowi (${it.displayName.lowercase()}): ${it.counter}."
        } ?: ""

        return listOf(
            PhasePlan(
                phase = "early",
                label = "Wczesna gra",
                range = "0–14 min",
                state = e,
                text = earlyText,
                objective = if (e == "behind") "Larwy Otchłani tylko przy przewadze na mapie" else "Larwy Otchłani i pierwszy smok"
            ),
            PhasePlan(
                phase = "mid",
                label = "Środek gry",
                range = "14–25 min",
                state = m,
                text = midText + styleTip,
                objective = if (m == "behind") "Wymiany obiektywów, wieże po drugiej stronie" else "Smoki, Herold, wieże zewnętrzne"
            ),
            PhasePlan(
                phase = "late",
                label = "Końcówka",
                range = "25+ min",
                state = l,
                text = lateText + counterTip,
                objective = "Baron, Dusza Smoka, Starszy Smok"
            )
        )
    }

    fun taken(d: Draft): Set<String> =
        (d.blue + d.red + d.blueBans + d.redBans).filterNotNull().toSet()

    private fun strongestTrait(c: Champion): String {
        val traitLabels = listOf(
            StatKey.LATE to "silna końcówka",
            StatKey.EARLY to "mocny start",
            StatKey.ENGAGE to "inicjacja",
            StatKey.PEEL to "ochrona",
            StatKey.CC to "kontrola tłumu",
            StatKey.POKE to "poke",
            StatKey.FRONT to "wytrzymałość",
            StatKey.MOBILITY to "mobilność",
            StatKey.SPLIT to "split push"
        )
        return traitLabels.maxByOrNull { (k, _) -> c.stats[k] }?.second ?: "pasuje do składu"
    }

    fun suggest(
        d: Draft,
        side: Side,
        slot: Int,
        limit: Int = 6,
        pool: Map<String, Int>? = null
    ): List<PickSuggestion> {
        val role = Role.ALL[slot]
        val used = taken(d)
        val ours = d.picksFor(side)
        val enemy = analyzeTeam(if (side == Side.BLUE) d.red else d.blue)
        val base = analyzeTeam(ours)
        val sign = if (side == Side.BLUE) 1.0 else -1.0
        val baseEdge = if (enemy.count > 0) {
            matchup(if (side == Side.BLUE) base else enemy, if (side == Side.BLUE) enemy else base).value * sign
        } else 0.0

        val out = mutableListOf<PickSuggestion>()
        for (c in ChampionCatalog.CHAMPIONS) {
            if (role !in c.roles || c.id in used) continue
            val slots = ours.toMutableList().also { it[slot] = c.id }
            val t = analyzeTeam(slots)
            val edge = if (enemy.count > 0) {
                matchup(if (side == Side.BLUE) t else enemy, if (side == Side.BLUE) enemy else t).value * sign
            } else 0.0
            val mainRole = if (c.roles.firstOrNull() == role) 1.5 else 0.0
            val rank = pool?.get(c.id)
            val inPool = rank != null
            val comfort = when {
                rank == null -> 0.0
                rank < 5 -> 6.0
                rank < 15 -> 4.0
                else -> 2.0
            }
            val delta = (t.score - base.score) + (edge - baseEdge) + mainRole + comfort

            val partDiffs = listOf(
                "dodaje frontline" to (t.parts.front - base.parts.front),
                "daje inicjację" to (t.parts.engage - base.parts.engage),
                "więcej CC" to (t.parts.cc - base.parts.cc),
                "chroni carry" to (t.parts.peel - base.parts.peel),
                "balansuje obrażenia" to (t.parts.dmg - base.parts.dmg),
                "wzmacnia okno mocy" to (t.parts.phase - base.parts.phase),
                "wyostrza styl składu" to (t.parts.identity - base.parts.identity)
            )
            val gains = partDiffs
                .filter { it.second > 1.2 }
                .sortedByDescending { it.second }
                .map { it.first }
                .toMutableList()
            if (edge - baseEdge >= 2.0) gains.add(0, "dobry na ich skład")
            if (inPool) gains.add(0, "twoja pula")
            if (gains.isEmpty()) gains.add(strongestTrait(c))

            out.add(
                PickSuggestion(
                    champ = c,
                    delta = delta,
                    reasons = gains.take(if (inPool) 3 else 2),
                    inPool = inPool
                )
            )
        }
        return out.sortedByDescending { it.delta }.take(limit)
    }

    fun randomDraft(rng: () -> Double = { Math.random() }): Draft {
        val used = mutableSetOf<String>()
        fun pick(role: Role): String {
            val pool = ChampionCatalog.CHAMPIONS.filter { it.roles.firstOrNull() == role && it.id !in used }
            val chosen = pool[floor(rng() * pool.size).toInt().coerceIn(0, pool.lastIndex)]
            used.add(chosen.id)
            return chosen.id
        }
        val blue = Role.ALL.map { pick(it) }
        val red = Role.ALL.map { pick(it) }
        return Draft(blue = blue, red = red)
    }

    // --- Coach prompt builder (used by Gemini Draft Coach) ---

    private val PHASE_WORDS = listOf("słaby", "przeciętny", "mocny", "bardzo mocny")
    private val TRAITS_LIST = listOf(
        StatKey.ENGAGE to "inicjacja",
        StatKey.PEEL to "ochrona",
        StatKey.CC to "kontrola tłumu",
        StatKey.POKE to "poke",
        StatKey.FRONT to "wytrzymałość",
        StatKey.MOBILITY to "mobilność",
        StatKey.SPLIT to "split push"
    )

    fun champFacts(id: String): String {
        val c = ChampionCatalog.CHAMP_BY_ID[id] ?: return ""
        val s = c.stats
        val strong = TRAITS_LIST.filter { (k, _) -> s[k] >= 2 }.map { (k, l) -> "$l ${s[k]}/3" }
        val weak = TRAITS_LIST.filter { (k, _) -> s[k] == 0 }.map { (_, l) -> l }
        val weakStr = if (weak.isNotEmpty()) "; brak: ${weak.joinToString(", ")}" else ""
        return "${c.name} (${c.dmg.name}): early ${PHASE_WORDS.getOrElse(s.early) { "przeciętny" }}, " +
            "mid ${PHASE_WORDS.getOrElse(s.mid) { "przeciętny" }}, " +
            "late ${PHASE_WORDS.getOrElse(s.late) { "przeciętny" }}; " +
            "mocne: ${strong.joinToString(", ").ifEmpty { "brak wyróżników" }}$weakStr"
    }

    fun buildCoachPrompt(d: Draft, mySide: Side, myChampion: String? = null): Pair<String, String> {
        fun nameOf(id: String?) = if (id != null) (ChampionCatalog.CHAMP_BY_ID[id]?.name ?: id) else "—"
        val r = analyzeDraft(d)
        val me = if (mySide == Side.BLUE) r.blue else r.red
        val them = if (mySide == Side.BLUE) r.red else r.blue
        val ours = d.picksFor(mySide)
        val theirs = d.picksFor(if (mySide == Side.BLUE) Side.RED else Side.BLUE)
        val win = ((if (mySide == Side.BLUE) r.blueWin else 1.0 - r.blueWin) * 100.0).roundToInt()

        val lanes = Role.ALL.mapIndexed { i, role ->
            "- ${role.label}: ${nameOf(ours.getOrNull(i))} vs ${nameOf(theirs.getOrNull(i))}"
        }.joinToString("\n")

        fun notesText(t: TeamAnalysis, o: TeamAnalysis) =
            teamNotes(t, o).joinToString("; ") { it.title }.ifEmpty { "brak" }

        val plan = gamePlan(me, them).joinToString(", ") { p ->
            val stLabel = when (p.state) {
                "ahead" -> "przewaga"
                "behind" -> "rywal silniejszy"
                else -> "wyrównanie"
            }
            "${p.label}: $stLabel"
        }

        val system = """Jesteś doświadczonym trenerem League of Legends (poziom Challenger, analityk drużyn zawodowych).
Piszesz po polsku, konkretnie i praktycznie, językiem graczy (np. "all-in", "wave management", "peel", "split push").
Analizujesz WYŁĄCZNIE draft, który dostajesz. Nie wymyślaj statystyk, procentów ani nazw przedmiotów, których nie jesteś pewien.
Opisuj umiejętność championa tylko wtedy, gdy jesteś pewien, jak działa — w przeciwnym razie pisz o pozycjonowaniu, timingach, falach minionów i celach na mapie.
Nie używaj liter klawiszy (Q/W/E/R), jeśli nie masz pewności, która umiejętność to która — pisz wtedy "ultimate", "doskok", "tarcza" itp.
Poziomy zapisuj jako "lvl 6", minuty jako "10. minuta". Profile championów w danych są sprawdzone — nie przeczą im.
Odpowiadasz wyłącznie poprawnym JSON-em, bez komentarzy i bez bloków kodu."""

        val myChampLabel = if (!myChampion.isNullOrBlank()) ", gram ${nameOf(myChampion)}" else ""
        val bansList = (d.blueBans + d.redBans).filterNotNull().map(::nameOf).joinToString(", ").ifEmpty { "brak" }

        val user = """Draft (moja drużyna to ${if (mySide == Side.BLUE) "niebiescy" else "czerwoni"}$myChampLabel):
MOJA DRUŻYNA: ${ours.filterNotNull().joinToString(", ", transform = ::nameOf)}
PRZECIWNICY: ${theirs.filterNotNull().joinToString(", ", transform = ::nameOf)}
Uwaga: "chroń", "peeluj", "graj wokół" dotyczy tylko championów z MOJEJ DRUŻYNY; "threats" to wyłącznie PRZECIWNICY.

Linia po linii (mój champion vs przeciwnik):
$lanes
Profile championów (skala 0–3, z bazy Nexus Draft):
${ours.filterNotNull().joinToString("\n") { "- [MOJA DRUŻYNA] ${champFacts(it)}" }}
${theirs.filterNotNull().joinToString("\n") { "- [PRZECIWNIK] ${champFacts(it)}" }}

Bany: $bansList

Wyniki algorytmu (traktuj jako wskazówkę):
- Szansa mojej drużyny z samego draftu: $win%
- Styl mojej drużyny: ${me.archetypes.firstOrNull()?.name ?: "?"}; styl rywala: ${them.archetypes.firstOrNull()?.name ?: "?"}
- Obrażenia: my ${(me.adShare * 100).roundToInt()}% AD / ${(me.apShare * 100).roundToInt()}% AP, rywal ${(them.adShare * 100).roundToInt()}% AD / ${(them.apShare * 100).roundToInt()}% AP
- Fazy gry (my względem rywala): $plan
- Nasze cechy: ${notesText(me, them)}
- Cechy rywala: ${notesText(them, me)}"""

        return system to user
    }

    // --- Live Game -> Draft role assignment (120 permutations) ---

    private const val SMITE_ID = 11

    private val PERMS_5: List<IntArray> by lazy {
        val res = mutableListOf<IntArray>()
        fun permute(arr: IntArray, k: Int) {
            if (k == arr.size) {
                res.add(arr.copyOf())
                return
            }
            for (i in k until arr.size) {
                val tmp = arr[i]; arr[i] = arr[k]; arr[k] = tmp
                permute(arr, k + 1)
                arr[k] = arr[i]; arr[i] = tmp
            }
        }
        permute(intArrayOf(0, 1, 2, 3, 4), 0)
        res
    }

    private fun fit(id: String, roleIdx: Int, smite: Boolean): Int {
        val c = ChampionCatalog.CHAMP_BY_ID[id]
        val role = Role.ALL[roleIdx]
        var s = 0
        if (c != null) {
            s = when (c.roles.indexOf(role)) {
                0 -> 10
                1 -> 6
                2 -> 4
                else -> 0
            }
        }
        if (role == Role.J) {
            s += if (smite) 25 else -25
        }
        return s
    }

    fun assignRoles(champs: List<Pair<String, Boolean>>): List<String?> {
        val list = champs.take(5).toMutableList()
        while (list.size < 5) list.add("" to false)

        var best = PERMS_5[0]
        var bestScore = Int.MIN_VALUE
        for (p in PERMS_5) {
            var score = 0
            for (i in 0 until 5) {
                val (id, smite) = list[i]
                if (id.isNotEmpty()) score += fit(id, p[i], smite)
            }
            if (score > bestScore) {
                bestScore = score
                best = p
            }
        }
        val slots = arrayOfNulls<String>(5)
        for (i in 0 until 5) {
            val (id, _) = list[i]
            if (id.isNotEmpty()) slots[best[i]] = id
        }
        return slots.toList()
    }

    fun liveGameToDraft(game: SpectatorGameDto, myPuuid: String? = null): LiveDraftConversion {
        var blue = listOf<String?>(null, null, null, null, null)
        var red = listOf<String?>(null, null, null, null, null)
        var blueBans = listOf<String?>(null, null, null, null, null)
        var redBans = listOf<String?>(null, null, null, null, null)
        var mySide: Side? = null
        var myChampion: String? = null

        for ((teamId, side) in listOf(100 to Side.BLUE, 200 to Side.RED)) {
            val players = game.participants.filter { it.teamId == teamId }
            val mapped = players.mapNotNull { p ->
                val id = ChampionCatalog.CHAMP_ID_BY_KEY[p.championId] ?: return@mapNotNull null
                val smite = p.spell1Id == SMITE_ID || p.spell2Id == SMITE_ID
                Triple(id, smite, p.puuid)
            }
            val assigned = assignRoles(mapped.map { it.first to it.second })
            if (side == Side.BLUE) blue = assigned else red = assigned

            if (!myPuuid.isNullOrEmpty()) {
                val me = mapped.firstOrNull { it.third == myPuuid }
                if (me != null) {
                    mySide = side
                    myChampion = me.first
                }
            }

            val bans = game.bannedChampions
                .filter { it.teamId == teamId }
                .sortedBy { it.pickTurn }
                .mapNotNull { ChampionCatalog.CHAMP_ID_BY_KEY[it.championId] }
                .take(5)
            val banSlots = MutableList<String?>(5) { null }
            bans.forEachIndexed { idx, b -> banSlots[idx] = b }
            if (side == Side.BLUE) blueBans = banSlots else redBans = banSlots
        }

        return LiveDraftConversion(
            draft = Draft(blue = blue, red = red, blueBans = blueBans, redBans = redBans),
            mySide = mySide,
            myChampion = myChampion,
            gameLength = game.gameLength,
            queue = game.gameQueueConfigId
        )
    }
}
