import { Router, type IRouter } from "express";
import { cache } from "../lib/cache";
import { requireUsage } from "../middlewares/auth";
import { shrinkWinRate, sigmoid as logisticFn, stdDev } from "../lib/stats-utils";

import { fastModels, getNvidiaClient, streamChat, stripThinking } from "../lib/nvidia-models";
import { CHAMP_BY_ID, enemyProfile } from "@workspace/draft-core";
import { gameData, type GameData } from "../lib/game-data";
import { checkBuild, promptCatalog, type CheckedBuild } from "../lib/build-check";

const router: IRouter = Router();

const TIER_PL: Record<string, string> = {
  IRON: "Żelazo", BRONZE: "Brąz", SILVER: "Srebro", GOLD: "Złoto",
  PLATINUM: "Platyna", EMERALD: "Szmaragd", DIAMOND: "Diament",
  MASTER: "Mistrz", GRANDMASTER: "Arcymistrz", CHALLENGER: "Challenger",
  UNRANKED: "Bez rangi",
};

const TIER_SCORE: Record<string, number> = {
  IRON: 400, BRONZE: 800, SILVER: 1200, GOLD: 1600, PLATINUM: 2000,
  EMERALD: 2400, DIAMOND: 2800, MASTER: 3200, GRANDMASTER: 3500,
  CHALLENGER: 3800, UNRANKED: 1200,
};
const DIV_SCORE: Record<string, number> = { IV: 0, III: 100, II: 200, I: 300 };

function rankScore(tier: string, division: string, lp: number): number {
  const base = TIER_SCORE[tier] ?? 1200;
  const div = ["MASTER", "GRANDMASTER", "CHALLENGER"].includes(tier) ? 0 : (DIV_SCORE[division] ?? 0);
  return base + div + Math.min(lp, 100);
}

function sigmoid(x: number): number {
  return 1 / (1 + Math.exp(-x));
}

function r1(n: number): number { return Math.round(n * 10) / 10; }

/** Wywołuje kolejne modele z listy (najpierw szybki), aż któryś odpowie. Zwraca tekst i nazwę modelu. */
async function callAI(prompt: string, signal?: AbortSignal, maxTokens = 1500): Promise<{ text: string; model: string }> {
  const errors: string[] = [];
  for (const model of fastModels()) {
    try {
      const text = await streamChat(getNvidiaClient(), model, [{ role: "user", content: prompt }], {
        maxTokens,
        temperature: 0.3,
        topP: 0.7,
        signal,
        firstTokenMs: 15_000,
        thinking: false,
      });
      return { text: stripThinking(text), model };
    } catch (e: any) {
      if (signal?.aborted) throw e;
      errors.push(`${model}: ${String(e?.message ?? e).slice(0, 160)}`);
      console.error("[ai-coach/callAI]", model, e?.message);
    }
  }
  throw new Error(`Żaden model AI nie odpowiedział (${errors.join(" | ")})`);
}

function extractJSON(text: string): any {
  const cleaned = text.replace(/^```(?:json)?\s*/m, "").replace(/```\s*$/m, "").trim();
  const m = cleaned.match(/\{[\s\S]*\}/);
  if (!m) throw new Error("no JSON in response");
  return JSON.parse(m[0]);
}

// =========================================================================
// KALKULATOR BUILDU
// POST /api/coach/optimizer
// Nowy format: { champion: "Ahri", role: "M", allyIds: [...], enemyIds: ["Garen", null, ...] } (ID z draft-core,
// wrogowie w kolejności ról Top–Support). Stary format { myChampion, lane, allies, enemies } (nazwy) nadal działa.
// Odpowiedź AI sprawdzamy z danymi gry z bieżącego patcha: zmyślone przedmioty i runy odrzucamy, raz prosimy o poprawkę.
// =========================================================================

const LANE_OF_ROLE: Record<string, string> = { T: "TOP", J: "JUNGLE", M: "MID", A: "BOTTOM", S: "SUPPORT" };
const ROLE_INDEX: Record<string, number> = { TOP: 0, JUNGLE: 1, MID: 2, MIDDLE: 2, BOTTOM: 3, ADC: 3, SUPPORT: 4, UTILITY: 4 };

function severe(problems: string[], build: CheckedBuild): boolean {
  return build.core.length < 3 || !build.runes.primary?.keystone || !build.runes.secondary || build.summoners.length < 2 || problems.some((p) => p.startsWith("buty"));
}

