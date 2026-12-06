package com.example.engine

import com.example.data.static.ChampionCatalog
import com.example.model.BanReason
import com.example.model.BanSuggestion
import com.example.model.ChampionLine
import com.example.model.ChampionMetaRow
import com.example.model.CountLine
import com.example.model.FearlessConflict
import com.example.model.FearlessMode
import com.example.model.LeagueEntryDto
import com.example.model.MasteryDto
import com.example.model.MasteryTopEntry
import com.example.model.MetaReport
import com.example.model.PlayerReport
import com.example.model.ProGame
import com.example.model.ProRecentMatch
import com.example.model.ProSide
import com.example.model.ProSideRecord
import com.example.model.ProTeamProfile
import com.example.model.RankInfo
import com.example.model.RiotMatchDto
import com.example.model.Role
import com.example.model.ScoutedPlayer
import com.example.model.SeriesGame
import com.example.model.SeriesGameResult
import com.example.model.Side
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

data class CompactParticipant(
    val puuid: String,
    val teamId: Int,
    val champ: String,
    val role: Role?,
    val win: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val cs: Int,
    val damage: Int,
    val gold: Int,
    val vision: Int
)

data class CompactMatch(
    val id: String,
    val queueId: Int,
    val end: Long,
    val duration: Long,
    val patch: String,
    val remake: Boolean,
    val participants: List<CompactParticipant>
)

object TeamCoachEngine {

    private val ROLE_OF = mapOf(
        "TOP" to Role.T,
        "JUNGLE" to Role.J,
        "MIDDLE" to Role.M,
        "BOTTOM" to Role.A,
        "UTILITY" to Role.S
    )

    fun compactMatch(matchDto: RiotMatchDto): CompactMatch {
        val info = matchDto.info
        val duration = info.gameDuration
        val end = if (info.gameEndTimestamp > 0L) info.gameEndTimestamp else info.gameCreation + duration * 1000L
        val patch = info.gameVersion.split(".").take(2).joinToString(".")
        val remake = duration < 300L || info.participants.any { it.gameEndedInEarlySurrender }

        val parts = info.participants.map { p ->
            val pos = p.teamPosition.ifBlank { p.individualPosition }
            CompactParticipant(
                puuid = p.puuid,
                teamId = p.teamId,
                champ = ChampionCatalog.CHAMP_ID_BY_KEY[p.championId] ?: "",
                role = ROLE_OF[pos],
                win = p.win,
                kills = p.kills,
                deaths = p.deaths,
                assists = p.assists,
                cs = p.totalMinionsKilled + p.neutralMinionsKilled,
                damage = p.totalDamageDealtToChampions,
                gold = p.goldEarned,
                vision = p.visionScore
            )
        }
        return CompactMatch(
            id = matchDto.metadata.matchId,
            queueId = info.queueId,
            end = end,
            duration = duration,
            patch = patch,
            remake = remake,
            participants = parts
        )
    }

    fun rankInfo(entries: List<LeagueEntryDto>): List<RankInfo> {
        val highTiers = setOf("MASTER", "GRANDMASTER", "CHALLENGER")
        return entries
            .filter { it.queueType == "RANKED_SOLO_5x5" || it.queueType == "RANKED_FLEX_SR" }
            .map { e ->
                RankInfo(
                    queue = if (e.queueType == "RANKED_SOLO_5x5") "solo" else "flex",
                    tier = e.tier,
                    division = if (e.tier.uppercase() in highTiers) "" else e.rank,
                    lp = e.leaguePoints,
                    wins = e.wins,
                    losses = e.losses
                )
            }
            .sortedBy { if (it.queue == "solo") 0 else 1 }
    }