router.post("/optimizer", requireUsage("optimizer"), async (req, res) => {
  const body = req.body ?? {};
  let data: GameData;
  try {
    data = await gameData();
  } catch {
    res.status(503).json({ error: "game_data", message: "Nie udało się pobrać danych gry (Data Dragon). Spróbuj za chwilę." });
    return;
  }

  const idOf = (v: unknown) => (typeof v === "string" && CHAMP_BY_ID[v] ? v : null);
  const enName = (id: string) => data.champEn[id] ?? CHAMP_BY_ID[id]?.name ?? id;
  const clean = (v: unknown) => (typeof v === "string" ? v.trim().slice(0, 40) : "");

  const myId = idOf(body.champion);
  const myChampion = myId ? enName(myId) : clean(body.myChampion);
  const laneStr = (typeof body.role === "string" && LANE_OF_ROLE[body.role]) || String(body.lane ?? "MID").toUpperCase().slice(0, 10);
  const enemyIds: (string | null)[] = Array.isArray(body.enemyIds) ? body.enemyIds.slice(0, 5).map(idOf) : [];
  const allyIds: string[] = Array.isArray(body.allyIds) ? body.allyIds.slice(0, 4).map(idOf).filter((x: string | null): x is string => !!x) : [];
  const enemies: string[] = enemyIds.some(Boolean)
    ? enemyIds.filter((x): x is string => !!x).map(enName)
    : (Array.isArray(body.enemies) ? body.enemies : []).map(clean).filter(Boolean).slice(0, 5);
  const allies: string[] = allyIds.length ? allyIds.map(enName) : (Array.isArray(body.allies) ? body.allies : []).map(clean).filter(Boolean).slice(0, 4);

  if (!myChampion) {
    res.status(400).json({ error: "bad_request", message: "Wybierz swojego championa." });
    return;
  }
  if (!enemies.length) {
    res.status(400).json({ error: "bad_request", message: "Wybierz co najmniej jednego przeciwnika." });
    return;
  }

  const laneIdx = ROLE_INDEX[laneStr];
  const laneOpponentId = laneIdx !== undefined ? enemyIds[laneIdx] : null;
  const laneOpponent = laneOpponentId ? enName(laneOpponentId) : null;
  const profile = enemyIds.some(Boolean) ? enemyProfile(enemyIds) : null;

  const enemyList = enemies.join(", ");
  const allyList = allies.join(", ") || "brak danych";
  const cacheKey = `optimizer:v2:${data.patch}:${myChampion}:${laneStr}:${enemyList}:${allyList}`.toLowerCase();
  const cached = cache.get(cacheKey);
  if (cached) {
    res.json(cached);
    return;
  }

  const controller = new AbortController();
  let timedOut = false;
  const timeout = setTimeout(() => {
    timedOut = true;
    controller.abort();
  }, 180_000);
  const onClose = () => {
    if (req.socket?.destroyed && !res.headersSent) controller.abort();
  };
  res.on("close", onClose);

  const facts = profile
    ? `FAKTY O DRUŻYNIE WROGA (policzone z ocen championów):
- obrażenia: ${profile.ad}% fizyczne, ${profile.ap}% magiczne
- kontrola tłumu w skali drużyny: ${profile.cc}/15${profile.tanks.length ? `\n- wytrzymali: ${profile.tanks.map(enName).join(", ")}` : ""}${profile.divers.length ? `\n- mobilni (wejdą na ciebie): ${profile.divers.map(enName).join(", ")}` : ""}
- poke: ${profile.poke}/15`
    : "";

  const prompt = `Jesteś trenerem League of Legends. Przygotuj czary, runy i build pod konkretny skład wroga. Odpowiedz po polsku (uzasadnienia, wskazówki), ale nazwy przedmiotów, run i czarów podaj po angielsku DOKŁADNIE tak jak na listach poniżej.

KONTEKST:
- Mój champion: ${myChampion}
- Linia: ${laneStr}${laneOpponent ? `\n- Przeciwnik na linii: ${laneOpponent}` : ""}
- Sojusznicy: ${allyList}
- Wrogowie: ${enemyList}
${facts}

${promptCatalog(data)}

ZASADY:
1. Dobierz przedmioty pod KONKRETNYCH wrogów (np. dużo CC → Mercury's Treads; dużo leczenia wroga → przedmiot z Grievous Wounds; zabójcy → przedmiot obronny).
2. Runy: ścieżka główna + runa kluczowa z TEJ ścieżki + po jednej runie z rzędów 1, 2 i 3 tej ścieżki; ścieżka drugorzędna (inna niż główna) + 2 runy z dwóch różnych rzędów; 3 fragmenty (po jednym z rzędu).
3. Czary: dwa z listy (dżungler bierze Smite).
4. Build: buty + 3–4 przedmioty core w kolejności kupowania + 2–3 sytuacyjne. Jeśli champion nie może kupić butów (np. Cassiopeia), wpisz "" w boots.
5. Każde uzasadnienie po polsku, maks. 90 znaków, z odniesieniem do wrogów.

TYLKO JSON:
{
  "myChampion": "${myChampion}",
  "lane": "${laneStr}",
  "summary": "1–2 zdania: twoja rola w tym meczu i największe zagrożenia",
  "summoners": { "primary": "Flash", "secondary": "Ignite", "reason": "dlaczego" },
  "runes": {
    "primary_path": "Precision", "primary_keystone": "Conqueror",
    "primary_runes": ["Triumph", "Legend: Alacrity", "Last Stand"],
    "secondary_path": "Resolve", "secondary_runes": ["Second Wind", "Unflinching"],
    "shards": ["Adaptive Force", "Adaptive Force", "Health Scaling"],
    "reason": "dlaczego ten zestaw przeciw tej drużynie"
  },
  "build": {
    "boots": "Plated Steelcaps", "boots_reason": "dlaczego",
    "core_items": [{ "name": "…", "reason": "…" }],
    "situational_items": [{ "name": "…", "reason": "…" }]
  },
  "matchup_tips": ["3–4 konkretne wskazówki z nazwami wrogów, maks. 110 znaków"],
  "spike_timing": "kiedy jesteś najsilniejszy",
  "win_condition": "1 zdanie: jak wygrać ten mecz"
}`;

  try {
    const t0 = Date.now();
    let { text, model } = await callAI(prompt, controller.signal, 1800);
    let parsed = extractJSON(text);
    let check = checkBuild(parsed, data);
    if (severe(check.problems, check.build)) {
      // jedna poprawka: pokazujemy AI, co było nie tak
      const fix = `${prompt}\n\nTWOJA POPRZEDNIA ODPOWIEDŹ MIAŁA BŁĘDY: ${check.problems.join("; ")}. Popraw je, używając wyłącznie nazw z list. Zwróć cały JSON od nowa.`;
      try {
        const second = await callAI(fix, controller.signal, 1800);
        const p2 = extractJSON(second.text);
        const c2 = checkBuild(p2, data);
        if (c2.problems.length < check.problems.length) {
          parsed = p2;
          check = c2;
          model = second.model;
        }
      } catch (e: any) {
        if (controller.signal.aborted) throw e;
      }
    }
    console.log(`[ai-coach/optimizer] ${myChampion} vs [${enemyList}] in ${Date.now() - t0}ms (${model}), problemy: ${check.problems.length}`);
    if (check.build.core.length < 2) throw new Error("Model nie podał poprawnego buildu. Spróbuj ponownie.");
    const result = {
      ...parsed,
      myChampion,
      lane: laneStr,
      laneOpponent,
      patch: data.patch,
      details: check.build,
      warnings: check.problems,
      enemy: profile,
      model,
      generatedAt: Date.now(),
    };
    cache.set(cacheKey, result, 3600);
    res.json(result);
  } catch (err: any) {
    if (res.headersSent) return;
    // nieudana generacja nie zużywa dziennego limitu
    res.locals.usageFailed = true;
    const isTimeout = timedOut || err?.message?.includes("timeout") || err?.name === "AbortError";
    res.status(isTimeout ? 408 : 500).json({
      error: isTimeout ? "timeout" : "ai_error",
      message: isTimeout ? "Generowanie trwało za długo. Spróbuj ponownie." : (err?.message ?? "Nieznany błąd"),
    });
  } finally {
    clearTimeout(timeout);
    res.off("close", onClose);
  }
});