    fun summarizePlayer(
        puuid: String,
        gameName: String,
        tagLine: String,
        region: String,
        matches: List<CompactMatch>,
        masteryList: List<MasteryDto>,
        entries: List<LeagueEntryDto>,
        requested: Int,
        now: Long = System.currentTimeMillis()
    ): PlayerReport {
        val mine = matches
            .filter { !it.remake }
            .mapNotNull { m ->
                val p = m.participants.firstOrNull { it.puuid == puuid } ?: return@mapNotNull null
                m to p
            }
            .sortedByDescending { it.first.end }

        val masteryById = mutableMapOf<String, MasteryDto>()
        for (e in masteryList) {
            val id = ChampionCatalog.CHAMP_ID_BY_KEY[e.championId] ?: continue
            masteryById[id] = e
        }

        val roles = Role.ALL.associateWith { 0 }.toMutableMap()
        data class ChampAcc(
            var games: Int = 0,
            var wins: Int = 0,
            var k: Int = 0,
            var d: Int = 0,
            var a: Int = 0,
            var cs: Int = 0,
            var min: Double = 0.0,
            var last: Long = 0L,
            val roleCounts: MutableMap<Role, Int> = mutableMapOf()
        )
        val champs = mutableMapOf<String, ChampAcc>()

        var wins = 0; var k = 0; var d = 0; var a = 0
        var cs = 0; var dmg = 0; var vision = 0
        var minutes = 0.0; var kpSum = 0.0

        for ((m, p) in mine) {
            val min = max(m.duration / 60.0, 1.0)
            p.role?.let { roles[it] = (roles[it] ?: 0) + 1 }
            if (p.win) wins++
            k += p.kills; d += p.deaths; a += p.assists
            cs += p.cs; dmg += p.damage; vision += p.vision; minutes += min
            val teamKills = m.participants.filter { it.teamId == p.teamId }.sumOf { it.kills }
            kpSum += if (teamKills > 0) (p.kills + p.assists).toDouble() / teamKills else 0.0
            if (p.champ.isEmpty()) continue
            val c = champs.getOrPut(p.champ) { ChampAcc() }
            c.games++
            if (p.win) c.wins++
            c.k += p.kills; c.d += p.deaths; c.a += p.assists; c.cs += p.cs; c.min += min
            c.last = max(c.last, m.end)
            p.role?.let { c.roleCounts[it] = (c.roleCounts[it] ?: 0) + 1 }
        }

        val n = mine.size
        val championLines = champs.entries.map { (id, c) ->
            ChampionLine(
                id = id,
                games = c.games,
                wins = c.wins,
                winRate = StatsUtils.r1((c.wins.toDouble() / c.games) * 100.0),
                kda = StatsUtils.r2((c.k + c.a).toDouble() / max(c.d, 1)),
                csPerMin = StatsUtils.r1(c.cs.toDouble() / max(c.min, 1.0)),
                role = c.roleCounts.maxByOrNull { it.value }?.key,
                lastPlayed = c.last,
                masteryPoints = masteryById[id]?.championPoints
            )
        }.sortedWith(compareByDescending<ChampionLine> { it.games }.thenByDescending { it.wins }.thenByDescending { it.lastPlayed })

        val twoWeeks = now - 14L * 86_400_000L
        val newPicks = championLines
            .filter { it.lastPlayed >= twoWeeks && (it.masteryPoints ?: 0L) < 25_000L }
            .map { it.id }

        val topRole = if (n > 0) Role.ALL.maxByOrNull { roles[it] ?: 0 } else null
        val mainRole = if (topRole != null && (roles[topRole] ?: 0) > 0) topRole else null

        val masteryTop = masteryList.mapNotNull { e ->
            val id = ChampionCatalog.CHAMP_ID_BY_KEY[e.championId] ?: return@mapNotNull null
            if (id.isEmpty()) return@mapNotNull null
            MasteryTopEntry(id, e.championPoints, e.championLevel, e.lastPlayTime)
        }.take(12)

        return PlayerReport(
            accountGameName = gameName,
            accountTagLine = tagLine,
            region = region,
            ranks = rankInfo(entries),
            games = n,
            wins = wins,
            winRate = if (n > 0) StatsUtils.r1((wins.toDouble() / n) * 100.0) else 0.0,
            roles = roles,
            mainRole = mainRole,
            form = mine.take(10).map { if (it.second.win) "W" else "L" },
            kda = StatsUtils.r2((k + a).toDouble() / max(d, 1)),
            csPerMin = StatsUtils.r1(cs.toDouble() / max(minutes, 1.0)),
            damagePerMin = (dmg.toDouble() / max(minutes, 1.0)).roundToInt(),
            killParticipation = if (n > 0) StatsUtils.r1((kpSum / n) * 100.0) else 0.0,
            visionPerMin = StatsUtils.r2(vision.toDouble() / max(minutes, 1.0)),
            champions = championLines,
            newPicks = newPicks,
            masteryTop = masteryTop,
            lastGameAt = mine.firstOrNull()?.first?.end,
            sampleNote = if (n < requested) {
                "Wczytano $n z $requested ostatnich gier rankingowych (reszta to remake'i albo gry niedostępne)."
            } else ""
        )
    }