// =========================================================================
// LIVE GAME AI INSIGHTS — Win Prediction + Win Conditions + Threats
// POST /api/coach/live-insights
// Body: {
//   gameId, mySide ("blue"|"red"), gameMode,
//   participants: [{teamId, championName, summonerName, rankedTier, rankedDivision, rankedLP, rankedWins, rankedLosses}],
// }
// =========================================================================

router.post("/live-insights", requireUsage("optimizer"), async (req, res) => {
  const { gameId, mySide, gameMode, participants } = req.body ?? {};

  if (!gameId || !Array.isArray(participants) || participants.length === 0) {
    res.status(400).json({ error: "bad_request", message: "gameId and participants required" });
    return;
  }
  const side = mySide === "red" ? "red" : "blue";

  const cacheKey = `live-insights:${gameId}:${side}`;
  const cached = cache.get(cacheKey);
  if (cached) {
    res.json(cached);
    return;
  }

  // === DETERMINISTIC WIN PREDICTION (rank + winrate based) ===
  const blue = participants.filter((p: any) => p.teamId === 100);
  const red = participants.filter((p: any) => p.teamId === 200);
  if (blue.length === 0 || red.length === 0) {
    res.status(400).json({ error: "bad_request", message: "missing team participants" });
    return;
  }

  // Multi-feature team model with Bayesian shrinkage. Key improvements over
  // the previous naive average:
  //  1. Player WR is SHRUNK toward 50% based on sample size (n=10 player ≠ n=400 player).
  //  2. Rank variance is penalised (5-man Emerald beats Diamond+Iron smurf duo).
  //  3. Experience is log-scaled (diminishing returns; 500 vs 50 games matters,
  //     1500 vs 1000 barely does).
  //  4. The logistic is calibrated (temperature) so probabilities stay honest
  //     — no more 85% calls on Iron matches where noise dominates.
  const teamScore = (team: any[]) => {
    const ranks = team.map((p: any) => rankScore(p.rankedTier ?? "UNRANKED", p.rankedDivision ?? "", p.rankedLP ?? 0));
    const avgRank = ranks.reduce((s, n) => s + n, 0) / ranks.length;
    const rankVariance = stdDev(ranks); // high = mismatched team

    // Shrunk WRs — a 6-2 player (75% WR, n=8) shouldn't be weighted like a 300-200 player.
    const shrunkWRs = team.map((p: any) => {
      const games = (p.rankedWins ?? 0) + (p.rankedLosses ?? 0);
      return shrinkWinRate(p.rankedWins ?? 0, games, 0.5, 30) * 100;
    });
    const avgShrunkWR = shrunkWRs.reduce((s, n) => s + n, 0) / shrunkWRs.length;

    const totalGames = team.reduce((s: number, p: any) => s + ((p.rankedWins ?? 0) + (p.rankedLosses ?? 0)), 0);
    const avgExp = totalGames / team.length;
    // log1p scales smoothly so extra games matter less after ~300.
    const expSignal = Math.log1p(avgExp) - Math.log1p(100); // centered around "100 games"

    return { avgRank, avgShrunkWR, avgExp, rankVariance, expSignal, teamSize: team.length };
  };

  const blueScore = teamScore(blue);
  const redScore = teamScore(red);

  // Logistic-regression-style feature contributions, each in ~standardised units.
  // Coefficients tuned by LoL match-prediction literature (rank accounts for most of signal).
  const rankDiff = (blueScore.avgRank - redScore.avgRank) / 400; // 1 tier = 400pts
  const wrDiff = (blueScore.avgShrunkWR - redScore.avgShrunkWR) / 8;
  const expDiff = blueScore.expSignal - redScore.expSignal;
  const varPenalty = (blueScore.rankVariance - redScore.rankVariance) / 800; // stacked vs mismatched

  // Raw logit then temperature-scaled to reduce over-confidence on noisy inputs.
  const rawLogit = rankDiff * 1.55 + wrDiff * 0.85 + expDiff * 0.35 - varPenalty * 0.45;

  // Confidence downgrade when samples are thin (low WR certainty across the lobby).
  const lobbyConfidence = Math.min(1, (blueScore.avgExp + redScore.avgExp) / 200);
  const temperature = 1 / (0.55 + 0.45 * lobbyConfidence); // 1.0 when experienced lobby, ~1.8 when fresh
  const calibratedLogit = rawLogit / temperature;

  const blueWinProb = logisticFn(calibratedLogit);
  // Clamp to [18, 82] — beyond this, the model is over-confident given the inherent variance of LoL.
  const blueP = Math.round(Math.max(18, Math.min(82, blueWinProb * 100)));
  const redP = 100 - blueP;
  const myProb = side === "blue" ? blueP : redP;

  const myTeam = side === "blue" ? blue : red;
  const enemyTeam = side === "blue" ? red : blue;
  const teamComp = (team: any[]) =>
    team.map((p: any) => `${p.championName} (${TIER_PL[p.rankedTier] ?? "Bez rangi"} ${p.rankedDivision ?? ""}, WR: ${
      ((p.rankedWins ?? 0) + (p.rankedLosses ?? 0)) >= 10
        ? Math.round((p.rankedWins / (p.rankedWins + p.rankedLosses)) * 100) + "%"
        : "n/d"
    })`).join(", ");

  const prompt = `Jesteś coachem League of Legends. Analiza meczu live, po polsku, zwięźle. Tylko JSON.

DRUŻYNA MOJA (${side === "blue" ? "Niebiescy" : "Czerwoni"}): ${teamComp(myTeam)}
DRUŻYNA WROGA (${side === "blue" ? "Czerwoni" : "Niebiescy"}): ${teamComp(enemyTeam)}
TRYB: ${gameMode ?? "CLASSIC"}
PREDYKCJA SYSTEMOWA: Moja drużyna ma ${myProb}% szans na wygraną (na podstawie rang i winrate).

ZASADY:
1. Win conditions = konkretne, taktyczne (np. "wygraj early game na top przed 14 min", "uniknij teamfightów do 25 min").
2. Threats = TYP zagrożenia z championa wroga (np. "Zed - dive na carry po 6 lvl", "Malphite ulti = 5-man wombo").
3. Power spikes = WHEN moja drużyna jest najsilniejsza (np. "drugi item u midlanera, 25 min").
4. Mowa codzienna, bez ogólników typu "graj dobrze".
5. Wszystko po POLSKU.

JSON:
{
  "team_archetype": "1-2 słowa: np. Skalujący poke, Engage burst, Pick comp, Splitpush",
  "enemy_archetype": "1-2 słowa: archetyp wrogów",
  "game_plan": "2-3 zdania: główny plan na mecz",
  "win_conditions": [
    "win condition 1 (max 90 znaków, konkretny)",
    "win condition 2",
    "win condition 3"
  ],
  "threats": [
    {"champion": "nazwa wroga", "threat": "co robi groźnego", "counter": "jak temu zapobiec"},
    {"champion": "nazwa wroga", "threat": "...", "counter": "..."},
    {"champion": "nazwa wroga", "threat": "...", "counter": "..."}
  ],
  "power_spikes": {
    "early": "co robić przed 15 min (1 zdanie)",
    "mid": "co robić 15-25 min (1 zdanie)",
    "late": "co robić po 25 min (1 zdanie)"
  },
  "key_objective": "który obiekt jest kluczowy (Drake/Herald/Baron/Wieże) i dlaczego",
  "mvp_pick": "który gracz w mojej drużynie jest kluczowy i czemu"
}`;

  const controller = new AbortController();
  let timedOut = false;
  const timeout = setTimeout(() => { timedOut = true; controller.abort(); }, 180_000);
  const onClose = () => {
    if (req.socket?.destroyed && !res.headersSent) controller.abort();
  };
  res.on("close", onClose);

  try {
    const t0 = Date.now();
    const { text, model } = await callAI(prompt, controller.signal, 1200);
    console.log(`[ai-coach/live-insights] gameId=${gameId} in ${Date.now() - t0}ms (${model})`);
    const insights = extractJSON(text);

    // Confidence depends on BOTH the prediction margin AND how much evidence we had.
    // A 30-point edge on a lobby with 10 games per player is weaker than a 10-point
    // edge on a lobby with 500 games per player.
    const marginConf = Math.abs(blueP - 50);
    const evidenceConf = lobbyConfidence; // 0..1
    const combinedConf = marginConf * (0.5 + 0.5 * evidenceConf);
    const confidence = combinedConf > 15 ? "high" : combinedConf > 6 ? "medium" : "low";

    const result = {
      prediction: {
        blue_win_pct: blueP,
        red_win_pct: redP,
        my_win_pct: myProb,
        my_side: side,
        confidence,
        breakdown: {
          blue: {
            avg_rank_score: Math.round(blueScore.avgRank),
            avg_wr: r1(blueScore.avgShrunkWR),
            avg_games: Math.round(blueScore.avgExp),
            rank_variance: Math.round(blueScore.rankVariance),
          },
          red: {
            avg_rank_score: Math.round(redScore.avgRank),
            avg_wr: r1(redScore.avgShrunkWR),
            avg_games: Math.round(redScore.avgExp),
            rank_variance: Math.round(redScore.rankVariance),
          },
          model: {
            rank_contribution: r1(rankDiff * 1.55),
            wr_contribution: r1(wrDiff * 0.85),
            exp_contribution: r1(expDiff * 0.35),
            variance_penalty: r1(-varPenalty * 0.45),
            temperature: r1(temperature),
          },
        },
      },
      ai: insights,
      model,
      generatedAt: Date.now(),
    };
    cache.set(cacheKey, result, 600); // cache 10 min
    res.json(result);
  } catch (err: any) {
    if (res.headersSent) return;
    const isTimeout = timedOut || err?.message?.includes("timeout") || err?.name === "AbortError";
    res.status(isTimeout ? 408 : 500).json({
      error: isTimeout ? "timeout" : "ai_error",
      message: err?.message ?? "Unknown error",
    });
  } finally {
    clearTimeout(timeout);
    res.off("close", onClose);
  }
});

export default router;