    // --- Ban Suggestions & Fearless Series ---

    fun suggestBans(
        players: List<ScoutedPlayer>,
        limit: Int = 10,
        now: Long = System.currentTimeMillis(),
        exclude: Set<String> = emptySet()
    ): List<BanSuggestion> {
        data class Acc(var score: Double = 0.0, val reasons: MutableList<BanReason> = mutableListOf())
        val acc = mutableMapOf<String, Acc>()

        for (p in players) {
            for (c in p.champions) {
                if (c.id.isBlank() || c.games <= 0 || c.id in exclude) continue
                val smoothedWr = (c.wins + 2.0) / (c.games + 4.0)
                val daysAgo = (now - c.lastPlayed).toDouble() / 86_400_000.0
                val fresh = when {
                    daysAgo <= 7.0 -> 1.2
                    daysAgo <= 30.0 -> 1.0
                    else -> 0.8
                }
                val pts = c.masteryPoints ?: 0L
                val mastery = when {
                    pts >= 300_000L -> 0.6
                    pts >= 100_000L -> 0.3
                    else -> 0.0
                }
                val score = c.games.toDouble().pow(0.7) * (0.6 + smoothedWr) * fresh + mastery
                val line = acc.getOrPut(c.id) { Acc() }
                line.score += score
                line.reasons.add(
                    BanReason(
                        player = p.name,
                        games = c.games,
                        winRate = ((c.wins.toDouble() / c.games) * 100.0).roundToInt(),
                        masteryPoints = c.masteryPoints
                    )
                )
            }
        }

        return acc.entries.map { (id, a) ->
            BanSuggestion(
                id = id,
                score = StatsUtils.r2(a.score),
                reasons = a.reasons.sortedByDescending { it.games }
            )
        }.sortedByDescending { it.score }.take(limit)
    }

    fun fearlessBlocked(
        games: List<SeriesGame>,
        index: Int,
        side: Side,
        mode: FearlessMode
    ): Map<String, String> {
        val out = mutableMapOf<String, String>()
        if (mode == FearlessMode.OFF || index <= 0) return out
        val current = games.getOrNull(index) ?: return out
        val drafterIsUs = side == current.ourSide

        for (j in 0 until minOf(index, games.size)) {
            val g = games[j]
            val ours = g.draft.picksFor(g.ourSide)
            val enemySide = if (g.ourSide == Side.BLUE) Side.RED else Side.BLUE
            val theirs = g.draft.picksFor(enemySide)

            fun addList(list: List<String?>, who: String) {
                for (id in list) {
                    if (!id.isNullOrBlank() && id !in out) {
                        out[id] = "Gra ${j + 1} · $who"
                    }
                }
            }
            if (mode == FearlessMode.HARD) {
                addList(ours, "my")
                addList(theirs, "rywal")
            } else {
                addList(if (drafterIsUs) ours else theirs, if (drafterIsUs) "my" else "rywal")
            }
        }
        return out
    }

    fun seriesScore(games: List<SeriesGame>): Pair<Int, Int> =
        games.count { it.result == SeriesGameResult.WIN } to games.count { it.result == SeriesGameResult.LOSS }

    fun seriesOver(games: List<SeriesGame>, format: Int): Boolean {
        val need = (format / 2) + 1
        val (wins, losses) = seriesScore(games)
        return wins >= need || losses >= need
    }

    fun nextOurSide(prev: SeriesGame): Side = when (prev.result) {
        SeriesGameResult.LOSS -> Side.BLUE
        SeriesGameResult.WIN -> Side.RED
        SeriesGameResult.NONE -> prev.ourSide
    }

    fun fearlessConflicts(games: List<SeriesGame>, mode: FearlessMode): List<FearlessConflict> {
        val out = mutableListOf<FearlessConflict>()
        games.forEachIndexed { idx, g ->
            for (side in listOf(Side.BLUE, Side.RED)) {
                val blocked = fearlessBlocked(games, idx, side, mode)
                for (id in g.draft.picksFor(side)) {
                    if (!id.isNullOrBlank()) {
                        val reason = blocked[id]
                        if (reason != null) {
                            out.add(FearlessConflict(idx, side, id, reason))
                        }
                    }
                }
            }
        }
        return out
    }

    // --- Pro Meta (Leaguepedia) ---

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("[\\p{InCombiningDiacriticalMarks}]"), "")
            .replace(Regex("[^a-z0-9]"), "")

    fun champFromName(name: String): String = ChampionCatalog.normalizeChampionId(name)

    fun splitList(raw: String?): List<String> =
        raw.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("none", ignoreCase = true) && it != "-" }
            .map { champFromName(it) }

    private fun parseUtcMillis(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        return try {
            val cleaned = raw.trim().replace(" ", "T")
            try {
                Instant.parse(if (cleaned.endsWith("Z")) cleaned else "${cleaned}Z").toEpochMilli()
            } catch (_: Exception) {
                LocalDateTime.parse(cleaned.removeSuffix("Z")).toInstant(ZoneOffset.UTC).toEpochMilli()
            }
        } catch (_: Exception) {
            0L
        }
    }

    fun gameFromRow(row: Map<String, String>): ProGame? {
        val t1 = row["Team1"]?.trim().orEmpty()
        val t2 = row["Team2"]?.trim().orEmpty()
        val blue = splitList(row["Team1Picks"])
        val red = splitList(row["Team2Picks"])
        if (t1.isEmpty() || t2.isEmpty() || blue.size != 5 || red.size != 5) return null
        val date = parseUtcMillis(row["DateTime UTC"] ?: row["DateTime_UTC"])
        val winner = when (row["Winner"]?.trim()) {
            "1" -> Side.BLUE
            "2" -> Side.RED
            else -> null
        }
        return ProGame(
            id = row["GameId"]?.ifBlank { null } ?: "$t1-$t2-$date",
            date = date,
            league = row["League"] ?: "",
            tournament = row["Tournament"] ?: "",
            patch = row["Patch"] ?: "",
            blue = ProSide(t1, blue, splitList(row["Team1Bans"])),
            red = ProSide(t2, red, splitList(row["Team2Bans"])),
            winner = winner
        )
    }

    private fun pct1(a: Int, b: Int): Double =
        if (b > 0) ((a.toDouble() / b) * 1000.0).roundToInt() / 10.0 else 0.0

    fun aggregateMeta(games: List<ProGame>): MetaReport {
        data class Acc(
            var picks: Int = 0,
            var bans: Int = 0,
            var wins: Int = 0,
            var bp: Int = 0,
            var bw: Int = 0,
            var rp: Int = 0,
            var rw: Int = 0,
            val roles: MutableMap<Role, Int> = mutableMapOf()
        )
        val acc = mutableMapOf<String, Acc>()
        var blueWins = 0
        var decided = 0

        for (g in games) {
            if (g.winner != null) {
                decided++
                if (g.winner == Side.BLUE) blueWins++
            }
            for (side in listOf(Side.BLUE, Side.RED)) {
                val s = if (side == Side.BLUE) g.blue else g.red
                val won = g.winner == side
                s.picks.forEachIndexed { idx, id ->
                    val a = acc.getOrPut(id) { Acc() }
                    a.picks++
                    if (won) a.wins++
                    if (side == Side.BLUE) {
                        a.bp++; if (won) a.bw++
                    } else {
                        a.rp++; if (won) a.rw++
                    }
                    Role.ALL.getOrNull(idx)?.let { role ->
                        a.roles[role] = (a.roles[role] ?: 0) + 1
                    }
                }
                for (id in s.bans.toSet()) {
                    acc.getOrPut(id) { Acc() }.bans++
                }
            }
        }

        val n = games.size
        val champions = acc.entries.map { (id, a) ->
            ChampionMetaRow(
                id = id,
                picks = a.picks,
                bans = a.bans,
                wins = a.wins,
                presence = pct1(minOf(a.picks + a.bans, n), n),
                winRate = pct1(a.wins, a.picks),
                blueWinRate = if (a.bp > 0) pct1(a.bw, a.bp) else null,
                redWinRate = if (a.rp > 0) pct1(a.rw, a.rp) else null,
                roles = a.roles
            )
        }.sortedWith(compareByDescending<ChampionMetaRow> { it.presence }.thenByDescending { it.picks })

        val dates = games.mapNotNull { if (it.date > 0L) it.date else null }
        val patches = games.mapNotNull { it.patch.ifBlank { null } }.distinct().sortedWith { a, b ->
            val aParts = a.split(".").map { it.toIntOrNull() ?: 0 }
            val bParts = b.split(".").map { it.toIntOrNull() ?: 0 }
            val maj = (bParts.getOrElse(0) { 0 }).compareTo(aParts.getOrElse(0) { 0 })
            if (maj != 0) maj else (bParts.getOrElse(1) { 0 }).compareTo(aParts.getOrElse(1) { 0 })
        }

        return MetaReport(
            games = n,
            from = dates.minOrNull(),
            to = dates.maxOrNull(),
            patches = patches,
            blueWinRate = pct1(blueWins, decided),
            champions = champions
        )
    }

    fun teamProfile(games: List<ProGame>, team: String): ProTeamProfile {
        val key = norm(team)
        val mine = games.mapNotNull { g ->
            val side = when {
                norm(g.blue.team) == key -> Side.BLUE
                norm(g.red.team) == key -> Side.RED
                else -> null
            }
            side?.let { g to it }
        }.sortedByDescending { it.first.date }

        val byRole = Role.ALL.associateWith { mutableMapOf<String, Pair<Int, Int>>() }
        val bansBy = mutableMapOf<String, Int>()
        val bansAgainst = mutableMapOf<String, Int>()
        var blueGames = 0; var blueWins = 0
        var redGames = 0; var redWins = 0
        var wins = 0

        for ((g, side) in mine) {
            val us = if (side == Side.BLUE) g.blue else g.red
            val them = if (side == Side.BLUE) g.red else g.blue
            val won = g.winner == side
            if (side == Side.BLUE) {
                blueGames++; if (won) blueWins++
            } else {
                redGames++; if (won) redWins++
            }
            if (won) wins++

            us.picks.forEachIndexed { idx, id ->
                val role = Role.ALL.getOrNull(idx) ?: return@forEachIndexed
                val m = byRole[role]!!
                val cur = m[id] ?: (0 to 0)
                m[id] = (cur.first + 1) to (cur.second + if (won) 1 else 0)
            }
            for (id in us.bans) bansBy[id] = (bansBy[id] ?: 0) + 1
            for (id in them.bans) bansAgainst[id] = (bansAgainst[id] ?: 0) + 1
        }

        val resolvedTeamName = mine.firstOrNull()?.let { (g, side) ->
            if (side == Side.BLUE) g.blue.team else g.red.team
        } ?: team

        val picksByRole = Role.ALL.associateWith { role ->
            byRole[role]!!.entries.map { (id, pair) ->
                CountLine(id = id, games = pair.first, wins = pair.second)
            }.sortedWith(compareByDescending<CountLine> { it.games }.thenByDescending { it.wins }).take(6)
        }

        return ProTeamProfile(
            team = resolvedTeamName,
            games = mine.size,
            wins = wins,
            blue = ProSideRecord(blueGames, blueWins),
            red = ProSideRecord(redGames, redWins),
            picksByRole = picksByRole,
            bansBy = bansBy.entries.sortedByDescending { it.value }.take(10).map { it.key to it.value },
            bansAgainst = bansAgainst.entries.sortedByDescending { it.value }.take(10).map { it.key to it.value },
            recent = mine.take(12).map { (g, side) ->
                val us = if (side == Side.BLUE) g.blue else g.red
                val them = if (side == Side.BLUE) g.red else g.blue
                ProRecentMatch(
                    date = g.date,
                    tournament = g.tournament,
                    opponent = them.team,
                    side = side,
                    win = g.winner?.let { it == side },
                    picks = us.picks,
                    bans = us.bans,
                    opponentPicks = them.picks
                )
            }
        )
    }

    fun teamsIn(games: List<ProGame>): List<Pair<String, Int>> {
        val m = mutableMapOf<String, Int>()
        for (g in games) {
            m[g.blue.team] = (m[g.blue.team] ?: 0) + 1
            m[g.red.team] = (m[g.red.team] ?: 0) + 1
        }
        return m.entries.map { it.key to it.value }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
    }
}
